package com.ledgerai.personal

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

data class FinancePeriod(val start: LocalDate, val endExclusive: LocalDate, val asOf: LocalDate, val zone: String = ZoneId.systemDefault().id) {
    init { require(start < endExclusive) }
    private val from = start.toString()
    private val until = endExclusive.toString()
    private val cutoff = asOf.toString()
    fun contains(date: String): Boolean = date >= from && date < until && date <= cutoff
    val provisional: Boolean get() = asOf < endExclusive.minusDays(1)
    companion object {
        fun month(month: YearMonth, asOf: LocalDate) = FinancePeriod(month.atDay(1), month.plusMonths(1).atDay(1), asOf)
    }
}

enum class FinancialCoverage { SUCCESS, EMPTY, INCOMPLETE, ERROR }

data class PeriodActivity(val income: Long, val spending: Long, val count: Int) {
    val difference: Long get() = Math.subtractExact(income, spending)
}

internal fun Iterable<Long>.sumMoney(): Long = fold(0L, Math::addExact)

/** This projection shares the consumption basis used by charts, reports and ledger tools. */
object FinancialActivity {
    fun spending(entry: Entry): Long = when (entry.type) {
        "Expense" -> entry.amount
        "Refund" -> -entry.amount
        else -> 0
    }

    fun income(entry: Entry): Long = if (entry.type == "Income") entry.amount else 0

    fun rows(entries: List<Entry>, period: FinancePeriod): List<Entry> =
        entries.filter { !it.deleted && period.contains(it.date) }

    fun totals(rows: List<Entry>): PeriodActivity = PeriodActivity(
        rows.map(::income).sumMoney(), rows.map(::spending).sumMoney(), rows.size
    )
}

data class CashMovements(
    val income: Long,
    val operatingSpending: Long,
    val debtPrincipal: Long,
    val financingIn: Long,
    val financingOut: Long,
    val boundary: Long,
    val adjustments: Long
) {
    val surplus: Long get() = listOf(income, -operatingSpending, -debtPrincipal).sumMoney()
    val change: Long get() = listOf(surplus, financingIn, -financingOut, boundary, adjustments).sumMoney()
}

data class ReportPosition(val opening: Long, val closing: Long, val cash: CashMovements, val coverage: FinancialCoverage) {
    val unreconciled: Long get() = Math.subtractExact(Math.subtractExact(closing, opening), cash.change)
}

data class ReportCategory(val name: String, val net: Long, val gross: Long, val assigned: Long?) {
    val variance: Long? get() = assigned?.let { Math.subtractExact(gross, it) }
}

data class FinancialReportSnapshot(
    val period: FinancePeriod,
    val month: YearMonth,
    val activity: PeriodActivity,
    val previous: PeriodActivity,
    val chart: V6FlowData.Presentation,
    val incomeByCategory: Map<String, Long>,
    val categories: List<ReportCategory>,
    val position: ReportPosition?,
    val trackedAssets: Long?,
    val recordedYield: Long?,
    val debtDue: ObligationResult,
    val verifiedSavingsMovement: Long?,
    val ratioCashSurplus: BigDecimal?,
    val ratioDebtService: BigDecimal?,
    val health: ReportHealth,
    val revision: String,
    val coverage: FinancialCoverage
)

object FinancialReport {
    fun ratio(numerator: Long, denominator: Long): BigDecimal? = if (denominator <= 0) null else
        numerator.toBigDecimal().multiply(BigDecimal.valueOf(100)).divide(denominator.toBigDecimal(), 1, RoundingMode.HALF_UP)

