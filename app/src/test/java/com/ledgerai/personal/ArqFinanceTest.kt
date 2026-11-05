package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class ArqFinanceTest {
    @Test fun comparisonDoesNotInventPercentagesWithoutABaseline() {
        assertNull(Finance.balanceChangePercent(100,0,true))
        assertNull(Finance.balanceChangePercent(100,50,false))
        assertNull(Finance.balanceChangePercent(100,-50,true))
        assertEquals(10.0,Finance.balanceChangePercent(110,100,true)!!,0.001)
        assertEquals(-20.0,Finance.balanceChangePercent(80,100,true)!!,0.001)
    }
    private val bank=Account(id="bank",name="BCA",opening=1_000_000)
    private val savings=Account(id="saving",name="Savings",type="Savings")
    @Test fun savingsAndWithdrawalConserveMoneyAndReconcileGoal() {
        val goal=Goal(id="goal",target=500_000,saved=20_000)
        val contribution=Entry(type="Savings",amount=200_000,account=bank.id,destination=savings.id,goalId=goal.id)
        val withdrawal=Entry(type="Savings withdrawal",amount=50_000,account=savings.id,destination=bank.id,goalId=goal.id)
        val entries=listOf(contribution,withdrawal)
        entries.forEach {Finance.validate(it,listOf(bank,savings))}
        assertEquals(850_000,Finance.balance(bank,entries));assertEquals(150_000,Finance.balance(savings,entries))
        assertEquals(1_000_000,Finance.netWorth(listOf(bank,savings),entries));assertEquals(0,Finance.total(entries,"Expense"))
        assertEquals(170_000,Finance.goalSaved(goal,entries))
        assertEquals(220_000,Finance.goalSaved(goal,listOf(contribution,withdrawal.copy(deleted=true))))
        assertEquals(120_000,Finance.goalSaved(goal,listOf(contribution.copy(amount=100_000))))
    }
    @Test fun savingsNeedsSavingsDestination() {
        assertTrue(runCatching {Finance.validate(Entry(type="Savings",amount=100,account=bank.id,destination="cash"),listOf(bank,Account(id="cash",type="Cash")))}.isFailure)
    }
    @Test fun creditPurchaseAndRepaymentCountExpenseOnce() {
        val credit=Account(id="credit",type="Credit",creditLimit=2_000_000)
        val purchase=Entry(amount=300_000,account=credit.id)
        val payment=Entry(type="Loan payment",amount=100_000,account=bank.id,destination=credit.id)
        val entries=listOf(purchase,payment)
        Finance.validate(payment,listOf(bank,credit))
        assertEquals(-200_000,Finance.balance(credit,entries));assertEquals(900_000,Finance.balance(bank,entries))
        assertEquals(300_000,Finance.total(entries,"Expense"));assertEquals(700_000,Finance.netWorth(listOf(bank,credit),entries))
    }
    @Test fun budgetWarningsUseApprovedBoundaries() {
        assertEquals("Set your first budget",Finance.budgetStatus(100,0))
        assertEquals("Nice job!",Finance.budgetStatus(749,1000))
        assertEquals("Slow down!",Finance.budgetStatus(750,1000))
        assertEquals("Slow down!",Finance.budgetStatus(999,1000))
        assertEquals("You Have to Stop",Finance.budgetStatus(1000,1000))
        assertEquals("You Have to Stop",Finance.budgetStatus(1200,1000))
    }
    @Test fun receiptDoesNotMistakeCashOrSubtotalForFinalTotal() {
        val result=ReceiptParser.parse("CAFE\nSubtotal 60.000\nTax 6.000\nTOTAL Rp 66.000\nCash 100.000\nChange 34.000","bank",emptyList())
        assertEquals(6_600_000,result.amount);assertEquals("CAFE",result.merchant)
        assertEquals(0,ReceiptParser.parse("SHOP\nTOTAL 50.000\nTOTAL 70.000","bank",emptyList()).amount)
    }
    @Test fun naturalLanguageSeparatesMerchantFromCommand() {
        val e=Finance.natural("Spent 65k at Coffee Shop using BCA yesterday",listOf(bank),emptyList())
        assertEquals("Coffee Shop",e.merchant);assertEquals(6_500_000,e.amount);assertEquals(bank.id,e.account)
    }
}
