package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

class FlowHealthAnalyticsTest {
    @Test fun computesSavingsRateBurnRateMixAndTopMoversAccurately() {
        val today = LocalDate.of(2026, 11, 15)
        val month = YearMonth.of(2026, 11)
        val acc = Account(id = "a1", name = "BCA", type = "Bank", opening = 1_000_000_000L)
        val entries = listOf(
            Entry(id = "e1", type = "Income", amount = 1_000_000_000L, account = "a1", date = "2026-11-01", category = "Salary"),
            Entry(id = "e2", type = "Expense", amount = 300_000_000L, account = "a1", date = "2026-11-05", category = "Food & Dining"),
            Entry(id = "e3", type = "Expense", amount = 150_000_000L, account = "a1", date = "2026-11-10", category = "Entertainment"),
            Entry(id = "p1", type = "Expense", amount = 100_000_000L, account = "a1", date = "2026-10-08", category = "Food & Dining")
        )
        val snapshot = FinancialSnapshot(
            accounts = listOf(acc),
            entries = entries,
            budgets = emptyList(),
            goals = emptyList(),
            bills = emptyList(),
            plans = emptyList(),
            today = today
        )
        val report = FinancialReport.create(snapshot, month, "Overview")
        val health = FlowHealthAnalytics.analyze(report, snapshot, ReportPreferences())

        // Income 10M, spending 4.5M => savings rate 55.0%
        assertEquals(BigDecimal("55.0"), health.savingsRatePercent)
        assertEquals(SavingsBand.HEALTHY, health.savingsBand)
        assertEquals(15, health.remainingDays)
        assertEquals(30_000_000L, health.avgDailySpending) // 4.5M / 15 days = 300k/day
        assertEquals(900_000_000L, health.projectedMonthEndSpending) // 300k * 30 days = 9M
        assertEquals(300_000_000L, health.needsAmount)
        assertEquals(150_000_000L, health.wantsAmount)
        assertEquals(550_000_000L, health.savingsAmount)
        assertTrue(health.topMovers.isNotEmpty())
        assertEquals("Food & Dining", health.topMovers.first().category)
        assertEquals(200_000_000L, health.topMovers.first().delta)
        assertNotNull(health.healthScore)
    }
}
