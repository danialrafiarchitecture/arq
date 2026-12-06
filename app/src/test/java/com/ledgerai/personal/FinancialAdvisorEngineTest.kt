package com.ledgerai.personal

import com.google.ai.edge.litertlm.ToolCall
import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class FinancialAdvisorEngineTest {
    private val today = LocalDate.of(2026, 11, 21)
    private val targetMonth = YearMonth.of(2026, 11)
    private val lastMonth = YearMonth.of(2026, 10)

    private val food = Category(name = "Food & Dining", key = "food")
    private val health = Category(name = "Health", key = "health")
    private val entertainment = Category(name = "Entertainment", key = "entertainment")
    private val shopping = Category(name = "Shopping", key = "shopping")
    private val housing = Category(name = "Home & Utilities", key = "housing")
    private val transport = Category(name = "Transport", key = "transport")
    private val categories = listOf(food, health, entertainment, shopping, housing, transport)

    private val bca = Account(id = "bca", name = "BCA", type = "Bank", opening = 8_000_000_00L)
    private val gopay = Account(id = "gopay", name = "GoPay", type = "E-wallet", opening = 1_500_000_00L)
    private val saver = Account(id = "saver", name = "Dana Darurat", type = "Savings", opening = 18_000_000_00L)
    private val spay = Account(id = "spay", name = "SPayLater", type = "Credit", provider = "Shopee", opening = -600_000_00L, loanKind = "PayLater")

    private val prefs = ReportPreferences(
        essential = setOf(housing.name, health.name, transport.name),
        discretionary = setOf(entertainment.name, shopping.name, food.name),
        reserves = setOf(saver.id)
    )

    private fun richSnapshot(
        includeIncome: Boolean = true,
        includeLastMonth: Boolean = true,
        extraBills: List<Bill> = emptyList(),
        extraPlans: List<InstallmentPlan> = emptyList(),
        creditAccounts: List<Account> = listOf(spay),
        currentMonthExpenses: List<Entry> = listOf(
            Entry(id = "nov-food", account = gopay.id, type = "Expense", amount = 900_000_00L, date = "2026-11-10", merchant = "Kopi Kenangan", category = food.name),
            Entry(id = "nov-ent", account = bca.id, type = "Expense", amount = 1_400_000_00L, date = "2026-11-12", merchant = "Konser & Bioskop", category = entertainment.name),
            Entry(id = "nov-groc", account = bca.id, type = "Expense", amount = 700_000_00L, date = "2026-11-15", merchant = "Apotek Kimia", category = health.name)
        )
    ): FinancialSnapshot {
        val entries = mutableListOf<Entry>()
        if (includeIncome) {
            entries += Entry(id = "aug-inc", account = bca.id, type = "Income", amount = 12_000_000_00L, date = "2026-08-01", merchant = "PT Maju Gaji", category = "Salary")
            entries += Entry(id = "sep-inc", account = bca.id, type = "Income", amount = 12_000_000_00L, date = "2026-09-01", merchant = "PT Maju Gaji", category = "Salary")
            if (includeLastMonth) {
                entries += Entry(id = "oct-inc", account = bca.id, type = "Income", amount = 12_000_000_00L, date = "2026-10-01", merchant = "PT Maju Gaji", category = "Salary")
            }
            entries += Entry(id = "nov-inc", account = bca.id, type = "Income", amount = 12_000_000_00L, date = "2026-11-01", merchant = "PT Maju Gaji", category = "Salary")
        }
        if (includeLastMonth) {
            entries += listOf(
                Entry(id = "aug-house", account = bca.id, type = "Expense", amount = 3_000_000_00L, date = "2026-08-05", merchant = "Kos & Listrik", category = housing.name),
                Entry(id = "aug-food", account = gopay.id, type = "Expense", amount = 2_200_000_00L, date = "2026-08-14", merchant = "GrabFood", category = food.name),
                Entry(id = "sep-house", account = bca.id, type = "Expense", amount = 3_000_000_00L, date = "2026-09-05", merchant = "Kos & Listrik", category = housing.name),
                Entry(id = "sep-groc", account = bca.id, type = "Expense", amount = 1_400_000_00L, date = "2026-09-11", merchant = "Klinik Sehat", category = health.name),
                Entry(id = "oct-house", account = bca.id, type = "Expense", amount = 3_000_000_00L, date = "2026-10-05", merchant = "Kos & Listrik", category = housing.name),
                Entry(id = "oct-groc", account = bca.id, type = "Expense", amount = 1_500_000_00L, date = "2026-10-09", merchant = "RS Medika", category = health.name),
                Entry(id = "oct-trans", account = gopay.id, type = "Expense", amount = 600_000_00L, date = "2026-10-12", merchant = "GoRide", category = transport.name),
                Entry(id = "oct-food", account = gopay.id, type = "Expense", amount = 2_400_000_00L, date = "2026-10-15", merchant = "Fore & GoFood", category = food.name),
                Entry(id = "oct-ent", account = bca.id, type = "Expense", amount = 1_800_000_00L, date = "2026-10-18", merchant = "Bioskop XXI", category = entertainment.name),
                Entry(id = "oct-shop", account = bca.id, type = "Expense", amount = 1_500_000_00L, date = "2026-10-22", merchant = "Tokopedia", category = shopping.name)
            )
        }
        entries += currentMonthExpenses

        val defaultBill = Bill(
            id = "bill-util-nov",
            name = "Listrik & Internet",
            amount = 800_000_00L,
            account = bca.id,
            category = housing.name,
            due = "2026-11-26",
            recurrence = "Monthly",
            status = "Active"
        )
        val nextMonthBill = Bill(
            id = "bill-util-dec",
            name = "Listrik & Internet",
            amount = 800_000_00L,
            account = bca.id,
            category = housing.name,
            due = "2026-12-26",
            recurrence = "Monthly",
            status = "Active"
        )
        val goal = Goal(
            id = "g-hp",
            name = "Dana Darurat 6 Bulan",
            target = 30_000_000_00L,
            saved = 18_000_000_00L,
            due = "2027-05-01",
            account = saver.id
        )

        return FinancialSnapshot(
            accounts = listOf(bca, gopay, saver) + creditAccounts,
            entries = entries,
            bills = listOf(defaultBill, nextMonthBill) + extraBills,
            budgets = emptyList(),
            goals = listOf(goal),
            plans = extraPlans,
            today = today
        )
    }

    // 1. Exact Dani prompt -> routes to FINANCIAL_ADVISORY, computes 3 scenarios, cites actual last month categories & salary
    @Test
    fun daniPrompt_routesToFinancialAdvisoryAndBuildsThreeScenarios() {
        val prompt = "buatkan rekomendasi budgeting bulan ini berdasarkan performa bulan lalu sesuai gaji gw, tapi masih bisa nabung minimal beberapa juta bulan ini"
        val snap = richSnapshot()
        val conv = AgentConversation().apply { detectLanguage(prompt, "id") }

        val arbitration = IntentArbitrator.arbitrate(prompt, conv, categories, null)
        assertEquals(ArbitratedIntent.FINANCIAL_ADVISORY, arbitration.intent)

        val resolvedMonth = FinancialAdvisorEngine.resolveTargetMonth(prompt, targetMonth, today)
        assertEquals(targetMonth, resolvedMonth)

        val dossier = FinancialAdvisorEngine.buildDossier(snap, resolvedMonth, categories, prefs, prompt)
        assertEquals(12_000_000_00L, dossier.incomeBasis)
        assertEquals(12_000_000_00L, dossier.detectedSalaryMonthly)
        assertTrue(dossier.qualitativeMultiMillionSavings)
        assertEquals(3, dossier.scenarios.size)

        val conservative = dossier.scenarios.first { it.scenario == BudgetScenario.CONSERVATIVE }
        val balanced = dossier.scenarios.first { it.scenario == BudgetScenario.BALANCED }
        val focused = dossier.scenarios.first { it.scenario == BudgetScenario.SAVINGS_FOCUSED }

        assertTrue(conservative.targetSavings >= 2_000_000_00L)
        assertTrue(balanced.targetSavings >= conservative.targetSavings)
        assertTrue(focused.targetSavings >= balanced.targetSavings)
        assertTrue(balanced.feasible)
        assertTrue(balanced.topCuts.any { it.category in setOf(food.name, entertainment.name, shopping.name) })

        // Verify math integrity: totalCategoryBudget + fixedObligations + targetSavings <= incomeBasis when feasible
        dossier.scenarios.filter { it.feasible }.forEach { sc ->
            assertTrue(sc.totalPlannedOutflow <= dossier.incomeBasis)
        }

        // When Gemma is available, ContextualFinance yields null and preserves multi-turn topic & period
        val delegated = ContextualFinance.fast(
            prompt, snap, AgentScreenScope("Assistant", targetMonth), categories, emptyList(),
            conv, preferences = prefs, modelAvailable = true
        )
        assertNull(delegated)
        assertEquals("financial_advisory", conv.activeTopic)
        assertEquals("2026-11", conv.activePeriod)
    }

    // 2. Multi-turn follow-up: Turn 1 advisory -> Turn 2 "yang paling bikin boros apa sih?" preserves period & top driver
    @Test
    fun multiTurnFollowUp_yangPalingBikinBorosPreservesPeriodAndTopDriver() {
        val snap = richSnapshot()
        val conv = AgentConversation()
        val turn1Prompt = "buatkan rekomendasi budgeting bulan ini berdasarkan performa bulan lalu sesuai gaji gw, tapi masih bisa nabung minimal beberapa juta bulan ini"
        conv.detectLanguage(turn1Prompt, "id")

        val turn1 = ContextualFinance.fast(
            turn1Prompt, snap, AgentScreenScope("Assistant", targetMonth), categories, emptyList(),
            conv, preferences = prefs, modelAvailable = false
        )
        assertNotNull(turn1)
        assertEquals("financial_advisory", conv.activeTopic)
        assertEquals("2026-11", conv.activePeriod)

        val turn2Prompt = "yang paling bikin boros apa sih?"
        val arb2 = IntentArbitrator.arbitrate(turn2Prompt, conv, categories, null)
        assertEquals(ArbitratedIntent.CONTEXTUAL_FOLLOW_UP, arb2.intent)

        val turn2 = ContextualFinance.fast(
            turn2Prompt, snap, AgentScreenScope("Assistant", targetMonth), categories, emptyList(),
            conv, preferences = prefs, modelAvailable = false
        )
        assertNotNull(turn2)
        assertTrue(turn2!!.reply.contains("2026-11"))
        assertTrue(turn2.reply.contains("Entertainment") || turn2.reply.contains("Konser"))
    }

    // 3. Multi-turn scenario refinement: Turn 1 advisory -> Turn 2 "kalau target nabung 4 juta gimana?"
    @Test
    fun multiTurnRefinement_kalauTargetNabung4JutaAdjustsScenarioAccurately() {
        val snap = richSnapshot()
        val conv = AgentConversation()
        val turn1Prompt = "buatkan rekomendasi budgeting bulan ini berdasarkan performa bulan lalu sesuai gaji gw, tapi masih bisa nabung minimal beberapa juta bulan ini"
        conv.detectLanguage(turn1Prompt, "id")

        ContextualFinance.fast(
            turn1Prompt, snap, AgentScreenScope("Assistant", targetMonth), categories, emptyList(),
            conv, preferences = prefs, modelAvailable = true
        )
        assertEquals("financial_advisory", conv.activeTopic)

        val turn2Prompt = "kalau target nabung 4 juta gimana?"
        val arb2 = IntentArbitrator.arbitrate(turn2Prompt, conv, categories, null)
        assertEquals(ArbitratedIntent.FINANCIAL_ADVISORY, arb2.intent)

        val dossier2 = FinancialAdvisorEngine.buildDossier(snap, targetMonth, categories, prefs, turn2Prompt)
        assertEquals(4_000_000_00L, dossier2.requestedSavingsTarget)
        val balanced = dossier2.scenarios.first { it.scenario == BudgetScenario.BALANCED }
        assertEquals(4_000_000_00L, balanced.targetSavings)
        assertTrue(balanced.feasible)

        val turn2Offline = ContextualFinance.fast(
            turn2Prompt, snap, AgentScreenScope("Assistant", targetMonth), categories, emptyList(),
            conv, preferences = prefs, modelAvailable = false
        )
        assertNotNull(turn2Offline)
        assertTrue(turn2Offline!!.reply.contains("Rp.4.000.000"))
    }

    // 4. Missing income / empty last month -> honest disclosure, never invents salary or savings
    @Test
    fun missingIncomeAndEmptyLastMonth_disclosesHonestlyWithoutInventingSalary() {
        val snap = richSnapshot(
            includeIncome = false,
            includeLastMonth = false,
            currentMonthExpenses = listOf(
                Entry(id = "nov-1", account = bca.id, type = "Expense", amount = 500_000_00L, date = "2026-11-10", merchant = "Warung", category = food.name)
            )
        )
        val prompt = "buatkan rekomendasi budgeting bulan ini berdasarkan performa bulan lalu sesuai gaji gw"
        val dossier = FinancialAdvisorEngine.buildDossier(snap, targetMonth, categories, prefs, prompt)

        assertEquals(0L, dossier.incomeBasis)
        assertEquals("missing", dossier.incomeBasisSource)
        assertTrue(dossier.scenarios.all { it.targetSavings == 0L && !it.feasible })
        assertTrue(dossier.missingDataDisclosures.any { it.contains("Pemasukan", ignoreCase = true) || it.contains("gaji", ignoreCase = true) })
        assertTrue(dossier.missingDataDisclosures.any { it.contains("bulan lalu", ignoreCase = true) })

        val reply = FinancialAdvisorEngine.renderOfflineAdvisory(dossier, prompt, english = false)
        assertTrue(reply.contains("Belum tercatat", ignoreCase = true) || reply.contains("belum tercatat", ignoreCase = true))
        assertFalse(reply.contains("Rp.12.000.000"))
    }

    // 5. Heavy debt / PayLater obligations -> preserves unpaid bills in fixed obligations before discretionary cuts
    @Test
    fun heavyPayLaterAndDebtObligations_preservedBeforeDiscretionaryCuts() {
        val kredivo = Account(id = "kred", name = "Kredivo", type = "Credit", provider = "Kredivo", opening = -4_500_000_00L, loanKind = "PayLater")
        val plan = InstallmentPlan(
            id = "pl-kred", name = "Cicilan Laptop", loanAccount = kredivo.id, counterparty = "Kredivo",
            sourceAccount = bca.id, principal = 4_500_000_00L, months = 1, firstDue = "2026-11-25",
            createdDate = "2026-10-25", status = "Active"
        )
        val debtBill = Bill(
            id = "pl-kred-1", name = "Cicilan Laptop 1/1", amount = 4_500_000_00L, account = bca.id,
            loanAccount = kredivo.id, installmentId = plan.id, principalAmount = 4_500_000_00L,
            due = "2026-11-25", recurrence = "Once", status = "Active"
        )
        val snap = richSnapshot(
            creditAccounts = listOf(spay, kredivo),
            extraBills = listOf(debtBill),
            extraPlans = listOf(plan)
        )
        val prompt = "buatkan rekomendasi budgeting bulan ini berdasarkan performa bulan lalu sesuai gaji gw, tapi masih bisa nabung minimal beberapa juta bulan ini"
        val dossier = FinancialAdvisorEngine.buildDossier(snap, targetMonth, categories, prefs, prompt)

        // Note: SPayLater opening -600k without schedule adds 600k live residual + 4.5M debtBill + 800k defaultBill = 5.9M unpaid!
        assertTrue(dossier.targetMonthUnpaidObligationsTotal >= 5_300_000_00L)
        assertTrue(dossier.totalPayLaterDebt >= 5_100_000_00L)

        // Debt obligations (excl. Home & Utilities bill already floored in housing category) must be preserved in fixedObligations
        val balanced = dossier.scenarios.first { it.scenario == BudgetScenario.BALANCED }
        assertTrue(balanced.fixedObligations >= 4_500_000_00L)

        // Housing unpaid bill (800k) must never be cut below 800k
        val housingAlloc = balanced.allocations.first { it.category == housing.name }
        assertTrue(housingAlloc.recommendedCap >= 800_000_00L)
    }

    // 6. Offline advisory fallback produces rich structured Indonesian & English guidance with whole-Rupiah figures
    @Test
    fun offlineAdvisoryFallback_indonesianAndEnglishWholeRupiahStructured() {
        val snap = richSnapshot()
        val promptId = "kasih saran budgeting bulan ini sesuai gaji gw dan strategi nabung"
        val convId = AgentConversation().apply { detectLanguage(promptId, "id") }
        val resId = ContextualFinance.fast(promptId, snap, AgentScreenScope("Assistant", targetMonth), categories, emptyList(), convId, preferences = prefs, modelAvailable = false)
        assertNotNull(resId)
        val replyId = resId!!.reply
        assertTrue(replyId.contains("### Ringkasan Kondisi Keuangan"))
        assertTrue(replyId.contains("### Performa"))
        assertTrue(replyId.contains("### 3 Opsi Skenario Budgeting"))
        assertTrue(replyId.contains("### Langkah Konkret"))
        assertTrue(replyId.contains("Rp.12.000.000"))
        assertFalse(replyId.contains(",00"))

        val promptEn = "recommend a budget strategy for this month based on last month's performance and my salary"
        val convEn = AgentConversation().apply { detectLanguage(promptEn, "en") }
        val resEn = ContextualFinance.fast(promptEn, snap, AgentScreenScope("Assistant", targetMonth), categories, emptyList(), convEn, preferences = prefs, modelAvailable = false)
        assertNotNull(resEn)
        val replyEn = resEn!!.reply
        assertTrue(replyEn.contains("### Financial Condition Snapshot"))
        assertTrue(replyEn.contains("### 3 Savings-First Budget Scenarios"))
        assertTrue(replyEn.contains("Rp.12.000.000"))
        assertFalse(replyEn.contains(",00"))
    }

    // 7. Non-advisory mechanical queries still route cleanly to their original intents without regression
    @Test
    fun nonAdvisoryMechanicalQueries_routeWithoutRegression() {
        val snap = richSnapshot()
        val conv = AgentConversation()

        assertEquals(
            ArbitratedIntent.PAYLATER_OBLIGATIONS,
            IntentArbitrator.arbitrate("Berapa tagihan GoPayLater bulan ini?", conv, categories, null).intent
        )
        assertEquals(
            ArbitratedIntent.SINGLE_DOMAIN_SPENDING,
            IntentArbitrator.arbitrate("Berapa pengeluaran bulan ini?", conv, categories, null).intent
        )
        assertEquals(
            ArbitratedIntent.SINGLE_DOMAIN_BALANCES,
            IntentArbitrator.arbitrate("Berapa saldo rekening BCA?", conv, categories, null).intent
        )
        assertEquals(
            ArbitratedIntent.BUDGET_PLANNING,
            IntentArbitrator.arbitrate("Buatkan budget lengkap bulan depan", conv, categories, null).intent
        )
        assertEquals(
            ArbitratedIntent.COMPOUND_MULTI_DOMAIN_ANALYSIS,
            IntentArbitrator.arbitrate("Coba analisis seluruh rekening, tagihan, cicilan, dan budget gw. Berapa dana yang benar-benar aman buat gw pakai bulan ini?", conv, categories, null).intent
        )

        val initialBudget = ContextualFinance.fast("Buatkan budget lengkap bulan depan", snap, AgentScreenScope("Insight", targetMonth), categories, emptyList(), conv, preferences = prefs)
        assertNotNull(initialBudget?.budgetPlan)
        assertEquals(
            ArbitratedIntent.BUDGET_EDIT,
            IntentArbitrator.arbitrate("Turunin Entertainment 20%", conv, categories, initialBudget).intent
        )
    }

    // 8. AgentTools evidence registration allows all dossier amounts, percentages, and dates in tools.render(...)
    @Test
    fun evidenceRegistration_allowsAllDossierNumbersAndPercentagesInAgentToolsRender() {
        val snap = richSnapshot()
        val prompt = "buatkan rekomendasi budgeting bulan ini berdasarkan performa bulan lalu sesuai gaji gw, tapi masih bisa nabung minimal beberapa juta bulan ini"
        val dossier = FinancialAdvisorEngine.buildDossier(snap, targetMonth, categories, prefs, prompt)
        val tools = AgentTools(snap, targetMonth, categories, emptyList(), request = prompt, preferences = prefs)

        tools.execute(ToolCall("read_context", mapOf("domain" to "overview", "month" to targetMonth.toString())))
        FinancialAdvisorEngine.registerEvidence(dossier, tools)

        val balanced = dossier.scenarios.first { it.scenario == BudgetScenario.BALANCED }
        val pctStr = balanced.savingsPercentOfIncome?.let {
            java.math.BigDecimal.valueOf(it).setScale(1, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + "%"
        } ?: "0%"

        val sampleReply = buildString {
            append("Gaji bulan lalu ${DisplayMoney.format(dossier.incomeBasis)}. ")
            append("Kas likuid saat ini ${DisplayMoney.format(dossier.totalLiquidCash)}, kewajiban belum dibayar ${DisplayMoney.format(dossier.targetMonthUnpaidObligationsTotal)}. ")
            append("Opsi Seimbang menargetkan tabungan ${DisplayMoney.format(balanced.targetSavings)} ($pctStr) ")
            append("dengan total batas kategori ${DisplayMoney.format(balanced.totalCategoryBudget)} per ${dossier.asOf}.")
        }
        val rendered = tools.render(sampleReply)
        assertTrue(rendered.contains(DisplayMoney.format(balanced.targetSavings)))
    }

    // 9. Multi-month history, category deltas, top merchants, goals & emergency runway
    @Test
    fun multiMonthHistoryAndRunway_computesFourMonthTrendsGoalsAndNetWorth() {
        val snap = richSnapshot()
        val dossier = FinancialAdvisorEngine.buildDossier(snap, targetMonth, categories, prefs, "rekomendasi keuangan")

        assertEquals(4, dossier.monthlyHistory.size)
        assertEquals(YearMonth.of(2026, 8), dossier.monthlyHistory[0].month)
        assertEquals(YearMonth.of(2026, 11), dossier.monthlyHistory[3].month)
        assertEquals(10_800_000_00L, dossier.lastMonthSummary.netSpending)
        assertEquals(1_200_000_00L, dossier.lastMonthSummary.surplusOrDeficit)
        assertEquals(10.0, dossier.lastMonthSummary.savingsRatePercent!!, 0.01)

        val foodDelta = dossier.categoryBreakdown.first { it.category == food.name }
        assertEquals(2_400_000_00L, foodDelta.lastMonthSpend)
        assertEquals(900_000_00L, foodDelta.targetMonthSpend)
        assertEquals(-1_500_000_00L, foodDelta.deltaAmount)
        assertTrue(foodDelta.topMerchantsLastMonth.any { it.first == "Fore & GoFood" })

        assertEquals(1, dossier.goals.size)
        assertEquals("Dana Darurat 6 Bulan", dossier.goals.first().name)
        assertTrue(dossier.emergencyRunwayMonths != null && dossier.emergencyRunwayMonths!! > 0.0)
        assertTrue(dossier.totalSavings >= 18_000_000_00L)
        assertTrue(dossier.totalPayLaterDebt >= 600_000_00L)
    }

    // 10. Stated salary + maximize savings request
    @Test
    fun statedSalaryAndMaximizeSavings_parsedCleanly() {
        val snap = richSnapshot(includeIncome = false)
        val prompt = "gaji gw 15 juta, gimana strategi nabung sebanyak mungkin bulan ini?"
        assertEquals(ArbitratedIntent.FINANCIAL_ADVISORY, IntentArbitrator.arbitrate(prompt, AgentConversation(), categories, null).intent)

        val dossier = FinancialAdvisorEngine.buildDossier(snap, targetMonth, categories, prefs, prompt)
        assertEquals(15_000_000_00L, dossier.incomeBasis)
        assertEquals("user_stated", dossier.incomeBasisSource)
        assertTrue(dossier.maximizeSavingsRequested)

        val focused = dossier.scenarios.first { it.scenario == BudgetScenario.SAVINGS_FOCUSED }
        assertTrue(focused.targetSavings >= 5_000_000_00L)
        assertTrue(focused.feasible)
    }

    // 11. AgentOrchestrator.facts includes compact monthlySummary for thisMonth & lastMonth
    @Test
    fun agentOrchestratorFacts_includesMonthlySummaryForThisAndLastMonth() {
        val snap = richSnapshot()
        val json = AgentOrchestrator.facts(snap, targetMonth, "Insight", "", emptyList(), categories)
        val obj = JsonParser.parseString(json).asJsonObject
        val summary = obj.getAsJsonObject("monthlySummary")
        assertNotNull(summary)

        val thisM = summary.getAsJsonObject("thisMonth")
        val lastM = summary.getAsJsonObject("lastMonth")
        assertEquals("2026-11", thisM.get("month").asString)
        assertEquals("2026-10", lastM.get("month").asString)
        assertEquals(Money.edit(12_000_000_00L), lastM.get("income").asString)
        assertEquals(Money.edit(10_800_000_00L), lastM.get("expense").asString)
        assertEquals(5, lastM.getAsJsonArray("topExpenseCategories").size())
    }

    // 12. toStructuredFactsMap produces whole-Rupiah compact facts payload
    @Test
    fun toStructuredFactsMap_usesWholeRupiahAndCompactSchema() {
        val snap = richSnapshot()
        val dossier = FinancialAdvisorEngine.buildDossier(snap, targetMonth, categories, prefs, "rekomendasi budgeting")
        val facts = FinancialAdvisorEngine.toStructuredFactsMap(dossier)

        assertEquals("2026-11", facts["target_month"])
        assertEquals("2026-10", facts["last_month"])
        assertEquals("Rp.12.000.000", facts["income_basis"])
        assertEquals(4, (facts["monthly_history"] as List<*>).size)
        assertEquals(3, (facts["budget_scenarios"] as List<*>).size)
        assertTrue((facts["category_performance"] as List<*>).isNotEmpty())
        assertFalse(facts.toString().contains(",00"))
    }
}
