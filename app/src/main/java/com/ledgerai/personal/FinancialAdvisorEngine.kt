package com.ledgerai.personal

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.abs

data class AdvisorMonthSummary(
    val month: YearMonth,
    val provisional: Boolean,
    val income: Long,
    val detectedSalary: Long,
    val topIncomeSources: List<Pair<String, Long>>,
    val netSpending: Long,
    val surplusOrDeficit: Long,
    val savingsRatePercent: Double?
)

data class AdvisorCategoryDelta(
    val category: String,
    val essential: Boolean,
    val discretionary: Boolean,
    val lastMonthSpend: Long,
    val targetMonthSpend: Long,
    val deltaAmount: Long,
    val deltaPercent: Double?,
    val lastMonthSharePercent: Double,
    val targetMonthSharePercent: Double,
    val topMerchantsLastMonth: List<Pair<String, Long>>,
    val topMerchantsTargetMonth: List<Pair<String, Long>>,
    val unpaidBillsTargetMonth: Long
)

data class AdvisorAccountBalance(
    val id: String,
    val name: String,
    val type: String,
    val balance: Long,
    val isReserve: Boolean,
    val isPayLater: Boolean
)

data class AdvisorObligationItem(
    val name: String,
    val amount: Long,
    val due: String,
    val category: String,
    val isInstallmentOrPayLater: Boolean,
    val overdue: Boolean
)

data class AdvisorGoalProgress(
    val name: String,
    val target: Long,
    val saved: Long,
    val remaining: Long,
    val due: String,
    val requiredMonthlyPace: Long
)

data class AdvisorCategoryAllocation(
    val category: String,
    val essential: Boolean,
    val baselineSpend: Long,
    val currentSpentInTargetMonth: Long,
    val billFloor: Long,
    val recommendedCap: Long,
    val reductionFromBaseline: Long,
    val note: String = ""
)

data class AdvisorBudgetScenario(
    val scenario: BudgetScenario,
    val labelId: String,
    val labelEn: String,
    val targetSavings: Long,
    val savingsPercentOfIncome: Double?,
    val fixedObligations: Long,
    val totalCategoryBudget: Long,
    val totalPlannedOutflow: Long,
    val remainingBuffer: Long,
    val feasible: Boolean,
    val shortfall: Long,
    val allocations: List<AdvisorCategoryAllocation>,
    val topCuts: List<AdvisorCategoryAllocation>,
    val feasibilityNoteId: String,
    val feasibilityNoteEn: String
)

data class AdvisorLedgerDossier(
    val targetMonth: YearMonth,
    val lastMonth: YearMonth,
    val asOf: LocalDate,
    val monthlyHistory: List<AdvisorMonthSummary>,
    val targetMonthSummary: AdvisorMonthSummary,
    val lastMonthSummary: AdvisorMonthSummary,
    val incomeBasis: Long,
    val incomeBasisSource: String,
    val detectedSalaryMonthly: Long,
    val categoryBreakdown: List<AdvisorCategoryDelta>,
    val accounts: List<AdvisorAccountBalance>,
    val totalLiquidCash: Long,
    val totalSavings: Long,
    val totalCreditDebt: Long,
    val totalPayLaterDebt: Long,
    val netWorth: Long,
    val targetMonthUnpaidObligationsTotal: Long,
    val nextMonthUnpaidObligationsTotal: Long,
    val overdueObligationsTotal: Long,
    val obligationsCoverage: FinancialCoverage,
    val targetMonthObligations: List<AdvisorObligationItem>,
    val nextMonthObligations: List<AdvisorObligationItem>,
    val overdueObligations: List<AdvisorObligationItem>,
    val goals: List<AdvisorGoalProgress>,
    val emergencyReserve: Long?,
    val emergencyCostBasis: Long?,
    val emergencyRunwayMonths: Double?,
    val requestedSavingsTarget: Long?,
    val qualitativeMultiMillionSavings: Boolean,
    val maximizeSavingsRequested: Boolean,
    val scenarios: List<AdvisorBudgetScenario>,
    val missingDataDisclosures: List<String>,
    val warnings: List<String>
)

/**
 * Pure, deterministic financial advisory engine that hydrates multi-month ledger facts
 * and produces mathematically verified savings-first budget scenarios.
 */
object FinancialAdvisorEngine {

    private val defaultEssentialNames = setOf(
        "Home & Utilities", "Housing", "Rent", "Bills & Utilities", "Utilities & Bills",
        "Groceries", "Health", "Health & Wellness", "Transport", "Transportation",
        "Education & Work", "Education", "Fees & Taxes"
    ).mapTo(mutableSetOf()) { Taxonomy.normalized(it) }

    private val salaryKeywordRegex = Regex("(?i)\\b(gaji|salary|payroll|thr|upah|penghasilan utama)\\b")

    /**
     * Resolves the target budget/advisory month without letting a historical reference like
     * "berdasarkan performa bulan lalu" override an explicit "bulan ini" or "bulan depan" target.
     */
    fun resolveTargetMonth(query: String, selectedMonth: YearMonth, today: LocalDate): YearMonth {
        Regex("20\\d{2}-(?:0[1-9]|1[0-2])").find(query)?.value?.let { return YearMonth.parse(it) }
        val currentMonth = YearMonth.from(today)
        val hasThisMonth = Regex("(?i)\\b(?:bulan ini|this month)\\b").containsMatchIn(query)
        val hasNextMonth = Regex("(?i)\\b(?:bulan depan|bulan mendatang|next month)\\b").containsMatchIn(query)
        val hasLastMonth = Regex("(?i)\\b(?:bulan lalu|last month)\\b").containsMatchIn(query)
        val lastMonthIsReferenceOnly = Regex("(?i)\\b(?:berdasarkan|performa|dibanding|compare|vs|versus|dari|from|based on)\\b[^.?!]{0,30}\\b(?:bulan lalu|last month)\\b").containsMatchIn(query)
        return when {
            hasNextMonth && !Regex("(?i)\\bbudget(?:ing)?\\s+bulan ini\\b").containsMatchIn(query) -> currentMonth.plusMonths(1)
            hasThisMonth -> currentMonth
            hasLastMonth && !lastMonthIsReferenceOnly -> currentMonth.minusMonths(1)
            else -> FinancialAgent.period(query, selectedMonth, today).let { resolved ->
                if (lastMonthIsReferenceOnly && resolved == currentMonth.minusMonths(1)) currentMonth else resolved
            }
        }
    }

