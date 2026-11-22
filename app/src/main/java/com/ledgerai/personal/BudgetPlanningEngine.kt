package com.ledgerai.personal

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.YearMonth

enum class BudgetScenario { CONSERVATIVE, BALANCED, SAVINGS_FOCUSED }

data class BudgetPlanningRequest(
    val month: YearMonth,
    val historyMonths: Int = 4,
    val scenario: BudgetScenario = BudgetScenario.BALANCED,
    val categoryKeys: Set<String> = emptySet(),
    val expectedIncome: Long? = null,
    val savingsTarget: Long? = null
)

data class BudgetLineEvidence(
    val historical: Long?,
    val obligations: Long,
    val carried: Long,
    val previousAssignment: Long?,
    val essential: Boolean,
    val discretionary: Boolean,
    val seasonal: Long?,
    val exceptional: Long?,
    val overruled: Boolean = false,
    val adjustment: Long = 0,
    val spent: Long = 0
)

data class BudgetPlanningEvidence(
    val historyMonths: Int,
    val observedMonths: Int,
    val partialDays: Int,
    val actualIncome: Long?,
    val actualSpending: Long?,
    val historicalIncome: Long?,
    val expectedIncome: Long?,
    val recordedOperatingCash: Long?,
    val outsideAllocationObligations: Long,
    val savings: Long,
    val requestedSavings: Long?,
    val scenario: BudgetScenario,
    val incompleteSchedules: Boolean,
    val unmappedExpenses: Long,
    val unallocatedObligations: Long,
    val fullBudget: Boolean,
    val reserveIds: Set<String>,
    val asOf: String,
    val currentPeriod: Boolean = false,
    val historicalSpending: Long? = null,
    val existingGoalPace:Long?=null,
    val requestedHistoryMonths: Int = historyMonths,
    val observedCompletedMonths: Int = observedMonths,
    val missingInformation: List<String> = emptyList(),
    val confidenceLevel: String = when {
        observedCompletedMonths >= 3 -> "high"
        observedMonths >= 1 -> "medium"
        else -> "preliminary"
    }
) {
    fun requirement(lines: List<BudgetPlanLine>): Long =
        listOf(lines.map { it.amount }.sumMoney(), outsideAllocationObligations, savings).sumMoney()
    fun cashShortfall(lines: List<BudgetPlanLine>): Long? =
        recordedOperatingCash?.let { cash ->
            val cost = if (currentPeriod) lines.map { line ->
                val evidence = line.evidence
                (line.amount + (evidence?.carried ?: 0) + (evidence?.adjustment ?: 0) - (evidence?.spent ?: 0)).coerceAtLeast(0)
            }.sumMoney() else lines.map { it.amount }.sumMoney()
            Math.subtractExact(listOf(cost,outsideAllocationObligations,savings).sumMoney(),cash).coerceAtLeast(0)
        }

    fun uncoveredBills(lines: List<BudgetPlanLine>): Long = lines.map { line ->
        val basis = line.evidence ?: return@map 0L
        val available = (line.amount + basis.carried + basis.adjustment - basis.spent).coerceAtLeast(0)
        (basis.obligations-available).coerceAtLeast(0)
    }.sumMoney()
    fun incomeShortfall(lines: List<BudgetPlanLine>): Long? =
        (expectedIncome ?: historicalIncome)?.let { Math.subtractExact(requirement(lines),it).coerceAtLeast(0) }
}