    fun create(snapshot: FinancialSnapshot, month: YearMonth, tab: String = "Overview", preferences: ReportPreferences = ReportPreferences()): FinancialReportSnapshot {
        val period = FinancePeriod.month(month, snapshot.today)
        val rows = FinancialActivity.rows(snapshot.entries, period)
        val previous = FinancialActivity.rows(snapshot.entries, FinancePeriod.month(month.minusMonths(1), snapshot.today))
        val activity = FinancialActivity.totals(rows)
        val net = Finance.categoryTotals(rows, month, false, today = snapshot.today)
        val gross = Finance.categoryTotals(rows, month, false, includeRefund = false, today = snapshot.today)
        val budgets = Finance.budgetMonths(snapshot.budgets, snapshot.entries, month, snapshot.today)
        val assigned = budgets.associate { it.category to it.assigned }
        val categories = (net.keys + gross.keys + assigned.keys).sorted().map {
            ReportCategory(it, net[it] ?: 0, gross[it] ?: 0, assigned[it])
        }
        val liquid = snapshot.accounts.filter { it.included && it.type !in setOf("Credit", "Investment") }
        val liquidIds = liquid.mapTo(mutableSetOf()) { it.id }
        val position = if (liquid.isEmpty() || month.atDay(1) > snapshot.today) null else {
            val opening = Finance.balances(liquid, snapshot.entries, period.start.minusDays(1)).values.sumMoney()
            val closing = Finance.balances(liquid, snapshot.entries, minOf(snapshot.today, period.endExclusive.minusDays(1))).values.sumMoney()
            val cash = cashMovements(rows, liquidIds)
            val result = ReportPosition(opening, closing, cash, FinancialCoverage.SUCCESS)
            if (result.unreconciled != 0L) result.copy(coverage = FinancialCoverage.INCOMPLETE) else result
        }
        val assets = snapshot.accounts.filter { it.included && it.type != "Credit" }
        val assetBalance = if (assets.isEmpty() || month.atDay(1) > snapshot.today) null else
            Finance.balances(assets, snapshot.entries, minOf(snapshot.today, period.endExclusive.minusDays(1))).values.sumMoney()
        val savingsIds = snapshot.accounts.filter { it.included && it.type == "Savings" }.mapTo(mutableSetOf()) { it.id }
        val savingRows = rows.filter { it.type in SavingsTransfers.movementTypes && ((it.destination in savingsIds) != (it.account in savingsIds)) }
        val savings = savingRows.takeIf { it.isNotEmpty() }?.map { if (it.destination in savingsIds) it.amount else -it.amount }?.sumMoney()
        // Settled principal plus linked interest/fee entries appear once in actual cash service.
        val debtBillIds = snapshot.bills.filter { it.installmentId.isNotBlank() || it.loanAccount.isNotBlank() }.mapTo(mutableSetOf()) { it.id }
        val debtCharges = rows.filter { it.account in liquidIds && it.type == "Expense" && it.billId in debtBillIds }
            .map { it.amount }.sumMoney()
        val essentials = categories.filter { it.name in preferences.essential }.takeIf { it.isNotEmpty() }?.map { it.net }?.sumMoney()
        val discretionary = categories.filter { it.name in preferences.discretionary }.takeIf { it.isNotEmpty() }?.map { it.net }?.sumMoney()
        val reserveAccounts = liquid.filter { it.id in preferences.reserves && it.type in setOf("Bank","Cash","Savings","E-wallet") }
        val reserve = reserveAccounts.takeIf { it.isNotEmpty() && month.atDay(1) <= snapshot.today }?.let {
            Finance.balances(it,snapshot.entries,minOf(snapshot.today,period.endExclusive.minusDays(1))).values.sumMoney().coerceAtLeast(0)
        }
        // A partial month is not a monthly reserve baseline. Use the previous full calendar month.
        val reserveMonth = month.minusMonths(1).takeIf { period.provisional } ?: month
        val costs = Finance.categoryTotals(snapshot.entries,reserveMonth,false,today=snapshot.today)
            .filterKeys { it in preferences.essential }.values.sumMoney().takeIf { it > 0 }
        val health = ReportHealth(essentials?.let { ratio(it,activity.income) },discretionary?.let { ratio(it,activity.income) },
            costs,reserve,if (reserve != null && costs != null) reserve.toBigDecimal().divide(costs.toBigDecimal(),1,RoundingMode.HALF_UP) else null,preferences)
        return FinancialReportSnapshot(
            period, month, activity, FinancialActivity.totals(previous),
            V6FlowData.presentation(snapshot.entries, month, tab, snapshot.today),
            Finance.categoryTotals(rows, month, true, today = snapshot.today), categories, position, assetBalance,
            rows.filter { it.type == "Income" && (it.method in setOf("interest", "scheduled_interest", "monthly_interest") || (it.method == "monthly_account" && it.id.endsWith("-interest"))) }
                .takeIf { it.isNotEmpty() }?.map { it.amount }?.sumMoney(),
            FinancialObligations.read(snapshot, period.start, period.endExclusive), savings,
            position?.takeIf { it.coverage == FinancialCoverage.SUCCESS }?.let { ratio(it.cash.surplus, it.cash.income) },
            position?.takeIf { it.coverage == FinancialCoverage.SUCCESS }?.let {
                ratio(Math.addExact(it.cash.debtPrincipal, debtCharges), it.cash.income)
            },
            health,
            snapshot.revision + ":" + preferences.hashCode(),
            if (snapshot.accounts.isEmpty()) FinancialCoverage.INCOMPLETE else if (rows.isEmpty()) FinancialCoverage.EMPTY else FinancialCoverage.SUCCESS
        )
    }

    private fun cashMovements(rows: List<Entry>, liquid: Set<String>): CashMovements {
        var income = 0L
        var consumption = 0L
        var principal = 0L
        var borrowed = 0L
        var lent = 0L
        var boundary = 0L
        var adjustments = 0L
        for (entry in rows) {
            val fromLiquid = entry.account in liquid
            val toLiquid = entry.destination in liquid
            val amount = entry.amount
            if (entry.type in SavingsTransfers.movementTypes && fromLiquid != toLiquid) {
                boundary = Math.addExact(boundary, if (toLiquid) amount else -amount)
                continue
            }
            if (!fromLiquid) continue
            when (entry.type) {
                "Income" -> income = Math.addExact(income, amount)
                "Expense", "Refund" -> consumption = Math.addExact(consumption, FinancialActivity.spending(entry))
                "Loan payment", "Repay" -> principal = Math.addExact(principal, amount)
                "Borrow", "Collect" -> borrowed = Math.addExact(borrowed, amount)
                "Lend" -> lent = Math.addExact(lent, amount)
                "Balance adjustment" -> adjustments = Math.addExact(adjustments, if (entry.method == "balance_adjustment_in") amount else -amount)
            }
        }
        return CashMovements(income, consumption, principal, borrowed, lent, boundary, adjustments)
    }
}