    fun buildDossier(
        snapshot: FinancialSnapshot,
        targetMonth: YearMonth,
        categories: List<Category>,
        preferences: ReportPreferences = ReportPreferences(),
        query: String = ""
    ): AdvisorLedgerDossier {
        val currentMonth = YearMonth.from(snapshot.today)
        val lastMonth = targetMonth.minusMonths(1)
        val historyMonths = (3L downTo 0L).map { targetMonth.minusMonths(it) }
        val monthlyHistory = historyMonths.map { summarizeMonth(snapshot, it) }
        val targetMonthSummary = monthlyHistory.last()
        val lastMonthSummary = monthlyHistory[monthlyHistory.size - 2]
        val completedPriorSummaries = monthlyHistory.dropLast(1).filter { !it.provisional && (it.income > 0L || it.netSpending > 0L) }

        val statedIncome = BudgetPlanLanguage.advisoryStatedIncome(query)
        val priorSalaries = completedPriorSummaries.mapNotNull { it.detectedSalary.takeIf { s -> s > 0L } }
        val priorIncomes = completedPriorSummaries.mapNotNull { it.income.takeIf { inc -> inc > 0L } }

        val detectedSalaryMonthly = targetMonthSummary.detectedSalary.takeIf { it > 0L }
            ?: lastMonthSummary.detectedSalary.takeIf { it > 0L }
            ?: medianOrZero(priorSalaries)

        val (incomeBasis, incomeBasisSource) = when {
            statedIncome != null && statedIncome > 0L -> statedIncome to "user_stated"
            targetMonthSummary.detectedSalary > 0L -> targetMonthSummary.income.coerceAtLeast(targetMonthSummary.detectedSalary) to "recorded_target_month"
            lastMonthSummary.income > 0L -> lastMonthSummary.income to "recorded_last_month"
            priorIncomes.isNotEmpty() -> medianOrZero(priorIncomes) to "median_prior_months"
            targetMonthSummary.income > 0L -> targetMonthSummary.income to "recorded_target_month"
            else -> 0L to "missing"
        }

        // Obligations across targetMonth, nextMonth, and overdue prior to targetMonth
        val targetObligationRes = FinancialObligations.read(snapshot, targetMonth.atDay(1), targetMonth.plusMonths(1).atDay(1))
        val nextObligationRes = FinancialObligations.read(snapshot, targetMonth.plusMonths(1).atDay(1), targetMonth.plusMonths(2).atDay(1))
        val overdueObligationRes = FinancialObligations.read(snapshot, LocalDate.of(1900, 1, 1), targetMonth.atDay(1))

        val targetActiveBills = targetObligationRes.rows.filter { it.status == "Active" }
        val nextActiveBills = nextObligationRes.rows.filter { it.status == "Active" }
        val overdueActiveBills = overdueObligationRes.rows.filter { it.status == "Active" }

        fun isDebtBill(bill: Bill): Boolean =
            bill.installmentId.isNotBlank() ||
                bill.loanAccount.isNotBlank() ||
                FinancialObligations.alias(bill.name).contains("paylater") ||
                FinancialObligations.alias(bill.name).contains("cicilan")

        fun toObligationItem(bill: Bill, overdue: Boolean) = AdvisorObligationItem(
            name = bill.name,
            amount = bill.amount,
            due = bill.due,
            category = Taxonomy.canonical(bill.category),
            isInstallmentOrPayLater = isDebtBill(bill),
            overdue = overdue
        )

        val targetObligationItems = targetActiveBills.sortedBy { it.due }.map { toObligationItem(it, it.due < snapshot.today.toString()) }
        val nextObligationItems = nextActiveBills.sortedBy { it.due }.map { toObligationItem(it, false) }
        val overdueObligationItems = overdueActiveBills.sortedBy { it.due }.map { toObligationItem(it, true) }

        val obligationsCoverage = when {
            targetObligationRes.coverage == FinancialCoverage.INCOMPLETE ||
                nextObligationRes.coverage == FinancialCoverage.INCOMPLETE ||
                overdueObligationRes.coverage == FinancialCoverage.INCOMPLETE -> FinancialCoverage.INCOMPLETE
            targetActiveBills.isEmpty() && nextActiveBills.isEmpty() && overdueActiveBills.isEmpty() -> FinancialCoverage.EMPTY
            else -> FinancialCoverage.SUCCESS
        }

        // Category breakdown: lastMonth vs targetMonth
        val lastMonthRows = FinancialActivity.rows(snapshot.entries, FinancePeriod.month(lastMonth, snapshot.today))
        val targetMonthRows = FinancialActivity.rows(snapshot.entries, FinancePeriod.month(targetMonth, snapshot.today))
        val lastMonthCatMap = Finance.categoryTotals(lastMonthRows, lastMonth, income = false, includeRefund = true, today = snapshot.today)
        val targetMonthCatMap = Finance.categoryTotals(targetMonthRows, targetMonth, income = false, includeRefund = true, today = snapshot.today)

        val priorCatMaps = historyMonths.dropLast(1).map { m ->
            val r = FinancialActivity.rows(snapshot.entries, FinancePeriod.month(m, snapshot.today))
            Finance.categoryTotals(r, m, income = false, includeRefund = true, today = snapshot.today)
        }

        val activeExpenseCategories = categories
            .filter { !it.archived && it.group == "Expense" }
            .map { Taxonomy.canonical(it.name) }
            .distinct()

        val allObservedCategoryNames = (activeExpenseCategories + lastMonthCatMap.keys + targetMonthCatMap.keys +
            priorCatMaps.flatMap { it.keys } + targetActiveBills.filterNot(::isDebtBill).map { Taxonomy.canonical(it.category) })
            .filter { it.isNotBlank() }
            .distinct()

        val essentialCanonical = preferences.essential.mapTo(mutableSetOf()) { Taxonomy.canonical(it) }
        val discretionaryCanonical = preferences.discretionary.mapTo(mutableSetOf()) { Taxonomy.canonical(it) }

        val dueByCategory = targetActiveBills
            .filterNot(::isDebtBill)
            .groupBy { Taxonomy.canonical(it.category) }
            .mapValues { (_, list) -> list.sumOf { it.amount } }

        val totalLastSpend = lastMonthCatMap.values.filter { it > 0L }.sumMoney().coerceAtLeast(1L)
        val totalTargetSpend = targetMonthCatMap.values.filter { it > 0L }.sumMoney().coerceAtLeast(1L)

        fun topMerchantsByCategory(rows: List<Entry>): Map<String, List<Pair<String, Long>>> =
            rows.filter { it.type == "Expense" && it.amount > 0L }
                .groupBy { Taxonomy.canonical(it.category) }
                .mapValues { (_, catRows) ->
                    catRows.groupBy { it.merchant.ifBlank { it.category } }
                        .mapValues { (_, mRows) -> mRows.sumOf { it.amount } }
                        .entries
                        .sortedByDescending { it.value }
                        .take(3)
                        .map { it.key to it.value }
                }

        val lastMerchantsMap = topMerchantsByCategory(lastMonthRows)
        val targetMerchantsMap = topMerchantsByCategory(targetMonthRows)

        val categoryBreakdown = allObservedCategoryNames.mapNotNull { catName ->
            val lastSpend = (lastMonthCatMap[catName] ?: 0L).coerceAtLeast(0L)
            val targetSpend = (targetMonthCatMap[catName] ?: 0L).coerceAtLeast(0L)
            val unpaidBills = dueByCategory[catName] ?: 0L
            val priorAny = priorCatMaps.any { (it[catName] ?: 0L) > 0L }
            if (lastSpend == 0L && targetSpend == 0L && unpaidBills == 0L && !priorAny) return@mapNotNull null

            val norm = Taxonomy.normalized(catName)
            val isEssential = when {
                catName in essentialCanonical -> true
                catName in discretionaryCanonical -> false
                unpaidBills > 0L -> true
                else -> norm in defaultEssentialNames
            }
            val isDiscretionary = when {
                catName in discretionaryCanonical -> true
                catName in essentialCanonical -> false
                else -> !isEssential
            }
            val delta = Math.subtractExact(targetSpend, lastSpend)
            val deltaPct = if (lastSpend > 0L) roundOneDecimal((delta * 100.0) / lastSpend) else null
            val lastShare = if (lastMonthCatMap.values.any { it > 0L }) roundOneDecimal((lastSpend * 100.0) / totalLastSpend) else 0.0
            val targetShare = if (targetMonthCatMap.values.any { it > 0L }) roundOneDecimal((targetSpend * 100.0) / totalTargetSpend) else 0.0

            AdvisorCategoryDelta(
                category = catName,
                essential = isEssential,
                discretionary = isDiscretionary,
                lastMonthSpend = lastSpend,
                targetMonthSpend = targetSpend,
                deltaAmount = delta,
                deltaPercent = deltaPct,
                lastMonthSharePercent = lastShare,
                targetMonthSharePercent = targetShare,
                topMerchantsLastMonth = lastMerchantsMap[catName].orEmpty(),
                topMerchantsTargetMonth = targetMerchantsMap[catName].orEmpty(),
                unpaidBillsTargetMonth = unpaidBills
            )
        }.sortedWith(compareByDescending<AdvisorCategoryDelta> { maxOf(it.lastMonthSpend, it.targetMonthSpend) }.thenBy { it.category })

        // Accounts, balances, debt, net worth
        val includedAccounts = snapshot.accounts.filter { it.included }
        val liveBalances = Finance.balances(includedAccounts, snapshot.entries, snapshot.today)
        fun isPayLater(account: Account): Boolean {
            if (account.loanKind.equals("PayLater", true)) return true
            val alias = FinancialObligations.alias(account.name + account.provider)
            return alias.contains("paylater") || alias.contains("kredivo") || alias.contains("akulaku") ||
                alias.contains("indodana") || alias.contains("atome")
        }
        val accountList = includedAccounts.map { acc ->
            val bal = liveBalances[acc.id] ?: acc.opening
            AdvisorAccountBalance(
                id = acc.id,
                name = acc.name,
                type = acc.type,
                balance = bal,
                isReserve = acc.id in preferences.reserves || acc.type == "Savings",
                isPayLater = isPayLater(acc)
            )
        }
        val totalLiquidCash = accountList
            .filter { it.type in setOf("Bank", "E-wallet", "Cash") || (it.type !in setOf("Credit", "Savings", "Investment") && !it.isReserve) }
            .sumOf { it.balance }
        val totalSavings = accountList.filter { it.type == "Savings" }.sumOf { it.balance }
        val totalCreditDebt = accountList.filter { it.type == "Credit" }.sumOf { (-it.balance).coerceAtLeast(0L) }
        val totalPayLaterDebt = accountList.filter { it.type == "Credit" && it.isPayLater }.sumOf { (-it.balance).coerceAtLeast(0L) }
        val netWorth = Finance.netWorth(snapshot.accounts, snapshot.entries)

        // Goals & emergency runway
        val reportMonth = if (targetMonth > currentMonth) currentMonth else targetMonth
        val report = FinancialReport.create(snapshot, reportMonth, "Overview", preferences)
        val goals = snapshot.goals.filter { it.target > 0L }.map { goal ->
            val saved = Finance.goalSaved(goal, snapshot.entries, snapshot.goals, snapshot.today)
            val remaining = (goal.target - saved).coerceAtLeast(0L)
            val dueMonth = runCatching { YearMonth.parse(goal.due.take(7)) }.getOrDefault(targetMonth)
            val monthsLeft = (ChronoUnit.MONTHS.between(targetMonth, dueMonth) + 1).coerceAtLeast(1L)
            val pace = BigDecimal.valueOf(remaining).divide(BigDecimal.valueOf(monthsLeft), 0, RoundingMode.CEILING).longValueExact()
            AdvisorGoalProgress(goal.name, goal.target, saved, remaining, goal.due, pace)
        }

        // Fixed obligations not covered by category breakdown (debt/installment/PayLater + unmapped non-debt bills)
        val mappedCategories = categoryBreakdown.mapTo(mutableSetOf()) { it.category }
        val debtObligationsSum = targetActiveBills.filter(::isDebtBill).sumOf { it.amount }
        val unmappedNonDebtSum = dueByCategory.filterKeys { it !in mappedCategories }.values.sumMoney()
        val fixedOutsideCategoryBudgets = Math.addExact(debtObligationsSum, unmappedNonDebtSum)

        val requestedSavings = BudgetPlanLanguage.advisorySavingsTarget(query)
        val qualitativeMultiMillion = BudgetPlanLanguage.isQualitativeMultiMillionSavings(query)
        val maximizeSavings = BudgetPlanLanguage.isMaximizeSavingsRequest(query)

        val scenarios = buildScenarios(
            targetMonth = targetMonth,
            currentMonth = currentMonth,
            incomeBasis = incomeBasis,
            categoryBreakdown = categoryBreakdown,
            priorCatMaps = priorCatMaps,
            fixedOutsideCategoryBudgets = fixedOutsideCategoryBudgets,
            requestedSavings = requestedSavings,
            qualitativeMultiMillion = qualitativeMultiMillion,
            maximizeSavings = maximizeSavings
        )

        val missingDisclosures = buildList {
            if (incomeBasisSource == "missing") {
                add("Pemasukan atau gaji bulanan belum tercatat di ledger dan belum disebutkan secara eksplisit.")
            }
            if (lastMonthSummary.income == 0L && lastMonthSummary.netSpending == 0L) {
                add("Data transaksi bulan lalu (${lastMonth}) masih kosong, sehingga pembandingan performa MoM belum lengkap.")
            }
            if (completedPriorSummaries.size < 3) {
                add("Riwayat penuh tersedia ${completedPriorSummaries.size} dari 3 bulan kalender sebelumnya.")
            }
            if (includedAccounts.isEmpty()) {
                add("Belum ada rekening aktif yang dicatat.")
            }
            if (obligationsCoverage == FinancialCoverage.INCOMPLETE) {
                addAll(targetObligationRes.incompleteReasons)
                addAll(overdueObligationRes.incompleteReasons)
            }
        }.distinct()

        val warnings = buildList {
            if (overdueObligationRes.unpaid > 0L) {
                add("Ada kewajiban lewat jatuh tempo sebesar ${DisplayMoney.format(overdueObligationRes.unpaid)} yang perlu diprioritaskan.")
            }
            val balanced = scenarios.firstOrNull { it.scenario == BudgetScenario.BALANCED }
            if (balanced != null && !balanced.feasible && incomeBasis > 0L) {
                add(balanced.feasibilityNoteId)
            }
            if (qualitativeMultiMillion && incomeBasis > 0L && scenarios.all { it.targetSavings < 2_000_000_00L }) {
                add("Target menabung beberapa juta (>= Rp.2.000.000) belum realistis dari penghasilan & kewajiban tetap saat ini tanpa penyesuaian lebih dalam.")
            }
        }.distinct()

        return AdvisorLedgerDossier(
            targetMonth = targetMonth,
            lastMonth = lastMonth,
            asOf = snapshot.today,
            monthlyHistory = monthlyHistory,
            targetMonthSummary = targetMonthSummary,
            lastMonthSummary = lastMonthSummary,
            incomeBasis = incomeBasis,
            incomeBasisSource = incomeBasisSource,
            detectedSalaryMonthly = detectedSalaryMonthly,
            categoryBreakdown = categoryBreakdown,
            accounts = accountList,
            totalLiquidCash = totalLiquidCash,
            totalSavings = totalSavings,
            totalCreditDebt = totalCreditDebt,
            totalPayLaterDebt = totalPayLaterDebt,
            netWorth = netWorth,
            targetMonthUnpaidObligationsTotal = targetObligationRes.unpaid,
            nextMonthUnpaidObligationsTotal = nextObligationRes.unpaid,
            overdueObligationsTotal = overdueObligationRes.unpaid,
            obligationsCoverage = obligationsCoverage,
            targetMonthObligations = targetObligationItems,
            nextMonthObligations = nextObligationItems,
            overdueObligations = overdueObligationItems,
            goals = goals,
            emergencyReserve = report.health.emergencyReserve,
            emergencyCostBasis = report.health.emergencyCostBasis,
            emergencyRunwayMonths = report.health.emergencyMonths?.toDouble(),
            requestedSavingsTarget = requestedSavings,
            qualitativeMultiMillionSavings = qualitativeMultiMillion,
            maximizeSavingsRequested = maximizeSavings,
            scenarios = scenarios,
            missingDataDisclosures = missingDisclosures,
            warnings = warnings
        )
    }

