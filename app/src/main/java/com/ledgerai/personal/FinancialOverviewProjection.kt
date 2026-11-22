package com.ledgerai.personal

import java.time.LocalDate
import java.time.YearMonth

data class CategorySpendSummary(
    val category: String,
    val amount: Long,
    val sharePercent: Int
)

data class FinancialOverviewResult(
    val month: YearMonth,
    val asOf: LocalDate,
    val liquidCash: Long,
    val reservesTotal: Long,
    val income: Long,
    val spending: Long,
    val netFlow: Long,
    val currentPeriodUnpaidObligations: Long,
    val overdueObligations: Long,
    val totalUnpaidObligations: Long,
    val payLaterUnpaid: Long,
    val committedBudgetRemaining: Long,
    val safeAfterObligations: Long,
    val safeAfterObligationsAndBudgets: Long,
    val goalRemaining: Long,
    val topSpendingCategories: List<CategorySpendSummary>,
    val topExpenseMerchants: List<Pair<String, Long>>,
    val obligationsCoverage: FinancialCoverage,
    val missingData: List<String>
) {
    fun toFactMap(money: (Long) -> String = { Money.format(it) }): Map<String, Any> = linkedMapOf(
        "month" to month.toString(),
        "as_of" to asOf.toString(),
        "currency" to "IDR",
        "liquid_cash" to money(liquidCash),
        "protected_reserves" to money(reservesTotal),
        "income" to money(income),
        "spending" to money(spending),
        "net_flow" to money(netFlow),
        "unpaid_obligations_period" to money(currentPeriodUnpaidObligations),
        "overdue_obligations" to money(overdueObligations),
        "total_unpaid_obligations" to money(totalUnpaidObligations),
        "paylater_unpaid" to money(payLaterUnpaid),
        "committed_budget_remaining" to money(committedBudgetRemaining),
        "safe_to_spend_after_obligations" to money(safeAfterObligations),
        "safe_to_spend_after_obligations_and_budgets" to money(safeAfterObligationsAndBudgets),
        "goals_remaining" to money(goalRemaining),
        "obligations_coverage" to obligationsCoverage.name,
        "top_spending_categories" to topSpendingCategories.map {
            mapOf("category" to it.category, "amount" to money(it.amount), "share_percent" to it.sharePercent)
        },
        "top_expense_contributors" to topExpenseMerchants.map { (name, amt) ->
            mapOf("merchant" to name, "amount" to money(amt))
        },
        "missing_data" to missingData
    )

    fun renderSummary(english: Boolean, partialDisclosure: Boolean = false): String {
        fun say(id: String, en: String) = if (english) en else id
        val parts = mutableListOf<String>()
        if (partialDisclosure) {
            parts += say(
                "Ringkasan multi-domain terhitung untuk $month (analisis lokal deterministik karena model AI lokal belum aktif):",
                "Computed multi-domain overview for $month (deterministic local summary while local LLM is unavailable):"
            )
        } else {
            parts += say("Ringkasan keuangan menyeluruh untuk $month:", "Comprehensive financial overview for $month:")
        }
        parts += say(
            "Kas likuid tersedia ${Money.format(liquidCash)}, cadangan terlindungi ${Money.format(reservesTotal)}.",
            "Tracked liquid cash is ${Money.format(liquidCash)}, protected reserves ${Money.format(reservesTotal)}."
        )
        parts += say(
            "Pemasukan ${Money.format(income)}, pengeluaran bersih ${Money.format(spending)} (selisih ${Money.format(netFlow)}).",
            "Income is ${Money.format(income)}, net spending ${Money.format(spending)} (net ${Money.format(netFlow)})."
        )
        parts += say(
            "Total kewajiban belum dibayar (jatuh tempo periode ini + lewat jatuh tempo) ${Money.format(totalUnpaidObligations)}, sisa anggaran terkomitmen ${Money.format(committedBudgetRemaining)}.",
            "Total unpaid obligations (period due + overdue) are ${Money.format(totalUnpaidObligations)}, remaining committed budgets ${Money.format(committedBudgetRemaining)}."
        )
        parts += say(
            "Dana aman setelah kewajiban ${Money.format(safeAfterObligations)}; setelah kewajiban dan sisa alokasi anggaran ${Money.format(safeAfterObligationsAndBudgets)}.",
            "Safe funds after obligations: ${Money.format(safeAfterObligations)}; after obligations and remaining budget allocations: ${Money.format(safeAfterObligationsAndBudgets)}."
        )
        if (topSpendingCategories.isNotEmpty()) {
            val top = topSpendingCategories.first()
            parts += say(
                "Pos pengeluaran terbesar saat ini: ${top.category} (${Money.format(top.amount)}, ${top.sharePercent}%).",
                "Largest spending driver: ${top.category} (${Money.format(top.amount)}, ${top.sharePercent}%)."
            )
        }
        if (missingData.isNotEmpty()) {
            parts += say("Catatan keterbatasan data: ${missingData.joinToString("; ")}.", "Data caveats: ${missingData.joinToString("; ")}.")
        }
        return parts.joinToString(" ")
    }
}

