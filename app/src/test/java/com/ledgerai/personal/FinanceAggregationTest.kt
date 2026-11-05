package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class FinanceAggregationTest {
    @Test fun singlePassBalancesMatchIndividualBalances() {
        val accounts=listOf(Account(id="bank",opening=100_000),Account(id="wallet",type="E-wallet",opening=20_000),Account(id="credit",type="Credit",opening=0))
        val today=LocalDate.now().toString()
        val entries=listOf(
            Entry(type="Income",amount=50_000,account="bank",date=today),
            Entry(type="Transfer",amount=10_000,account="bank",destination="wallet",date=today),
            Entry(type="Expense",amount=2_500,account="wallet",date=today),
            Entry(type="Expense",amount=5_000,account="credit",date=today),
            Entry(type="Loan payment",amount=2_000,account="bank",destination="credit",date=today),
            Entry(type="Refund",amount=500,account="wallet",date=today),
            Entry(type="Expense",amount=90_000,account="bank",date=today,deleted=true),
            Entry(type="Expense",amount=90_000,account="bank",date=LocalDate.now().plusDays(1).toString())
        )
        val indexed=Finance.balances(accounts,entries)
        accounts.forEach {assertEquals(Finance.balance(it,entries),indexed[it.id])}
    }

    @Test fun groupedCategoriesPreserveSplitsAndRefundNetting() {
        val month=YearMonth.now();val date=month.atDay(1).toString()
        val rows=listOf(
            Entry(type="Expense",amount=10_000,category="Groceries",splits="Groceries|60,00;Shopping|40,00",date=date),
            Entry(type="Refund",amount=1_000,category="Groceries",date=date),
            Entry(type="Income",amount=5_000,category="Salary",date=date)
        )
        val spending=Finance.categoryTotals(rows,month,income=false)
        assertEquals(Finance.spent(rows,"Groceries",month),spending[Taxonomy.canonical("Groceries")])
        assertEquals(4_000L,spending[Taxonomy.canonical("Shopping")])
        assertEquals(5_000L,Finance.categoryTotals(rows,month,income=true)["Salary"])
    }
}