    private fun summarizeMonth(snapshot: FinancialSnapshot, month: YearMonth): AdvisorMonthSummary {
        val period = FinancePeriod.month(month, snapshot.today)
        val rows = FinancialActivity.rows(snapshot.entries, period)
        val activity = FinancialActivity.totals(rows)
        val incomeRows = rows.filter { it.type == "Income" && it.amount > 0L }
        val salarySum = incomeRows.filter {
            Taxonomy.canonical(it.category).equals("Salary", true) ||
                salaryKeywordRegex.containsMatchIn(it.merchant) ||
                salaryKeywordRegex.containsMatchIn(it.category)
        }.sumOf { it.amount }
        val topSources = incomeRows
            .groupBy { it.merchant.ifBlank { Taxonomy.canonical(it.category) } }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries
            .sortedByDescending { it.value }
            .take(3)
            .map { it.key to it.value }
        val rate = if (activity.income > 0L) roundOneDecimal((activity.difference * 100.0) / activity.income) else null
        return AdvisorMonthSummary(
            month = month,
            provisional = period.provisional,
            income = activity.income,
            detectedSalary = salarySum,
            topIncomeSources = topSources,
            netSpending = activity.spending,
            surplusOrDeficit = activity.difference,
            savingsRatePercent = rate
        )
    }

