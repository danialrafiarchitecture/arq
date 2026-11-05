package com.ledgerai.personal
import org.junit.Assert.*
import org.junit.Test
import java.time.*
class ChartDataTest {
    @Test fun weeklyComparisonAlignsWeekdaysAndExcludesFutureAndDeletedEntries() {
        val entries=listOf(Entry(amount=10000,date="2026-09-21"),Entry(amount=5000,date="2026-09-22"),Entry(amount=1000,type="Refund",date="2026-09-22"),Entry(amount=7000,date="2026-09-14"),Entry(amount=99000,date="2026-09-23"),Entry(amount=500,date="2026-09-21",deleted=true),Entry(amount=999,type="Transfer",date="2026-09-21"))
        val data=ChartData.week(entries,LocalDate.of(2026,9,22))
        assertEquals(listOf(10000L,4000L,null,null,null,null,null),data.current)
        assertEquals(7000L,data.previous[0]);assertEquals(14000L,data.current.filterNotNull().sum())
    }
    @Test fun monthlyComparisonHandlesUnequalMonthsAndIncome() {
        val data=ChartData.month(listOf(Entry(amount=12345,type="Income",date="2024-02-29"),Entry(amount=300,type="Income",date="2024-03-01")),YearMonth.of(2024,3),true,LocalDate.of(2024,3,2))
        assertEquals(31,data.current.size);assertEquals(12345L,data.previous[28]);assertNull(data.previous[29]);assertNull(data.current[2]);assertEquals(300L,data.current[0])
    }
    @Test fun weeklyIncomeExcludesExpensesAndKeepsPriorWeekAligned() {
        val entries=listOf(Entry(amount=12000,type="Income",date="2026-09-21"),Entry(amount=3000,type="Expense",date="2026-09-21"),Entry(amount=7000,type="Income",date="2026-09-14"))
        val data=ChartData.week(entries,LocalDate.of(2026,9,22),income=true)
        assertEquals(12000L,data.current[0]);assertEquals(0L,data.current[1])
        assertEquals(7000L,data.previous[0]);assertNull(data.current[2])
    }
}