object BudgetPlanningEngine {
    fun recommend(
        snapshot: FinancialSnapshot, request: BudgetPlanningRequest, categories: List<Category>,
        preferences: ReportPreferences = ReportPreferences(), personalized:PlanningMemory=PlanningMemory()
    ): BudgetPlanProposal {
        val current = YearMonth.from(snapshot.today)
        require(request.month in current..current.plusMonths(1)) { "Choose this month or next month." }
        require(request.historyMonths in 1..12) { "Use 1 to 12 months." }
        require(listOfNotNull(request.expectedIncome,request.savingsTarget).all { it in 0..Money.MAX })
        val all = categories.filter { !it.archived && it.group == "Expense" }.distinctBy { it.key }
        require(all.map { it.key }.toSet().containsAll(request.categoryKeys)) { "Unknown expense category." }
        val chosen = all.filter { request.categoryKeys.isEmpty() || it.key in request.categoryKeys }
        require(chosen.size <= BudgetPlanRules.MAX_LINES) { "Choose a smaller set of categories for review." }
        val ledgerRows = snapshot.entries.filter { !it.deleted && it.date <= snapshot.today.toString() }
        val byMonth = ledgerRows.groupBy { it.date.take(7) }
        val requestedHistory = (1L..request.historyMonths.toLong()).map { current.minusMonths(it) }
        // Missing months remain missing. The earliest month can be an incomplete ledger import.
        val earliest = ledgerRows.minOfOrNull { it.date }
        val observed = requestedHistory.filter { month ->
            val rows = byMonth[month.toString()].orEmpty()
            rows.any { it.type == "Income" || it.type == "Expense" || it.type == "Refund" } &&
                earliest?.let { it <= month.atDay(1).toString() || it.take(7) == month.toString() && rows.size >= 2 } == true
        }
        fun gross(month: YearMonth) = Finance.categoryTotals(byMonth[month.toString()].orEmpty(),month,false,false,snapshot.today)
        val monthly = observed.map(::gross)
        val actualRows = byMonth[current.toString()].orEmpty()
        val actual = FinancialActivity.totals(actualRows)
        val currentGross = gross(current)
        val seasonal = gross(request.month.minusYears(1))
        val targetBudget = Finance.budgetMonths(snapshot.budgets,snapshot.entries,request.month,snapshot.today).associateBy { it.category }
        val obligationStart = request.month.atDay(1)
        val obligationEnd = request.month.plusMonths(1).atDay(1)
        val bills = FinancialObligations.read(snapshot,obligationStart,obligationEnd)
        val due = bills.rows.filter { it.status == "Active" }
        fun debt(bill: Bill) = bill.installmentId.isNotBlank() || bill.loanAccount.isNotBlank()
        val debtDue = due.filter(::debt).map { it.amount }.sumMoney()
        val dueByCategory = due.filterNot(::debt).groupBy { Taxonomy.canonical(it.category) }
            .mapValues { (_, rows) -> rows.map { it.amount }.sumMoney() }
        val knownCategories = all.mapTo(mutableSetOf()) { Taxonomy.canonical(it.name) }
        val chosenNames = chosen.mapTo(mutableSetOf()) { Taxonomy.canonical(it.name) }
        val unmappedDue = dueByCategory.filterKeys { it !in knownCategories }.values.sumMoney()
        val excludedDue = dueByCategory.filterKeys { it !in chosenNames }.values.sumMoney()
        val activeGoals = snapshot.goals.filter { it.target > 0 && it.due >= snapshot.today.toString() }
        val savingsFromGoals = activeGoals.map { goal ->
            val dueMonth = runCatching { YearMonth.parse(goal.due.take(7)) }.getOrDefault(request.month)
            val months = (java.time.temporal.ChronoUnit.MONTHS.between(request.month,dueMonth)+1).coerceAtLeast(1)
            val remaining = (goal.target-Finance.goalSaved(goal,snapshot.entries,snapshot.goals,snapshot.today)).coerceAtLeast(0)
            BigDecimal.valueOf(remaining).divide(BigDecimal.valueOf(months),0,RoundingMode.CEILING).longValueExact()
        }.sumMoney()
        val cashAccounts = snapshot.accounts.filter { it.included && it.id !in preferences.reserves && it.type !in setOf("Credit","Savings","Investment") }
        val isCurrent = request.month == current
        val cash = if (cashAccounts.isEmpty()) null else {
            val unassigned = Finance.availableToAssign(cashAccounts,snapshot.entries,snapshot.budgets,snapshot.today)
            val replaceable = if (isCurrent) targetBudget.values.filter { it.category in chosenNames }
                .map { it.remaining.coerceAtLeast(0) }.sumMoney() else 0L
            Math.addExact(unassigned,replaceable).coerceAtLeast(0)
        }
        val historyTotals = observed.map { month -> FinancialActivity.totals(byMonth[month.toString()].orEmpty()) }
        val incomes = historyTotals.map { it.income }
        val actualObserved = actualRows.any { it.type == "Income" || it.type == "Expense" || it.type == "Refund" }
        val effectiveObservedMonths = observed.size + if (observed.isEmpty() && actualObserved) 1 else 0
        val historicalIncome = incomes.takeIf { it.isNotEmpty() }?.let(::median)
            ?: actual.income.takeIf { actualObserved && it > 0L }
        val historicalSpendingValue = historyTotals.map { it.spending }.takeIf { it.isNotEmpty() }?.let(::median)
            ?: actual.spending.takeIf { actualObserved && it > 0L }
        val savings = request.savingsTarget ?: personalized.saving(request.expectedIncome ?: historicalIncome)
        val missingInfo = buildList {
            if (observed.size < request.historyMonths) {
                add("Diminta analisis ${request.historyMonths} bulan; tersedia ${observed.size} bulan penuh" +
                    if (actualObserved && observed.isEmpty()) " plus bulan berjalan $current" else "")
            }
            if (bills.coverage == FinancialCoverage.INCOMPLETE) add("Cakupan jadwal tagihan atau cicilan belum lengkap")
            if (cashAccounts.isEmpty()) add("Tidak ada rekening kas operasional aktif")
            if (historicalIncome == null && request.expectedIncome == null) add("Pemasukan terkonfirmasi belum tersedia")
        }
        val confidence = when {
            observed.size >= 3 -> "high"
            effectiveObservedMonths >= 1 -> "preliminary"
            else -> "baseline_only"
        }
        val facts = BudgetPlanningEvidence(
            request.historyMonths,effectiveObservedMonths,snapshot.today.dayOfMonth,
            actual.income.takeIf { actualRows.isNotEmpty() },actual.spending.takeIf { actualRows.isNotEmpty() },
            historicalIncome,request.expectedIncome,
            cash,Math.addExact(debtDue,excludedDue),savings ?: savingsFromGoals,savings,request.scenario,
            bills.coverage == FinancialCoverage.INCOMPLETE,
            currentGross.filterKeys { it !in knownCategories }.values.sumMoney(),unmappedDue,
            request.categoryKeys.isEmpty(),preferences.reserves,snapshot.today.toString(),isCurrent,
            historicalSpendingValue,savingsFromGoals.takeIf { activeGoals.isNotEmpty() },
            requestedHistoryMonths=request.historyMonths,
            observedCompletedMonths=observed.size,
            missingInformation=missingInfo,
            confidenceLevel=confidence
        )
        val lines = chosen.map { category ->
            val name = Taxonomy.canonical(category.name)
            val history = monthly.map { it[name] ?: 0L }
            val typical = history.takeIf { it.isNotEmpty() }?.let(::median)
            val essential = name in preferences.essential
            val discretionary = name in preferences.discretionary
            val thisMonth = currentGross[name]
            val normalized = if (snapshot.today.dayOfMonth >= 10 &&
                earliest?.let { it <= current.atDay(1).toString() } == true && thisMonth != null) {
                BigDecimal.valueOf(thisMonth).multiply(BigDecimal.valueOf(current.lengthOfMonth().toLong()))
                    .divide(BigDecimal.valueOf(snapshot.today.dayOfMonth.toLong()),0,RoundingMode.HALF_UP).longValueExact()
            } else null
            val previous = targetBudget[name]
            val planned = previous?.allocation?.amount
                ?: snapshot.budgets.filter { it.month <= current.toString() && Taxonomy.canonical(it.category) == name }
                    .maxByOrNull { it.month }?.amount
            val firm = dueByCategory[name] ?: 0
            val seasonalValue = seasonal[name]?.takeIf { it > (typical ?: 0) }
            val exceptional = history.maxOrNull()?.takeIf { peak -> peak > (typical ?: 0) && (typical == 0L || peak - (typical ?: 0) > (typical ?: 0)) }
            val balanced = typical ?: normalized ?: thisMonth?.takeIf { observed.isEmpty() && it > 0L } ?: planned ?: 0L
            val estimate = when {
                discretionary && request.scenario == BudgetScenario.SAVINGS_FOCUSED ->
                    history.filter { it > 0 }.minOrNull() ?: balanced
                request.scenario == BudgetScenario.CONSERVATIVE ->
                    maxOf(balanced,normalized ?: 0,seasonalValue ?: 0,if (essential) exceptional ?: 0 else 0)
                essential -> maxOf(balanced,planned ?: 0)
                else -> balanced
            }
            val carry = previous?.carried ?: 0
            val adjustment = previous?.allocation?.adjustment ?: 0
            val spent = if (isCurrent) thisMonth ?: 0 else 0
            val assignment = (maxOf(estimate,Math.addExact(firm,spent))-carry-adjustment).coerceIn(0,Money.MAX)
            BudgetPlanLine(category.key,name,assignment,previous?.allocation,
                BudgetLineEvidence(typical,firm,carry,planned,essential,discretionary,seasonalValue,exceptional,
                    adjustment=adjustment,spent=spent))
        }.sortedBy { it.name }
        return BudgetPlanProposal(request.month.toString(),lines,facts)
    }

    fun revise(plan: BudgetPlanProposal, amounts: Map<String,Long>): BudgetPlanProposal {
        require(amounts.isNotEmpty() && plan.lines.map { it.key }.toSet().containsAll(amounts.keys)) { "Choose categories in this draft." }
        require(amounts.values.all { it in 0..Money.MAX }) { "Use valid allocation amounts." }
        val rows = plan.lines.map { line -> amounts[line.key]?.let {
            line.copy(amount=it,evidence=line.evidence?.copy(overruled=true))
        } ?: line }
        return plan.copy(lines=rows,revision=Math.addExact(plan.revision,1))
    }

    private fun median(values: List<Long>): Long {
        val ordered = values.sorted()
        val high = ordered.size / 2
        if (ordered.size % 2 != 0) return ordered[high]
        return BigDecimal.valueOf(ordered[high-1]).add(BigDecimal.valueOf(ordered[high]))
            .divide(BigDecimal.valueOf(2),0,RoundingMode.HALF_UP).longValueExact()
    }
}