    private fun buildScenarios(
        targetMonth: YearMonth,
        currentMonth: YearMonth,
        incomeBasis: Long,
        categoryBreakdown: List<AdvisorCategoryDelta>,
        priorCatMaps: List<Map<String, Long>>,
        fixedOutsideCategoryBudgets: Long,
        requestedSavings: Long?,
        qualitativeMultiMillion: Boolean,
        maximizeSavings: Boolean
    ): List<AdvisorBudgetScenario> {
        val isCurrentMonth = targetMonth == currentMonth

        // Baseline per category: lastMonthSpend if > 0, else median prior months, else targetMonthSpend, else unpaid bills
        data class CategoryFloorInfo(
            val delta: AdvisorCategoryDelta,
            val baseline: Long,
            val minFloor: Long
        )

        val items = categoryBreakdown.map { cat ->
            val priorValues = priorCatMaps.mapNotNull { it[cat.category]?.takeIf { v -> v > 0L } }
            val baseline = when {
                cat.lastMonthSpend > 0L -> cat.lastMonthSpend
                priorValues.isNotEmpty() -> medianOrZero(priorValues)
                cat.targetMonthSpend > 0L -> cat.targetMonthSpend
                else -> cat.unpaidBillsTargetMonth
            }
            val norm = Taxonomy.normalized(cat.category)
            val isFoodDining = norm == Taxonomy.normalized("Food & Dining")
            val softFloor = when {
                cat.essential -> maxOf(cat.unpaidBillsTargetMonth, percentOf(baseline, 85))
                isFoodDining -> maxOf(cat.unpaidBillsTargetMonth, percentOf(baseline, 45))
                else -> maxOf(cat.unpaidBillsTargetMonth, percentOf(baseline, 20))
            }
            CategoryFloorInfo(cat, baseline, minOf(baseline, maxOf(cat.unpaidBillsTargetMonth, softFloor)))
        }

        val totalBaselineCategories = items.sumOf { it.baseline }
        val totalMinCategoryFloor = items.sumOf { it.minFloor }
        val maxDisposableForSavings = (incomeBasis - fixedOutsideCategoryBudgets - totalMinCategoryFloor).coerceAtLeast(0L)

        fun cleanRupiahTier(raw: Long, stepRupiah: Long = 100_000L): Long {
            if (raw <= 0L) return 0L
            val rupiah = raw / 100L
            val rounded = ((rupiah + stepRupiah / 2L) / stepRupiah) * stepRupiah
            return (rounded.coerceAtLeast(stepRupiah) * 100L).coerceAtMost(maxDisposableForSavings)
        }

        val tierTargets: Triple<Long, Long, Long> = when {
            incomeBasis <= 0L -> Triple(0L, 0L, 0L)
            requestedSavings != null -> {
                val bal = requestedSavings
                val con = cleanRupiahTier((requestedSavings * 80L) / 100L, 100_000L)
                    .takeIf { it in 100_000_00L until bal } ?: ((bal * 80L) / 100L)
                val foc = maxOf(bal, cleanRupiahTier((requestedSavings * 120L) / 100L, 100_000L))
                Triple(con, bal, foc)
            }
            qualitativeMultiMillion -> {
                if (maxDisposableForSavings >= 4_000_000_00L) {
                    val con = maxOf(2_000_000_00L, cleanRupiahTier(percentOf(incomeBasis, 20), 500_000L))
                    val bal = maxOf(con + 500_000_00L, cleanRupiahTier(percentOf(incomeBasis, 28), 500_000L))
                        .coerceAtMost(maxDisposableForSavings)
                    val foc = maxOf(bal + 500_000_00L, cleanRupiahTier(percentOf(incomeBasis, 35), 500_000L))
                        .coerceAtMost(maxDisposableForSavings)
                    Triple(con.coerceAtMost(maxDisposableForSavings), bal, foc)
                } else if (maxDisposableForSavings >= 2_000_000_00L) {
                    val con = 1_500_000_00L.coerceAtMost(maxDisposableForSavings)
                    val bal = 2_000_000_00L.coerceAtMost(maxDisposableForSavings)
                    val foc = maxDisposableForSavings
                    Triple(con, bal, foc)
                } else {
                    Triple(
                        cleanRupiahTier(percentOf(incomeBasis, 10), 100_000L),
                        cleanRupiahTier(percentOf(incomeBasis, 15), 100_000L),
                        maxDisposableForSavings
                    )
                }
            }
            maximizeSavings -> {
                Triple(
                    cleanRupiahTier(percentOf(incomeBasis, 20), 100_000L),
                    cleanRupiahTier(percentOf(incomeBasis, 30), 100_000L),
                    maxDisposableForSavings
                )
            }
            else -> {
                Triple(
                    cleanRupiahTier(percentOf(incomeBasis, 15), 100_000L),
                    cleanRupiahTier(percentOf(incomeBasis, 25), 100_000L),
                    cleanRupiahTier(percentOf(incomeBasis, 35), 100_000L)
                )
            }
        }

        val specs = listOf(
            Triple(BudgetScenario.CONSERVATIVE, "Konservatif" to "Conservative", tierTargets.first),
            Triple(BudgetScenario.BALANCED, "Seimbang" to "Balanced", tierTargets.second),
            Triple(BudgetScenario.SAVINGS_FOCUSED, "Fokus Tabungan" to "Savings-Focused", tierTargets.third)
        )

        return specs.map { (scenario, labels, targetSavings) ->
            if (incomeBasis <= 0L) {
                val allocations = items.map { info ->
                    AdvisorCategoryAllocation(
                        category = info.delta.category,
                        essential = info.delta.essential,
                        baselineSpend = info.baseline,
                        currentSpentInTargetMonth = info.delta.targetMonthSpend,
                        billFloor = info.delta.unpaidBillsTargetMonth,
                        recommendedCap = info.baseline,
                        reductionFromBaseline = 0L,
                        note = if (isCurrentMonth && info.delta.targetMonthSpend > info.baseline && info.baseline > 0L) {
                            "Pengeluaran bulan ini sudah melampaui baseline bulan lalu"
                        } else ""
                    )
                }
                val totalCats = allocations.sumOf { it.recommendedCap }
                return@map AdvisorBudgetScenario(
                    scenario = scenario,
                    labelId = labels.first,
                    labelEn = labels.second,
                    targetSavings = 0L,
                    savingsPercentOfIncome = null,
                    fixedObligations = fixedOutsideCategoryBudgets,
                    totalCategoryBudget = totalCats,
                    totalPlannedOutflow = Math.addExact(totalCats, fixedOutsideCategoryBudgets),
                    remainingBuffer = 0L,
                    feasible = false,
                    shortfall = Math.addExact(totalCats, fixedOutsideCategoryBudgets),
                    allocations = allocations,
                    topCuts = emptyList(),
                    feasibilityNoteId = "Pemasukan belum tercatat sehingga target tabungan pasti belum bisa dihitung.",
                    feasibilityNoteEn = "Monthly income is unrecorded so a verified savings target cannot be calculated yet."
                )
            }

            val allowableCategorySpend = (incomeBasis - fixedOutsideCategoryBudgets - targetSavings).coerceAtLeast(0L)
            val neededCut = (totalBaselineCategories - allowableCategorySpend).coerceAtLeast(0L)

            val caps = items.associate { it.delta.category to it.baseline }.toMutableMap()
            var remainingCut = neededCut

            if (remainingCut > 0L) {
                // Pass 1: Trim discretionary categories proportionally to available slack above floor
                val discretionarySlack = items.filter { !it.delta.essential }.associate { info ->
                    info.delta.category to (info.baseline - info.minFloor).coerceAtLeast(0L)
                }
                val totalDiscSlack = discretionarySlack.values.sumMoney()
                if (totalDiscSlack > 0L) {
                    val takeFromDisc = minOf(remainingCut, totalDiscSlack)
                    for (info in items.filter { !it.delta.essential }) {
                        val slack = discretionarySlack[info.delta.category] ?: 0L
                        if (slack <= 0L) continue
                        val proportional = BigDecimal.valueOf(takeFromDisc)
                            .multiply(BigDecimal.valueOf(slack))
                            .divide(BigDecimal.valueOf(totalDiscSlack), 0, RoundingMode.HALF_UP)
                            .longValueExact()
                            .coerceAtMost(slack)
                        val roundedCut = roundToCleanCut(proportional, slack)
                        val currentCap = caps.getValue(info.delta.category)
                        val actualCut = minOf(roundedCut, currentCap - info.minFloor, remainingCut)
                        if (actualCut > 0L) {
                            caps[info.delta.category] = currentCap - actualCut
                            remainingCut -= actualCut
                        }
                    }
                    // Clean up tiny rounding remainder across discretionary categories
                    if (remainingCut > 0L) {
                        for (info in items.filter { !it.delta.essential }.sortedByDescending { caps.getValue(it.delta.category) - it.minFloor }) {
                            val room = (caps.getValue(info.delta.category) - info.minFloor).coerceAtLeast(0L)
                            val extra = minOf(remainingCut, room)
                            if (extra > 0L) {
                                caps[info.delta.category] = caps.getValue(info.delta.category) - extra
                                remainingCut -= extra
                            }
                            if (remainingCut <= 0L) break
                        }
                    }
                }
            }

            if (remainingCut > 0L) {
                // Pass 2: Trim essential categories only up to their protected floor (never below unpaid bills!)
                val essentialSlack = items.filter { it.delta.essential }.associate { info ->
                    info.delta.category to (caps.getValue(info.delta.category) - info.minFloor).coerceAtLeast(0L)
                }
                val totalEssSlack = essentialSlack.values.sumMoney()
                if (totalEssSlack > 0L) {
                    val takeFromEss = minOf(remainingCut, totalEssSlack)
                    for (info in items.filter { it.delta.essential }.sortedByDescending { essentialSlack[it.delta.category] ?: 0L }) {
                        val room = (caps.getValue(info.delta.category) - info.minFloor).coerceAtLeast(0L)
                        val share = BigDecimal.valueOf(takeFromEss)
                            .multiply(BigDecimal.valueOf(room))
                            .divide(BigDecimal.valueOf(totalEssSlack), 0, RoundingMode.HALF_UP)
                            .longValueExact()
                            .coerceAtMost(room)
                        val actualCut = minOf(share.coerceAtLeast(minOf(remainingCut, room)), room, remainingCut)
                        if (actualCut > 0L) {
                            caps[info.delta.category] = caps.getValue(info.delta.category) - actualCut
                            remainingCut -= actualCut
                        }
                        if (remainingCut <= 0L) break
                    }
                }
            }

            val allocations = items.map { info ->
                val cap = roundWholeRupiah(caps.getValue(info.delta.category))
                val reduction = (info.baseline - cap).coerceAtLeast(0L)
                val note = when {
                    isCurrentMonth && info.delta.targetMonthSpend > cap && cap > 0L ->
                        "Terpakai ${DisplayMoney.format(info.delta.targetMonthSpend)} (melebihi batas ${DisplayMoney.format(cap)})"
                    info.delta.unpaidBillsTargetMonth > 0L ->
                        "Termasuk tagihan wajib ${DisplayMoney.format(info.delta.unpaidBillsTargetMonth)}"
                    else -> ""
                }
                AdvisorCategoryAllocation(
                    category = info.delta.category,
                    essential = info.delta.essential,
                    baselineSpend = info.baseline,
                    currentSpentInTargetMonth = info.delta.targetMonthSpend,
                    billFloor = info.delta.unpaidBillsTargetMonth,
                    recommendedCap = cap,
                    reductionFromBaseline = reduction,
                    note = note
                )
            }

            val totalCatBudget = allocations.sumOf { it.recommendedCap }
            val plannedOutflow = listOf(totalCatBudget, fixedOutsideCategoryBudgets, targetSavings).sumMoney()
            val shortfall = (plannedOutflow - incomeBasis).coerceAtLeast(0L)
            val remainingBuffer = (incomeBasis - plannedOutflow).coerceAtLeast(0L)
            val feasible = shortfall == 0L && (!qualitativeMultiMillion || targetSavings >= 2_000_000_00L || requestedSavings != null)
            val pct = roundOneDecimal((targetSavings * 100.0) / incomeBasis)
            val topCuts = allocations.filter { it.reductionFromBaseline > 0L }.sortedByDescending { it.reductionFromBaseline }

            val noteId = when {
                shortfall > 0L -> "Anggaran + kewajiban + target tabungan melebihi dasar pemasukan sebesar ${DisplayMoney.format(shortfall)}; perlu pangkas lebih dalam atau turunkan target."
                qualitativeMultiMillion && targetSavings < 2_000_000_00L -> "Dengan pemasukan & kewajiban saat ini, kapasitas tabungan realistis maksimal sekitar ${DisplayMoney.format(targetSavings)} (di bawah Rp.2.000.000)."
                topCuts.isEmpty() -> "Target tabungan tercapai tanpa pemotongan besar dari pola bulan lalu."
                else -> "Layak dijalankan dengan penghematan utama di ${topCuts.take(2).joinToString(" & ") { it.category }}."
            }
            val noteEn = when {
                shortfall > 0L -> "Planned spending, fixed obligations, and savings target exceed income basis by ${DisplayMoney.format(shortfall)}."
                qualitativeMultiMillion && targetSavings < 2_000_000_00L -> "Given current income and obligations, realistic max savings capacity is around ${DisplayMoney.format(targetSavings)}."
                topCuts.isEmpty() -> "Savings target fits comfortably within last month's spending baseline."
                else -> "Feasible by trimming ${topCuts.take(2).joinToString(" & ") { it.category }}."
            }

            AdvisorBudgetScenario(
                scenario = scenario,
                labelId = labels.first,
                labelEn = labels.second,
                targetSavings = targetSavings,
                savingsPercentOfIncome = pct,
                fixedObligations = fixedOutsideCategoryBudgets,
                totalCategoryBudget = totalCatBudget,
                totalPlannedOutflow = plannedOutflow,
                remainingBuffer = remainingBuffer,
                feasible = feasible,
                shortfall = shortfall,
                allocations = allocations,
                topCuts = topCuts,
                feasibilityNoteId = noteId,
                feasibilityNoteEn = noteEn
            )
        }
    }

