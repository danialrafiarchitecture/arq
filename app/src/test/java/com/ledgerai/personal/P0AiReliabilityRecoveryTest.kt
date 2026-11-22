package com.ledgerai.personal

import com.google.gson.Gson
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class P0AiReliabilityRecoveryTest {
    private val today = LocalDate.of(2026, 11, 21)
    private val month = YearMonth.from(today)
    private val food = Category(name = "Food & Dining", key = "food")
    private val groceries = Category(name = "Groceries", key = "groceries")
    private val entertainment = Category(name = "Entertainment", key = "entertainment")
    private val utilities = Category(name = "Bills & Utilities", key = "utilities")
    private val housing = Category(name = "Housing", key = "housing")
    private val categories = listOf(food, groceries, entertainment, utilities, housing)

    private val bca = Account(id = "bca", name = "BCA", opening = 10_000_000_00L) // IDR 10,000,000
    private val saver = Account(id = "saver", name = "Dana Darurat", type = "Savings", opening = 5_000_000_00L)
    private val prefs = ReportPreferences(
        essential = setOf(food.name, groceries.name, utilities.name, housing.name),
        discretionary = setOf(entertainment.name),
        reserves = setOf(saver.id)
    )

    private fun sampleSnapshot(
        creditAccounts: List<Account> = emptyList(),
        bills: List<Bill> = emptyList(),
        plans: List<InstallmentPlan> = emptyList(),
        entries: List<Entry> = listOf(
            Entry(id = "inc-1", account = bca.id, type = "Income", amount = 8_000_000_00L, date = "2026-11-01", merchant = "Gaji", category = "Salary"),
            Entry(id = "exp-1", account = bca.id, type = "Expense", amount = 1_500_000_00L, date = "2026-11-05", merchant = "Kopi & Makan", category = food.name),
            Entry(id = "exp-2", account = bca.id, type = "Expense", amount = 2_400_000_00L, date = "2026-11-08", merchant = "Bioskop & Konser", category = entertainment.name),
            Entry(id = "exp-3", account = bca.id, type = "Expense", amount = 600_000_00L, date = "2026-11-12", merchant = "Supermarket", category = groceries.name)
        ),
        budgets: List<Budget> = emptyList()
    ): FinancialSnapshot = FinancialSnapshot(
        accounts = listOf(bca, saver) + creditAccounts,
        entries = entries,
        bills = bills,
        budgets = budgets,
        goals = emptyList(),
        plans = plans,
        today = today
    )

    // 1. Failure 01: Multi-turn follow-up preserves context, topic, period & reads fresh spending drivers
    @Test
    fun failure01_multiTurnFollowUpPreservesPeriodAndTopContributors() {
        val conv = AgentConversation()
        val snap = sampleSnapshot()

        val turn1 = ContextualFinance.fast(
            "Bro, coba cek kondisi keuangan gw bulan ini. Menurut lo masih sehat gak?",
            snap, AgentScreenScope("Insight", month), categories, emptyList(), conv, preferences = prefs, modelAvailable = false
        )
        assertNotNull(turn1)
        assertEquals("financial_overview", conv.activeTopic)
        assertEquals("2026-11", conv.activePeriod)

        val turn2 = ContextualFinance.fast(
            "Yang paling bikin boros apa sih?",
            snap, AgentScreenScope("Insight", month), categories, emptyList(), conv, preferences = prefs, modelAvailable = false
        )
        assertNotNull(turn2)
        assertTrue(turn2!!.reply.contains("2026-11"))
        assertTrue(turn2.reply.contains("Entertainment") || turn2.reply.contains("Bioskop"))
    }

    // 2. Failure 01: ActiveTaskContext Gson round-trip & backward compatibility on schemaVersion 3
    @Test
    fun failure01_activeTaskContextPersistsAndDecodesBackwardsCompatibly() {
        val gson = Gson()
        val rich = ActiveTaskContext(
            schemaVersion = 3,
            period = "2026-11",
            activeTopic = "financial_overview",
            activePeriod = "2026-11",
            lastDomains = listOf("overview", "spending", "bills"),
            sessionEpoch = 7L
        )
        val decoded = gson.fromJson(gson.toJson(rich), ActiveTaskContext::class.java)
        assertEquals("financial_overview", decoded.activeTopic)
        assertEquals("2026-11", decoded.activePeriod)
        assertEquals(listOf("overview", "spending", "bills"), decoded.lastDomains)
        assertEquals(7L, decoded.sessionEpoch)

        val legacyJson = """{"schemaVersion":3,"period":"2026-11","lastSavedEntryId":""}"""
        val legacyDecoded = gson.fromJson(legacyJson, ActiveTaskContext::class.java)
        assertNull(legacyDecoded.activeTopic)
        assertEquals(emptyList<String>(), legacyDecoded.lastDomains)
    }

    // 3. Failure 02: Compound multi-domain query never hijacked by narrow obligation handler
    @Test
    fun failure02_compoundSafeToSpendArbitratesOverviewInsteadOfNarrowNoBills() {
        val snap = sampleSnapshot(
            budgets = listOf(Budget(id = "b1", category = groceries.name, month = "2026-11", amount = 1_200_000_00L))
        )
        val prompt = "Coba analisis seluruh rekening, tagihan, cicilan, dan budget gw. Berapa dana yang benar-benar aman buat gw pakai bulan ini?"
        val arbitration = IntentArbitrator.arbitrate(prompt, AgentConversation(), categories, null)
        assertEquals(ArbitratedIntent.COMPOUND_MULTI_DOMAIN_ANALYSIS, arbitration.intent)
        assertTrue(arbitration.matchedDomains.containsAll(setOf("accounts", "bills", "installments", "budgets")))

        val fallback = ContextualFinance.fast(
            prompt, snap, AgentScreenScope("Insight", month), categories, emptyList(), AgentConversation(),
            preferences = prefs, modelAvailable = false
        )
        assertNotNull(fallback)
        assertFalse(fallback!!.reply.contains("Tidak ada kewajiban belum dibayar yang tercatat"))
        assertTrue(fallback.reply.contains("Kas likuid", ignoreCase = true) || fallback.reply.contains("Dana aman", ignoreCase = true))

        // When Gemma is installed, fast-path yields to LLM with hydrated multi-domain facts & topic memory
        val convWithModel = AgentConversation()
        val delegated = ContextualFinance.fast(
            prompt, snap, AgentScreenScope("Insight", month), categories, emptyList(), convWithModel,
            preferences = prefs, modelAvailable = true
        )
        assertNull(delegated)
        assertEquals("overview", convWithModel.lastReadArguments()?.get("domain"))
    }

    // 4. Failure 02: Multi-domain projection explicitly discloses missing data
    @Test
    fun failure02_overviewDisclosesMissingBudgetsAndAccountsExplicitly() {
        val emptySnap = FinancialSnapshot(accounts = emptyList(), entries = emptyList(), bills = emptyList(), budgets = emptyList(), goals = emptyList(), plans = emptyList(), today = today)
        val projection = FinancialOverviewProjection.project(emptySnap, month, prefs)
        assertTrue(projection.missingData.any { it.contains("rekening likuid", ignoreCase = true) })
        assertTrue(projection.missingData.any { it.contains("anggaran", ignoreCase = true) })
    }

    // 5. Failure 03: Six-month analysis request succeeds with only 1 active month of history
    @Test
    fun failure03_sparseOneMonthHistoryProducesPreliminaryNextMonthBudget() {
        val prompt = "Bro, analisis keuangan gw selama enam bulan terakhir. Terus bikinin seluruh budget bulan depan yang realistis. Prioritasin kebutuhan pokok, cicilan, dana darurat, dan tabungan."
        val snap = sampleSnapshot() // Only November 2026 entries exist; 0 prior completed months!
        val conv = AgentConversation()
        val draft = ContextualFinance.fast(
            prompt, snap, AgentScreenScope("Insight", month), categories, emptyList(), conv, preferences = prefs
        )
        assertNotNull(draft)
        val plan = requireNotNull(draft!!.budgetPlan)
        assertEquals("2026-12", plan.month)
        val ev = requireNotNull(plan.evidence)
        assertEquals(6, ev.requestedHistoryMonths)
        assertEquals(0, ev.observedCompletedMonths)
        assertEquals(1, ev.observedMonths)
        assertEquals("preliminary", ev.confidenceLevel)
        assertTrue(plan.lines.first { it.key == entertainment.key }.amount > 0L)
        assertTrue(draft.reply.contains("6") && draft.reply.contains("0"))
    }

    // 6. Failure 03: Expanded history window 1..12 accepted cleanly
    @Test
    fun failure03_shortAndLongHistoryWindowsAreAccepted() {
        val snap = sampleSnapshot()
        val p1 = BudgetPlanningEngine.recommend(snap, BudgetPlanningRequest(month.plusMonths(1), historyMonths = 1), categories, prefs)
        val p12 = BudgetPlanningEngine.recommend(snap, BudgetPlanningRequest(month.plusMonths(1), historyMonths = 12), categories, prefs)
        assertEquals(1, p1.evidence?.requestedHistoryMonths)
        assertEquals(12, p12.evidence?.requestedHistoryMonths)
    }

    // 7. Failure 04: Relative percentage edit cuts category accurately with BigDecimal rounding and keeps others intact
    @Test
    fun failure04_relativePercentageEditUpdatesNamedCategoryAndPreservesOthers() {
        val snap = sampleSnapshot()
        val conv = AgentConversation()
        val initial = requireNotNull(
            ContextualFinance.fast("Buatkan budget lengkap bulan depan", snap, AgentScreenScope("Insight", month), categories, emptyList(), conv, preferences = prefs)
        )
        val beforeEnt = initial.budgetPlan!!.lines.first { it.key == entertainment.key }.amount
        val beforeFood = initial.budgetPlan!!.lines.first { it.key == food.key }.amount
        assertTrue(beforeEnt > 0L)

        val edited = requireNotNull(
            ContextualFinance.fast("Turunin Entertainment 20%", snap, AgentScreenScope("Insight", month), categories, emptyList(), conv, preferences = prefs, activeBudget = initial)
        )
        val afterPlan = requireNotNull(edited.budgetPlan)
        val afterEnt = afterPlan.lines.first { it.key == entertainment.key }.amount
        val afterFood = afterPlan.lines.first { it.key == food.key }.amount
        assertEquals((beforeEnt * 80L + 50L) / 100L, afterEnt)
        assertEquals(beforeFood, afterFood)
    }

    // 8. Failure 04: Delta edit & mixed multi-clause edit work without verb bleed & pass validateModelEdits
    @Test
    fun failure04_deltaAndMixedCompoundEditsWorkCleanlyWithoutVerbBleed() {
        val snap = sampleSnapshot()
        val conv = AgentConversation()
        val initial = requireNotNull(
            ContextualFinance.fast("Buatkan budget lengkap bulan depan", snap, AgentScreenScope("Insight", month), categories, emptyList(), conv, preferences = prefs)
        )
        val plan = requireNotNull(initial.budgetPlan)
        val beforeEnt = plan.lines.first { it.key == entertainment.key }.amount
        val beforeGroc = plan.lines.first { it.key == groceries.key }.amount

        val mixedText = "Turunin Entertainment 20% dan tambahin Groceries 150rb"
        val parsedMixed = requireNotNull(BudgetPlanLanguage.revision(mixedText, categories, plan))
        assertEquals((beforeEnt * 80L + 50L) / 100L, parsedMixed[entertainment.key])
        assertEquals(beforeGroc + 15_000_000L, parsedMixed[groceries.key])

        // validateModelEdits accepts computed relative values and rejects mismatched figures
        BudgetPlanLanguage.validateModelEdits(mixedText, parsedMixed, categories, plan)
        assertFalse(runCatching {
            BudgetPlanLanguage.validateModelEdits(mixedText, mapOf(entertainment.key to 100_000L), categories, plan)
        }.isSuccess)
    }

    // 9. Failure 05: Active PayLater installment plan + synthetic `credit-*` bill must never double-count 2x
    @Test
    fun failure05_payLaterReconciliationSuppressesStaleSyntheticCreditDoubleCount() {
        val spay = Account(id = "spay", name = "SPayLater", type = "Credit", provider = "Shopee", opening = -1_000_000_00L, loanKind = "PayLater")
        val plan = InstallmentPlan(id = "pl-1", name = "Cicilan HP", loanAccount = spay.id, counterparty = "Shopee", sourceAccount = bca.id, principal = 1_000_000_00L, months = 2, firstDue = "2026-11-10", createdDate = "2026-10-10", status = "Active")
        val bill1 = Bill(id = "pl-1-1", name = "Cicilan HP 1/2", amount = 500_000_00L, account = bca.id, loanAccount = spay.id, installmentId = plan.id, principalAmount = 500_000_00L, due = "2026-11-10", recurrence = "Once", status = "Active")
        val bill2 = Bill(id = "pl-1-2", name = "Cicilan HP 2/2", amount = 500_000_00L, account = bca.id, loanAccount = spay.id, installmentId = plan.id, principalAmount = 500_000_00L, due = "2026-12-10", recurrence = "Once", status = "Active")
        // Stale synthetic bill created by legacy sync before installment deduction
        val staleCredit = Bill(id = "credit-spay", name = "SPayLater payment", amount = 1_000_000_00L, account = bca.id, loanAccount = spay.id, installmentId = "", due = "2026-11-25", recurrence = "Once", status = "Active")

        val snap = sampleSnapshot(creditAccounts = listOf(spay), bills = listOf(bill1, bill2, staleCredit), plans = listOf(plan))
        val novResult = FinancialObligations.read(snap, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 1), "paylater")
        assertEquals(FinancialCoverage.SUCCESS, novResult.coverage)
        // Must count ONLY 500k (pl-1-1), NOT 1.5M (500k + stale 1M credit-spay)!
        assertEquals(500_000_00L, novResult.unpaid)
        assertTrue(novResult.rows.none { it.id == "credit-spay" })

        // Now verify partial unallocated balance (1.2M balance vs 1M planned -> 200k residual kept accurately)
        val higherBalanceSnap = snap.copy(accounts = listOf(bca, saver, spay.copy(opening = -1_200_000_00L)))
        val withResidual = FinancialObligations.read(higherBalanceSnap, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 1), "paylater")
        assertEquals(700_000_00L, withResidual.unpaid) // 500k pl-1-1 + 200k live residual
    }

    // 10. Failure 05: Distinct plans on same provider remain additive, while duplicate (installmentId, due) rows dedup
    @Test
    fun failure05_distinctPlansOnSameProviderStaySeparateWhileSlotDuplicatesDedup() {
        val spay = Account(id = "spay", name = "SPayLater", type = "Credit", provider = "Shopee", opening = -800_000_00L, loanKind = "PayLater")
        val planA = InstallmentPlan(id = "pl-a", name = "Sepatu", loanAccount = spay.id, sourceAccount = bca.id, principal = 500_000_00L, months = 1, firstDue = "2026-11-15", createdDate = "2026-11-01", status = "Active")
        val planB = InstallmentPlan(id = "pl-b", name = "Tas", loanAccount = spay.id, sourceAccount = bca.id, principal = 300_000_00L, months = 1, firstDue = "2026-11-15", createdDate = "2026-11-02", status = "Active")
        val billA_v1 = Bill(id = "pl-a-1", name = "Sepatu 1/1", amount = 500_000_00L, account = bca.id, loanAccount = spay.id, installmentId = planA.id, principalAmount = 500_000_00L, due = "2026-11-15", recurrence = "Once", status = "Active")
        val billA_v2 = Bill(id = "pl-a-v2-1", name = "Sepatu 1/1", amount = 500_000_00L, account = bca.id, loanAccount = spay.id, installmentId = planA.id, principalAmount = 500_000_00L, due = "2026-11-15", recurrence = "Once", status = "Active")
        val billB = Bill(id = "pl-b-1", name = "Tas 1/1", amount = 300_000_00L, account = bca.id, loanAccount = spay.id, installmentId = planB.id, principalAmount = 300_000_00L, due = "2026-11-15", recurrence = "Once", status = "Active")

        val snap = sampleSnapshot(creditAccounts = listOf(spay), bills = listOf(billA_v1, billA_v2, billB), plans = listOf(planA, planB))
        val res = FinancialObligations.read(snap, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 1), "paylater")
        assertEquals(800_000_00L, res.unpaid) // 500k (A deduped) + 300k (B separate plan)
        assertEquals(2, res.rows.size)
    }

    // 11. Failure 05: PayLater scoping honors loanKind="PayLater" & excludes closed plans and utilities
    @Test
    fun failure05_payLaterScopeIncludesLoanKindAndExcludesClosedAndUtilities() {
        val kredivo = Account(id = "kred", name = "Kredivo", type = "Credit", provider = "Kredivo", opening = -400_000_00L, loanKind = "PayLater")
        val activePlan = InstallmentPlan(id = "k-1", name = "Belanja", loanAccount = kredivo.id, sourceAccount = bca.id, principal = 400_000_00L, months = 1, firstDue = "2026-11-22", createdDate = "2026-11-01", status = "Active")
        val closedPlan = InstallmentPlan(id = "k-old", name = "Lama", loanAccount = kredivo.id, sourceAccount = bca.id, principal = 900_000_00L, months = 1, firstDue = "2026-11-22", createdDate = "2026-10-01", status = "Closed")
        val activeBill = Bill(id = "k-1-1", name = "Belanja 1/1", amount = 400_000_00L, account = bca.id, loanAccount = kredivo.id, installmentId = activePlan.id, principalAmount = 400_000_00L, due = "2026-11-22", recurrence = "Once", status = "Active")
        val closedBill = Bill(id = "k-old-1", name = "Lama 1/1", amount = 900_000_00L, account = bca.id, loanAccount = kredivo.id, installmentId = closedPlan.id, principalAmount = 900_000_00L, due = "2026-11-22", recurrence = "Once", status = "Active")
        val plnBill = Bill(id = "util-pln", name = "Listrik PLN", amount = 500_000_00L, account = bca.id, category = utilities.name, due = "2026-11-25", recurrence = "Monthly", status = "Active")

        val snap = sampleSnapshot(creditAccounts = listOf(kredivo), bills = listOf(activeBill, closedBill, plnBill), plans = listOf(activePlan, closedPlan))
        val res = FinancialObligations.read(snap, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 1), "paylater")
        assertEquals(400_000_00L, res.unpaid)
        assertEquals(listOf(activeBill), res.rows)
    }

    // 12. Privacy diagnostics: AiDiagnostics stores bounded safe metadata without prompts or financial text
    @Test
    fun privacyDiagnosticsStoresSafeRoutingTelemetryOnly() {
        AiDiagnostics.clear()
        AiDiagnostics.record(
            AiTurnDiagnostics(
                timestampMs = 1_795_200_000_000L,
                route = "model_first_turn",
                arbitratedIntent = ArbitratedIntent.COMPOUND_MULTI_DOMAIN_ANALYSIS.name,
                modelId = "quality",
                backend = "GPU",
                modelInstalled = false,
                contextTokensRequested = 16384,
                outputBudgetTokens = 640,
                thinkingEnabled = true,
                initMs = 120L,
                generationMs = 450L,
                toolCalls = listOf("read_context"),
                fallbackReason = null
            )
        )
        val latest = requireNotNull(AiDiagnostics.latest())
        val serialized = Gson().toJson(latest)
        assertEquals("quality", latest.modelId)
        assertEquals("GPU", latest.backend)
        assertFalse(serialized.contains("BCA"))
        assertFalse(serialized.contains("Kopi"))
        assertFalse(serialized.contains("8.000.000"))
        AiDiagnostics.clear()
    }
}
