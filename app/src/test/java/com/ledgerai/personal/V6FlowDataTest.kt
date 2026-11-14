package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class V6FlowDataTest {
    private val today=LocalDate.of(2026,11,10)
    private val month=YearMonth.of(2026,11)
    private fun row(type:String,value:Long,date:String="2026-11-02",deleted:Boolean=false)=Entry(type=type,amount=value,date=date,deleted=deleted)

    @Test fun cashFlowExcludesPrincipalSavingsTransfersAndAdjustmentsButNetsRefunds() {
        val entries=listOf(row("Income",10001),row("Expense",5000),row("Refund",1000))+listOf("Transfer","Savings","Savings withdrawal","Borrow","Repay","Lend","Collect","Loan payment","Balance adjustment").map {row(it,99999)}
        val data=V6FlowData.build(entries,month,"Overview",today)
        assertEquals(6001L,data.current[9]);assertEquals(10,data.cutoff)
        assertEquals(4000L,V6FlowData.build(entries,month,"Spending",today).current[9])
        assertEquals(10001L,V6FlowData.build(entries,month,"Income",today).current[9])
    }

    @Test fun deletedAndFutureEntriesNeverEnterCurrentTotals() {
        val entries=listOf(row("Expense",100),row("Expense",200,deleted=true),row("Expense",300,"2026-11-11"))
        val data=V6FlowData.build(entries,month,"Spending",today)
        assertEquals(100L,data.current[9]);assertEquals(100L,data.current.last())
        assertEquals(0,V6FlowData.build(entries,month.plusMonths(1),"Spending",today).cutoff)
    }

    @Test fun equivalentPeriodDoesNotCompareWholePreviousMonthToPartialCurrentMonth() {
        val entries=listOf(row("Expense",100,"2026-10-02"),row("Expense",900,"2026-10-25"),row("Expense",200))
        val data=V6FlowData.build(entries,month,"Spending",today)
        assertEquals(100L,data.previous[data.cutoff-1]);assertEquals(1000L,data.previous.last());assertEquals(200L,data.current[data.cutoff-1])
    }

    @Test fun threeMonthAverageIncludesMonthsWithoutRecordsAndPreservesCents() {
        val entries=listOf(row("Income",101,"2026-10-02"),row("Income",100,"2026-09-02"))
        assertEquals(67L,V6FlowData.build(entries,month,"Income",today).average[9])
    }

    @Test fun shortMonthsCarryFinalCumulativeValueWithoutIndexFailure() {
        val selected=YearMonth.of(2024,3)
        val data=V6FlowData.build(listOf(row("Income",123,"2024-02-29")),selected,"Income",LocalDate.of(2024,4,1))
        assertEquals(31,data.cutoff);assertEquals(0L,data.previous[27]);assertEquals(123L,data.previous[28]);assertEquals(123L,data.previous[30])
    }

    @Test fun negativeNetExpensesAndZeroRecordsRemainValid() {
        val data=V6FlowData.build(listOf(row("Refund",12345)),month,"Spending",today)
        assertEquals(-12345L,data.current[9]);assertTrue(V6FlowData.build(emptyList(),month,"Overview",today).average.all {it==0L})
    }

    @Test fun sourceMoneyAndEntryIdentityAreUnchangedByDisplaySeries() {
        val entries=listOf(row("Expense",3290001));val before=entries.toList()
        repeat(3){V6FlowData.build(entries,month,"Overview",today)}
        assertEquals(before,entries);assertEquals(3290001L,entries.single().amount)
    }

    @Test fun legacyRoutesAndUnknownToolRoutesRemainStable() {
        assertEquals("Home",V6Navigation.canonical("Wallet"));assertEquals("Insight",V6Navigation.canonical("Flow"));assertEquals("Plan",V6Navigation.canonical("More"));assertEquals("Assistant",V6Navigation.canonical("Ask arq."))
        listOf("Loans","Import","Accounts","Bills","Scan","Search","unknown-future-route").forEach {assertEquals(it,V6Navigation.canonical(it))}
    }
}