    /**
     * Compact, token-efficient verified facts payload for Gemma 4 narration.
     * Uses whole-Rupiah formatting (`DisplayMoney.format`) so Gemma never hallucinates decimals or numbers.
     */
    fun toStructuredFactsMap(dossier: AdvisorLedgerDossier): Map<String, Any?> = linkedMapOf(
        "target_month" to dossier.targetMonth.toString(),
        "last_month" to dossier.lastMonth.toString(),
        "as_of" to dossier.asOf.toString(),
        "currency" to "IDR",
        "income_basis" to moneyStr(dossier.incomeBasis),
        "income_basis_source" to dossier.incomeBasisSource,
        "detected_salary_monthly" to moneyStr(dossier.detectedSalaryMonthly),
        "monthly_history" to dossier.monthlyHistory.map { m ->
            linkedMapOf(
                "month" to m.month.toString(),
                "provisional" to m.provisional,
                "income" to moneyStr(m.income),
                "detected_salary" to moneyStr(m.detectedSalary),
                "net_spending" to moneyStr(m.netSpending),
                "cashflow_surplus_or_deficit" to moneyStr(m.surplusOrDeficit),
                "savings_rate_pct" to (m.savingsRatePercent?.let { "${formatPct(it)}%" } ?: "N/A")
            )
        },
        "accounts_summary" to linkedMapOf(
            "liquid_cash" to moneyStr(dossier.totalLiquidCash),
            "total_savings" to moneyStr(dossier.totalSavings),
            "total_credit_debt" to moneyStr(dossier.totalCreditDebt),
            "total_paylater_debt" to moneyStr(dossier.totalPayLaterDebt),
            "net_worth" to moneyStr(dossier.netWorth),
            "accounts" to dossier.accounts.take(8).map { acc ->
                linkedMapOf(
                    "name" to acc.name,
                    "type" to acc.type,
                    "balance" to moneyStr(acc.balance),
                    "reserve" to acc.isReserve
                )
            }
        ),
        "obligations" to linkedMapOf(
            "coverage" to dossier.obligationsCoverage.name,
            "target_month_unpaid" to moneyStr(dossier.targetMonthUnpaidObligationsTotal),
            "next_month_unpaid" to moneyStr(dossier.nextMonthUnpaidObligationsTotal),
            "overdue_unpaid" to moneyStr(dossier.overdueObligationsTotal),
            "items" to (dossier.overdueObligations + dossier.targetMonthObligations + dossier.nextMonthObligations).take(8).map { item ->
                linkedMapOf(
                    "name" to item.name,
                    "amount" to moneyStr(item.amount),
                    "due" to item.due,
                    "category" to item.category,
                    "overdue" to item.overdue
                )
            }
        ),
        "goals_and_runway" to linkedMapOf(
            "emergency_reserve" to dossier.emergencyReserve?.let(::moneyStr),
            "emergency_runway_months" to dossier.emergencyRunwayMonths,
            "goals" to dossier.goals.take(5).map { g ->
                linkedMapOf(
                    "name" to g.name,
                    "saved" to moneyStr(g.saved),
                    "target" to moneyStr(g.target),
                    "remaining" to moneyStr(g.remaining),
                    "due" to g.due,
                    "monthly_pace" to moneyStr(g.requiredMonthlyPace)
                )
            }
        ),
        "category_performance" to dossier.categoryBreakdown.take(10).map { cat ->
            linkedMapOf(
                "category" to cat.category,
                "essential" to cat.essential,
                "last_month" to moneyStr(cat.lastMonthSpend),
                "target_month_so_far" to moneyStr(cat.targetMonthSpend),
                "mom_delta" to moneyStr(cat.deltaAmount),
                "mom_delta_pct" to (cat.deltaPercent?.let { "${formatPct(it)}%" } ?: "N/A"),
                "top_merchants_last_month" to cat.topMerchantsLastMonth.take(2).map { (name, amt) -> "$name (${moneyStr(amt)})" }
            )
        },
        "budget_scenarios" to dossier.scenarios.map { sc ->
            linkedMapOf(
                "scenario" to sc.scenario.name,
                "label" to sc.labelId,
                "target_savings" to moneyStr(sc.targetSavings),
                "savings_pct_of_income" to (sc.savingsPercentOfIncome?.let { "${formatPct(it)}%" } ?: "N/A"),
                "fixed_obligations" to moneyStr(sc.fixedObligations),
                "category_budget_total" to moneyStr(sc.totalCategoryBudget),
                "remaining_buffer" to moneyStr(sc.remainingBuffer),
                "feasible" to sc.feasible,
                "shortfall" to moneyStr(sc.shortfall),
                "top_cuts" to sc.topCuts.take(5).map { cut ->
                    linkedMapOf(
                        "category" to cut.category,
                        "from_last_month" to moneyStr(cut.baselineSpend),
                        "recommended_cap" to moneyStr(cut.recommendedCap),
                        "cut_amount" to moneyStr(cut.reductionFromBaseline)
                    )
                },
                "note" to sc.feasibilityNoteId
            )
        },
        "missing_data" to dossier.missingDataDisclosures,
        "warnings" to dossier.warnings
    )