object FinancialOverviewProjection {
    fun project(
        snapshot: FinancialSnapshot,
        month: YearMonth,
        preferences: ReportPreferences = ReportPreferences()
    ): FinancialOverviewResult {
        val asOf = minOf(month.atEndOfMonth(), snapshot.today)
        val liquidAccounts = snapshot.accounts.filter {
            it.included && it.id !in preferences.reserves && it.type !in setOf("Credit", "Savings", "Investment")
        }
        val reserveAccounts = snapshot.accounts.filter {
            it.included && (it.id in preferences.reserves || it.type == "Savings")
        }
        val liquidCash = Finance.balances(liquidAccounts, snapshot.entries, asOf).values.sumMoney()
        val reservesTotal = Finance.balances(reserveAccounts, snapshot.entries, asOf).values.sumMoney()

        val period = FinancePeriod.month(month, snapshot.today)
        val rows = FinancialActivity.rows(snapshot.entries, period)
        val activity = FinancialActivity.totals(rows)

        val categoryMap = Finance.categoryTotals(rows, month, income = false, today = snapshot.today)
        val totalSpend = categoryMap.values.sumMoney().coerceAtLeast(1L)
        val topCategories = categoryMap.entries
            .filter { it.value > 0L }
            .sortedByDescending { it.value }
            .take(5)
            .map { (cat, amt) ->
                val share = ((amt * 100.0) / totalSpend).toInt().coerceIn(0, 100)
                CategorySpendSummary(cat, amt, share)
            }

        val topMerchants = rows.filter { it.type == "Expense" && it.amount > 0L }
            .groupBy { it.merchant.ifBlank { it.category } }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries
            .sortedByDescending { it.value }
            .take(5)
            .map { it.key to it.value }

        val periodObligations = FinancialObligations.read(snapshot, period.start, period.endExclusive)
        val overdueObligations = FinancialObligations.read(snapshot, LocalDate.of(1900, 1, 1), period.start)
        val periodUnpaid = periodObligations.unpaid
        val overdueUnpaid = overdueObligations.unpaid
        val totalUnpaid = Math.addExact(periodUnpaid, overdueUnpaid)

        val allCreditIds = snapshot.accounts.filter { it.type == "Credit" }.map { it.id }.toSet()
        val payLaterIds = snapshot.accounts.filter {
            it.loanKind.equals("PayLater", true) ||
                FinancialObligations.alias(it.name + it.provider).contains("paylater") ||
                FinancialObligations.alias(it.name + it.provider).contains("kredivo") ||
                FinancialObligations.alias(it.name + it.provider).contains("akulaku") ||
                FinancialObligations.alias(it.name + it.provider).contains("indodana") ||
                FinancialObligations.alias(it.name + it.provider).contains("atome")
        }.mapTo(mutableSetOf()) { it.id }

        val payLaterUnpaid = (periodObligations.rows + overdueObligations.rows)
            .filter { it.status == "Active" && (it.loanAccount in payLaterIds || (it.loanAccount in allCreditIds && FinancialObligations.alias(it.name).contains("paylater"))) }
            .sumOf { it.amount }

        val budgets = Finance.budgetMonths(snapshot.budgets, snapshot.entries, month, snapshot.today)
        val committedBudgetRemaining = budgets.sumOf { it.remaining.coerceAtLeast(0L) }
        val goalRemaining = snapshot.goals.sumOf {
            (it.target - Finance.goalSaved(it, snapshot.entries, snapshot.goals, asOf)).coerceAtLeast(0L)
        }

        val safeAfterObligations = Math.subtractExact(liquidCash, totalUnpaid)
        val safeAfterObligationsAndBudgets = Math.subtractExact(safeAfterObligations, committedBudgetRemaining)

        val obligationsCoverage = when {
            periodObligations.coverage == FinancialCoverage.INCOMPLETE ||
                overdueObligations.coverage == FinancialCoverage.INCOMPLETE -> FinancialCoverage.INCOMPLETE
            periodObligations.rows.isEmpty() && overdueObligations.rows.isEmpty() -> FinancialCoverage.EMPTY
            else -> FinancialCoverage.SUCCESS
        }

        val missingData = buildList {
            if (liquidAccounts.isEmpty()) add("Tidak ada rekening likuid aktif yang dicatat")
            if (rows.isEmpty()) add("Belum ada transaksi tercatat pada periode $month")
            if (budgets.isEmpty()) add("Belum ada alokasi anggaran aktif untuk $month")
            if (obligationsCoverage == FinancialCoverage.INCOMPLETE) {
                addAll(periodObligations.incompleteReasons)
                addAll(overdueObligations.incompleteReasons)
            }
        }.distinct()

        return FinancialOverviewResult(
            month = month,
            asOf = asOf,
            liquidCash = liquidCash,
            reservesTotal = reservesTotal,
            income = activity.income,
            spending = activity.spending,
            netFlow = activity.difference,
            currentPeriodUnpaidObligations = periodUnpaid,
            overdueObligations = overdueUnpaid,
            totalUnpaidObligations = totalUnpaid,
            payLaterUnpaid = payLaterUnpaid,
            committedBudgetRemaining = committedBudgetRemaining,
            safeAfterObligations = safeAfterObligations,
            safeAfterObligationsAndBudgets = safeAfterObligationsAndBudgets,
            goalRemaining = goalRemaining,
            topSpendingCategories = topCategories,
            topExpenseMerchants = topMerchants,
            obligationsCoverage = obligationsCoverage,
            missingData = missingData
        )
    }
}
