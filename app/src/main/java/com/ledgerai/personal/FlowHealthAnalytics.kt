package com.ledgerai.personal

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.YearMonth
import kotlin.math.abs

enum class SavingsBand { HEALTHY, MODERATE, TIGHT, DEFICIT, UNAVAILABLE }

data class CategoryMover(
    val category: String,
    val current: Long,
    val previous: Long,
    val delta: Long,
    val changePercent: BigDecimal?
)

data class FlowHealthSummary(
    val savingsRatePercent: BigDecimal?,
    val savingsBand: SavingsBand,
    val avgDailySpending: Long,
    val projectedMonthEndSpending: Long,
    val safeDailySpend: Long?,
    val remainingDays: Int,
    val needsAmount: Long,
    val wantsAmount: Long,
    val savingsAmount: Long,
    val needsPercent: Float,
    val wantsPercent: Float,
    val savingsPercent: Float,
    val topMovers: List<CategoryMover>,
    val healthScore: Int?
)

object FlowHealthAnalytics {
    private val defaultNeedsCategories = setOf(
        "Food & Dining", "Housing", "Utilities & Bills", "Transport",
        "Health", "Education & Work", "Family", "Groceries"
    )

    fun analyze(
        report: FinancialReportSnapshot,
        snapshot: FinancialSnapshot,
        preferences: ReportPreferences
    ): FlowHealthSummary {
        val month = report.month
        val income = report.activity.income
        val spending = report.activity.spending.coerceAtLeast(0L)
        val savingsRate = if (income > 0L) {
            FinancialReport.ratio(income - spending, income)
        } else null

        val band = when {
            savingsRate == null -> SavingsBand.UNAVAILABLE
            savingsRate >= BigDecimal("20.0") -> SavingsBand.HEALTHY
            savingsRate >= BigDecimal("10.0") -> SavingsBand.MODERATE
            savingsRate >= BigDecimal.ZERO -> SavingsBand.TIGHT
            else -> SavingsBand.DEFICIT
        }

        val totalDays = month.lengthOfMonth()
        val elapsedDays = if (report.period.provisional) {
            report.period.asOf.dayOfMonth.coerceIn(1, totalDays)
        } else {
            totalDays
        }
        val remainingDays = if (report.period.provisional) (totalDays - elapsedDays).coerceAtLeast(0) else 0
        val avgDaily = if (elapsedDays > 0) spending / elapsedDays else 0L
        val projected = if (report.period.provisional && elapsedDays > 0) {
            avgDaily * totalDays
        } else {
            spending
        }

        val totalAssigned = report.categories.mapNotNull { it.assigned }.sum()
        val ceiling = when {
            totalAssigned > 0L -> totalAssigned
            income > 0L -> income
            else -> 0L
        }
        val safeDaily = if (remainingDays > 0 && ceiling > 0L) {
            ((ceiling - spending).coerceAtLeast(0L)) / remainingDays
        } else null

        var needs = 0L
        var wants = 0L
        report.categories.forEach { cat ->
            val net = cat.net.coerceAtLeast(0L)
            val isNeed = when {
                cat.name in preferences.essential -> true
                cat.name in preferences.discretionary -> false
                else -> cat.name in defaultNeedsCategories
            }
            if (isNeed) needs += net else wants += net
        }
        val savings = (income - spending).coerceAtLeast(0L)
        val allocTotal = (needs + wants + savings).coerceAtLeast(1L)
        val needsPct = (needs.toFloat() / allocTotal.toFloat()).coerceIn(0f, 1f)
        val wantsPct = (wants.toFloat() / allocTotal.toFloat()).coerceIn(0f, 1f)
        val savingsPct = (savings.toFloat() / allocTotal.toFloat()).coerceIn(0f, 1f)

        val prevMonth = month.minusMonths(1)
        val prevRows = FinancialActivity.rows(snapshot.entries, FinancePeriod.month(prevMonth, snapshot.today))
        val prevByCat = Finance.categoryTotals(prevRows, prevMonth, income = false)
        val currByCat = report.categories.associate { it.name to it.net }
        val allCats = (currByCat.keys + prevByCat.keys).distinct()
        val movers = allCats.mapNotNull { name ->
            val cur = currByCat[name] ?: 0L
            val prev = prevByCat[name] ?: 0L
            val delta = cur - prev
            if (delta == 0L || (cur == 0L && prev == 0L)) null
            else {
                val pct = if (prev > 0L) {
                    delta.toBigDecimal().multiply(BigDecimal(100))
                        .divide(prev.toBigDecimal(), 1, RoundingMode.HALF_UP)
                } else null
                CategoryMover(name, cur, prev, delta, pct)
            }
        }.sortedByDescending { abs(it.delta) }.take(3)

        val scoreParts = mutableListOf<Int>()
        if (savingsRate != null) {
            val srScore = when {
                savingsRate >= BigDecimal("25") -> 100
                savingsRate >= BigDecimal("15") -> 80
                savingsRate >= BigDecimal("5") -> 60
                savingsRate >= BigDecimal.ZERO -> 40
                else -> 15
            }
            scoreParts += srScore
        }
        val budgeted = report.categories.filter { it.assigned != null && it.assigned > 0L }
        if (budgeted.isNotEmpty()) {
            val overCount = budgeted.count { (it.variance ?: 0L) > 0L }
            val discipline = (((budgeted.size - overCount).toFloat() / budgeted.size.toFloat()) * 100f).toInt()
            scoreParts += discipline.coerceIn(0, 100)
        }
        report.ratioDebtService?.let { debtPct ->
            val debtScore = when {
                debtPct <= BigDecimal("15") -> 100
                debtPct <= BigDecimal("30") -> 75
                debtPct <= BigDecimal("45") -> 45
                else -> 20
            }
            scoreParts += debtScore
        }
        report.health.emergencyMonths?.let { months ->
            val runScore = when {
                months >= BigDecimal("6") -> 100
                months >= BigDecimal("3") -> 75
                months >= BigDecimal("1") -> 45
                else -> 20
            }
            scoreParts += runScore
        }
        val score = if (scoreParts.isEmpty()) null else (scoreParts.sum() / scoreParts.size).coerceIn(0, 100)

        return FlowHealthSummary(
            savingsRatePercent = savingsRate,
            savingsBand = band,
            avgDailySpending = avgDaily,
            projectedMonthEndSpending = projected,
            safeDailySpend = safeDaily,
            remainingDays = remainingDays,
            needsAmount = needs,
            wantsAmount = wants,
            savingsAmount = savings,
            needsPercent = needsPct,
            wantsPercent = wantsPct,
            savingsPercent = savingsPct,
            topMovers = movers,
            healthScore = score
        )
    }
}
