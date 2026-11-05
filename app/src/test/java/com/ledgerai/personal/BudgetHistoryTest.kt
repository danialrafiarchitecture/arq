package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test
import java.time.YearMonth

class BudgetHistoryTest {
    private val jan=YearMonth.of(2025,1)
    private fun expense(amount:Long,date:String="2025-01-15",category:String="Groceries")=Entry(amount=amount,date=date,category=category)
    private fun budget(month:String="2025-01",amount:Long=1000,roll:Boolean=false)=Budget(category="Groceries",month=month,amount=amount,rollover=roll)
    @Test fun eachMonthOwnsAllocationAndSpending() {
        val budgets=listOf(budget(),budget("2025-02",2000))
        val entries=listOf(expense(400),expense(500,"2025-02-10"))
        val first=Finance.budgetMonths(budgets,entries,jan).single()
        val second=Finance.budgetMonths(budgets,entries,jan.plusMonths(1)).single()
        assertEquals(600L,first.remaining);assertEquals(1500L,second.remaining);assertEquals(0L,second.carried)
    }
    @Test fun rolloverAddsClosingBalanceToNextAllocation() {
        val budgets=listOf(budget(roll=true),budget("2025-02",2000,true))
        val entries=listOf(expense(400),expense(500,"2025-02-10"),expense(999,"2024-12-10"))
        val second=Finance.budgetMonths(budgets,entries,jan.plusMonths(1)).single()
        assertEquals(600L,second.carried);assertEquals(2100L,second.remaining)
    }
    @Test fun rolloverAcrossMissingMonthsDoesNotRepeatAllocation() {
        val march=Finance.budgetMonths(listOf(budget(roll=true)),listOf(expense(400),expense(100,"2025-02-10")),jan.plusMonths(2)).single()
        assertEquals(0L,march.assigned);assertEquals(500L,march.carried)
    }
    @Test fun turningOffRolloverEndsItAfterSelectedMonth() {
        val budgets=listOf(budget(roll=true),budget("2025-02",0,false))
        assertEquals(1000L,Finance.budgetMonths(budgets,emptyList(),jan.plusMonths(1)).single().carried)
        assertTrue(Finance.budgetMonths(budgets,emptyList(),jan.plusMonths(2)).isEmpty())
    }
    @Test fun overspendingCarriesAsDeficit() {
        val second=Finance.budgetMonths(listOf(budget(roll=true),budget("2025-02",1000)),listOf(expense(1200)),jan.plusMonths(1)).single()
        assertEquals(-200L,second.carried);assertEquals(800L,second.available)
    }
    @Test fun futureBudgetsDoNotAffectCurrentMonth() {
        assertTrue(Finance.budgetMonths(listOf(budget("2025-02",1000,true)),emptyList(),jan).isEmpty())
    }
    @Test fun refundsReduceCategorySpendingAndRestoreAccountWithoutIncome() {
        val account=Account(id="a",opening=1000)
        val tx=listOf(expense(400).copy(account="a"),expense(150).copy(type="Refund",account="a"))
        assertEquals(250L,Finance.spent(tx,"Groceries",jan));assertEquals(250L,Finance.total(tx,"Expense",jan))
        assertEquals(0L,Finance.total(tx,"Income",jan));assertEquals(750L,Finance.balance(account,tx))
        Finance.validate(tx.last(),listOf(account))
    }
    @Test fun refundBelongsToReceivedMonthAndMayBeNetNegative() {
        val tx=listOf(expense(400),expense(150,"2025-02-10").copy(type="Refund"))
        assertEquals(400L,Finance.spent(tx,"Groceries",jan));assertEquals(-150L,Finance.spent(tx,"Groceries",jan.plusMonths(1)))
    }
    @Test fun allocationMovesLeaveHistoricalMonthsUnchanged() {
        val budgets=listOf(budget(roll=true),budget("2025-02",0,true).copy(adjustment=-300))
        assertEquals(1000L,Finance.budgetMonths(budgets,emptyList(),jan).single().remaining)
        assertEquals(700L,Finance.budgetMonths(budgets,emptyList(),jan.plusMonths(1)).single().remaining)
    }
    @Test fun unassignedUsesRemainingInsteadOfFullAllocationAndExcludesSavings() {
        val now=YearMonth.now().toString()
        val accounts=listOf(Account(id="bank",opening=1000),Account(id="saved",type="Savings",opening=5000))
        val entries=listOf(expense(200,"$now-01").copy(account="bank"))
        assertEquals(400L,Finance.availableToAssign(accounts,entries,listOf(budget(now,600))))
    }
    @Test fun splitsDeletedAndNonExpenseMovementsRespectRefundAccounting() {
        val tx=listOf(expense(500).copy(splits="Groceries|3,00;Shopping|2,00"),expense(50).copy(type="Refund"),expense(100).copy(deleted=true),expense(800).copy(type="Savings"))
        assertEquals(250L,Finance.spent(tx,"Groceries",jan));assertEquals(200L,Finance.spent(tx,"Shopping",jan))
    }
}