    /**
     * Registers all grounded money amounts, percentages, and dates from the dossier into [AgentTools]
     * so `tools.render(reply)` never falsely rejects verified advisor figures.
     */
    internal fun registerEvidence(dossier: AdvisorLedgerDossier, tools: AgentTools) {
        val amounts = mutableSetOf<Long>()
        val pcts = mutableSetOf<String>()
        val dates = mutableSetOf<String>()

        fun addMoney(v: Long?) {
            if (v == null) return
            amounts += v
            amounts += roundWholeRupiah(v)
        }

        fun addPct(v: Double?) {
            if (v == null) return
            val absPct = abs(v)
            pcts += formatPct(absPct) + "%"
            pcts += BigDecimal.valueOf(absPct).setScale(0, RoundingMode.HALF_UP).toPlainString() + "%"
        }

        dates += dossier.asOf.toString()
        dates += dossier.targetMonth.atDay(1).toString()
        dates += dossier.lastMonth.atDay(1).toString()

        addMoney(dossier.incomeBasis)
        addMoney(dossier.detectedSalaryMonthly)
        addMoney(dossier.totalLiquidCash)
        addMoney(dossier.totalSavings)
        addMoney(dossier.totalCreditDebt)
        addMoney(dossier.totalPayLaterDebt)
        addMoney(dossier.netWorth)
        addMoney(dossier.targetMonthUnpaidObligationsTotal)
        addMoney(dossier.nextMonthUnpaidObligationsTotal)
        addMoney(dossier.overdueObligationsTotal)
        addMoney(dossier.emergencyReserve)
        addMoney(dossier.emergencyCostBasis)
        addMoney(dossier.requestedSavingsTarget)

        dossier.monthlyHistory.forEach { m ->
            dates += m.month.atDay(1).toString()
            addMoney(m.income)
            addMoney(m.detectedSalary)
            addMoney(m.netSpending)
            addMoney(m.surplusOrDeficit)
            addPct(m.savingsRatePercent)
            m.topIncomeSources.forEach { addMoney(it.second) }
        }
        dossier.accounts.forEach { addMoney(it.balance) }
        (dossier.targetMonthObligations + dossier.nextMonthObligations + dossier.overdueObligations).forEach {
            addMoney(it.amount)
            dates += it.due
        }
        dossier.goals.forEach { g ->
            addMoney(g.target)
            addMoney(g.saved)
            addMoney(g.remaining)
            addMoney(g.requiredMonthlyPace)
            dates += g.due
        }
        dossier.categoryBreakdown.forEach { c ->
            addMoney(c.lastMonthSpend)
            addMoney(c.targetMonthSpend)
            addMoney(c.deltaAmount)
            addMoney(c.unpaidBillsTargetMonth)
            addPct(c.deltaPercent)
            addPct(c.lastMonthSharePercent)
            addPct(c.targetMonthSharePercent)
            c.topMerchantsLastMonth.forEach { addMoney(it.second) }
            c.topMerchantsTargetMonth.forEach { addMoney(it.second) }
        }
        dossier.scenarios.forEach { s ->
            addMoney(s.targetSavings)
            addMoney(s.fixedObligations)
            addMoney(s.totalCategoryBudget)
            addMoney(s.totalPlannedOutflow)
            addMoney(s.remainingBuffer)
            addMoney(s.shortfall)
            addPct(s.savingsPercentOfIncome)
            s.allocations.forEach { a ->
                addMoney(a.baselineSpend)
                addMoney(a.currentSpentInTargetMonth)
                addMoney(a.billFloor)
                addMoney(a.recommendedCap)
                addMoney(a.reductionFromBaseline)
            }
        }

        tools.allowNativeMoney(amounts)
        tools.allowNativeDates(dates.toList())
        pcts.forEach { pct ->
            tools.evidence["p_adv_${tools.evidence.size}"] = pct
        }
    }

    @Suppress("UNUSED_PARAMETER")
    fun renderOfflineAdvisory(dossier: AdvisorLedgerDossier, query: String, english: Boolean): String {
        fun say(id: String, en: String) = if (english) en else id
        val sb = StringBuilder()

        // 1. Ringkasan Kondisi
        sb.appendLine(say("### Ringkasan Kondisi Keuangan (${dossier.targetMonth})", "### Financial Condition Snapshot (${dossier.targetMonth})"))
        sb.appendLine(
            say(
                "- **Kas likuid**: ${moneyStr(dossier.totalLiquidCash)} | **Tabungan**: ${moneyStr(dossier.totalSavings)} | **Utang Kredit/PayLater**: ${moneyStr(dossier.totalCreditDebt)} | **Kekayaan bersih**: ${moneyStr(dossier.netWorth)}",
                "- **Liquid cash**: ${moneyStr(dossier.totalLiquidCash)} | **Savings**: ${moneyStr(dossier.totalSavings)} | **Credit/PayLater debt**: ${moneyStr(dossier.totalCreditDebt)} | **Net worth**: ${moneyStr(dossier.netWorth)}"
            )
        )
        if (dossier.incomeBasis > 0L) {
            val sourceLabel = when (dossier.incomeBasisSource) {
                "user_stated" -> say("disebutkan langsung", "user-stated")
                "recorded_target_month" -> say("tercatat di ${dossier.targetMonth}", "recorded in ${dossier.targetMonth}")
                "recorded_last_month" -> say("gaji/pemasukan ${dossier.lastMonth}", "from ${dossier.lastMonth}")
                else -> say("median 3 bulan terakhir", "3-month median")
            }
            sb.appendLine(
                say(
                    "- **Dasar gaji/pemasukan bulanan**: ${moneyStr(dossier.incomeBasis)} ($sourceLabel)",
                    "- **Monthly income basis**: ${moneyStr(dossier.incomeBasis)} ($sourceLabel)"
                )
            )
        } else {
            sb.appendLine(
                say(
                    "- **Dasar gaji/pemasukan**: Belum tercatat di ledger untuk periode ini.",
                    "- **Monthly income basis**: Not yet recorded in the ledger for this period."
                )
            )
        }
        sb.appendLine(
            say(
                "- **Kewajiban belum dibayar (${dossier.targetMonth})**: ${moneyStr(dossier.targetMonthUnpaidObligationsTotal)} (bulan depan ${moneyStr(dossier.nextMonthUnpaidObligationsTotal)}, lewat jatuh tempo ${moneyStr(dossier.overdueObligationsTotal)})",
                "- **Unpaid obligations (${dossier.targetMonth})**: ${moneyStr(dossier.targetMonthUnpaidObligationsTotal)} (next month ${moneyStr(dossier.nextMonthUnpaidObligationsTotal)}, overdue ${moneyStr(dossier.overdueObligationsTotal)})"
            )
        )
        if (dossier.emergencyRunwayMonths != null && dossier.emergencyReserve != null) {
            sb.appendLine(
                say(
                    "- **Dana darurat**: ${moneyStr(dossier.emergencyReserve)} (runway sekitar ${formatPct(dossier.emergencyRunwayMonths)} bulan)",
                    "- **Emergency reserve**: ${moneyStr(dossier.emergencyReserve)} (~${formatPct(dossier.emergencyRunwayMonths)} months runway)"
                )
            )
        }

        // 2. Performa Bulan Lalu vs Bulan Ini
        sb.appendLine()
        sb.appendLine(say("### Performa ${dossier.lastMonth} vs ${dossier.targetMonth}", "### Performance: ${dossier.lastMonth} vs ${dossier.targetMonth}"))
        val lm = dossier.lastMonthSummary
        val tm = dossier.targetMonthSummary
        sb.appendLine(
            say(
                "- **${lm.month}**: Pemasukan ${moneyStr(lm.income)}, pengeluaran bersih ${moneyStr(lm.netSpending)}, selisih arus kas ${moneyStr(lm.surplusOrDeficit)}" +
                    (lm.savingsRatePercent?.let { " (rasio tabungan ${formatPct(it)}%)" } ?: ""),
                "- **${lm.month}**: Income ${moneyStr(lm.income)}, net spending ${moneyStr(lm.netSpending)}, cash-flow net ${moneyStr(lm.surplusOrDeficit)}" +
                    (lm.savingsRatePercent?.let { " (savings rate ${formatPct(it)}%)" } ?: "")
            )
        )
        sb.appendLine(
            say(
                "- **${tm.month} (berjalan s.d. ${dossier.asOf})**: Pemasukan ${moneyStr(tm.income)}, pengeluaran bersih ${moneyStr(tm.netSpending)}, selisih ${moneyStr(tm.surplusOrDeficit)}",
                "- **${tm.month} (through ${dossier.asOf})**: Income ${moneyStr(tm.income)}, net spending ${moneyStr(tm.netSpending)}, net ${moneyStr(tm.surplusOrDeficit)}"
            )
        )
        val topCats = dossier.categoryBreakdown.take(5)
        if (topCats.isNotEmpty()) {
            sb.appendLine(say("- **Pos pengeluaran utama**:", "- **Top spending categories**:"))
            topCats.forEach { cat ->
                val merchantHint = cat.topMerchantsLastMonth.firstOrNull()?.let { " — ${it.first} ${moneyStr(it.second)}" }.orEmpty()
                val deltaStr = if (cat.lastMonthSpend > 0L && cat.targetMonthSpend > 0L) {
                    " (MoM ${if (cat.deltaAmount >= 0L) "+" else ""}${moneyStr(cat.deltaAmount)})"
                } else ""
                sb.appendLine("  - **${cat.category}**: ${lm.month} ${moneyStr(cat.lastMonthSpend)} vs ${tm.month} ${moneyStr(cat.targetMonthSpend)}$deltaStr$merchantHint")
            }
        }

        // 3. 3 Opsi Skenario Budgeting & Target Tabungan
        sb.appendLine()
        sb.appendLine(say("### 3 Opsi Skenario Budgeting & Target Tabungan", "### 3 Savings-First Budget Scenarios"))
        if (dossier.incomeBasis <= 0L) {
            sb.appendLine(
                say(
                    "Karena pemasukan/gaji belum tercatat di ledger dan belum disebutkan nominalnya, target tabungan dan batas anggaran penuh belum bisa dipastikan. Catat atau sebutkan nominal gaji bulananmu (misalnya: \"gaji gw 12 juta\") agar skenario angka pastinya bisa dihitung.",
                    "Because monthly income is not yet recorded or stated, exact savings targets and full budget caps cannot be verified yet. Record or state your monthly income to compute exact scenario numbers."
                )
            )
        } else {
            dossier.scenarios.forEach { sc ->
                val label = if (english) sc.labelEn else sc.labelId
                val pctStr = sc.savingsPercentOfIncome?.let { " (${formatPct(it)}%)" }.orEmpty()
                val cutsSummary = if (sc.topCuts.isEmpty()) {
                    say("Tanpa pemotongan besar dari baseline bulan lalu.", "No major cuts needed vs last month's baseline.")
                } else {
                    sc.topCuts.take(4).joinToString("; ") { c ->
                        say(
                            "${c.category}: ${moneyStr(c.baselineSpend)} -> ${moneyStr(c.recommendedCap)} (hemat ${moneyStr(c.reductionFromBaseline)})",
                            "${c.category}: ${moneyStr(c.baselineSpend)} -> ${moneyStr(c.recommendedCap)} (save ${moneyStr(c.reductionFromBaseline)})"
                        )
                    }
                }
                val note = if (english) sc.feasibilityNoteEn else sc.feasibilityNoteId
                sb.appendLine(
                    say(
                        "- **$label** — Target nabung **${moneyStr(sc.targetSavings)}**$pctStr | Total batas kategori **${moneyStr(sc.totalCategoryBudget)}** | Kewajiban tetap ${moneyStr(sc.fixedObligations)}",
                        "- **$label** — Savings target **${moneyStr(sc.targetSavings)}**$pctStr | Category caps **${moneyStr(sc.totalCategoryBudget)}** | Fixed obligations ${moneyStr(sc.fixedObligations)}"
                    )
                )
                sb.appendLine(say("  - Penyesuaian kategori: $cutsSummary", "  - Category adjustments: $cutsSummary"))
                sb.appendLine("  - $note")
            }
        }

        // 4. Langkah Konkret & Keterbatasan Data
        sb.appendLine()
        sb.appendLine(say("### Langkah Konkret", "### Actionable Next Steps"))
        if (dossier.overdueObligationsTotal > 0L) {
            sb.appendLine(
                say(
                    "- Bereskan kewajiban lewat jatuh tempo (${moneyStr(dossier.overdueObligationsTotal)}) lebih dulu sebelum mengalokasikan dana ke pos non-esensial.",
                    "- Clear overdue obligations (${moneyStr(dossier.overdueObligationsTotal)}) first before allocating funds to discretionary categories."
                )
            )
        }
        val balanced = dossier.scenarios.firstOrNull { it.scenario == BudgetScenario.BALANCED }
        if (balanced != null && dossier.incomeBasis > 0L) {
            sb.appendLine(
                say(
                    "- Sisihkan **${moneyStr(balanced.targetSavings)}** di awal gajian ke rekening tabungan/cadangan agar target tabungan tidak tergerus belanja harian.",
                    "- Transfer **${moneyStr(balanced.targetSavings)}** to savings right after payday so daily spending does not erode your target."
                )
            )
            val biggestCut = balanced.topCuts.firstOrNull()
            if (biggestCut != null) {
                sb.appendLine(
                    say(
                        "- Fokus mengerem **${biggestCut.category}** dari ${moneyStr(biggestCut.baselineSpend)} menjadi maksimal **${moneyStr(biggestCut.recommendedCap)}** (hemat ${moneyStr(biggestCut.reductionFromBaseline)}).",
                        "- Focus on capping **${biggestCut.category}** from ${moneyStr(biggestCut.baselineSpend)} down to **${moneyStr(biggestCut.recommendedCap)}** (saving ${moneyStr(biggestCut.reductionFromBaseline)})."
                    )
                )
            }
        }
        if (dossier.missingDataDisclosures.isNotEmpty()) {
            sb.appendLine(
                say(
                    "- Catatan kelengkapan data: ${dossier.missingDataDisclosures.joinToString(" ")}",
                    "- Data completeness note: ${dossier.missingDataDisclosures.joinToString(" ")}"
                )
            )
        }
        return sb.toString().trim()
    }

    private fun roundWholeRupiah(hundredths: Long): Long =
        BigDecimal.valueOf(hundredths, 2)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact() * 100L

    private fun moneyStr(hundredths: Long): String = DisplayMoney.format(roundWholeRupiah(hundredths))

    private fun percentOf(amount: Long, percent: Int): Long =
        BigDecimal.valueOf(amount)
            .multiply(BigDecimal.valueOf(percent.toLong()))
            .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
            .longValueExact()

    private fun roundToCleanCut(rawCut: Long, maxSlack: Long): Long {
        if (rawCut <= 0L) return 0L
        val step = 10_000_00L // Rp 10.000
        val rounded = ((rawCut + step / 2L) / step) * step
        return rounded.coerceIn(0L, maxSlack)
    }

    private fun roundOneDecimal(value: Double): Double =
        BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP).toDouble()

    private fun formatPct(value: Double): String =
        BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

    private fun medianOrZero(values: List<Long>): Long {
        if (values.isEmpty()) return 0L
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 != 0) sorted[mid]
        else BigDecimal.valueOf(sorted[mid - 1]).add(BigDecimal.valueOf(sorted[mid]))
            .divide(BigDecimal.valueOf(2), 0, RoundingMode.HALF_UP).longValueExact()
    }
}
