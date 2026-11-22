package com.ledgerai.personal

import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate
import java.time.YearMonth

/** Runs on an isolated benchmark install when the real Gemma 4 E2B LiteRT-LM pack is present. */
class P0GemmaRealModelTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    private val setup = object : ExternalResource() {
        override fun before() {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            check(context.packageName == "com.ledgerai.personal.benchmark")
            val args = InstrumentationRegistry.getArguments()
            val pack = AiModels.get(args.getString("arqModel") ?: "quality")
            val model = File(context.getExternalFilesDir(null), "models/${pack.filename}")
            assumeTrue("OPEN RELEASE GATE: supported LiteRT-LM pack absent (${pack.filename})", model.isFile && model.length() == pack.size)
            val sha = MessageDigest.getInstance("SHA-256")
            model.inputStream().buffered().use { stream ->
                val buffer = ByteArray(1024 * 1024)
                while (true) {
                    val read = stream.read(buffer)
                    if (read == -1) break
                    sha.update(buffer, 0, read)
                }
            }
            assertEquals(pack.hash, sha.digest().joinToString("") { "%02x".format(it) })
            context.getSharedPreferences("ai_pack", 0).edit().putString("verified-${pack.id}", pack.hash).commit()
            context.getSharedPreferences("settings", 0).edit()
                .putBoolean("lock", false)
                .putBoolean("envelope", false)
                .putBoolean("aiAutomaticInsights", false)
                .putString("language", "id")
                .putString("aiModel", pack.id)
                .putString("aiBackend", args.getString("arqBackend") ?: "CPU")
                .commit()
        }
    }

    @get:Rule
    val rule: RuleChain = RuleChain.outerRule(setup).around(compose)

    @Test
    fun realGemmaMultiTurnContextAndCompoundSafeSpend() {
        lateinit var vm: LedgerViewModel
        compose.activityRule.scenario.onActivity { vm = ViewModelProvider(it)[LedgerViewModel::class.java] }
        compose.waitUntil(15_000) { vm.ready.value }

        val today = LocalDate.now()
        val month = YearMonth.from(today)
        val bca = Account(id = "gemma-bca", name = "BCA Utama", opening = 8_000_000_00L)
        val reserve = Account(id = "gemma-save", name = "Dana Darurat", type = "Savings", opening = 5_000_000_00L)
        val spay = Account(id = "gemma-spay", name = "SPayLater", type = "Credit", provider = "Shopee", opening = -600_000_00L, loanKind = "PayLater")
        val food = Category(key = "food", name = "Food & Dining")
        val ent = Category(key = "entertainment", name = "Entertainment")
        val categories = listOf(food, ent)
        val prefs = ReportPreferences(essential = setOf(food.name), discretionary = setOf(ent.name), reserves = setOf(reserve.id))
        val entries = listOf(
            Entry(id = "g-inc", account = bca.id, type = "Income", amount = 9_000_000_00L, date = today.withDayOfMonth(1).toString(), merchant = "Gaji", category = "Salary"),
            Entry(id = "g-ent", account = bca.id, type = "Expense", amount = 2_200_000_00L, date = today.withDayOfMonth(2).toString(), merchant = "Kopi & Hiburan", category = ent.name),
            Entry(id = "g-food", account = bca.id, type = "Expense", amount = 700_000_00L, date = today.withDayOfMonth(3).toString(), merchant = "Warteg", category = food.name)
        )
        val plan = InstallmentPlan(id = "g-pl", name = "Cicilan", loanAccount = spay.id, sourceAccount = bca.id, principal = 600_000_00L, months = 2, firstDue = today.toString(), createdDate = today.minusDays(5).toString(), status = "Active")
        val bills = listOf(
            Bill(id = "g-pl-1", name = "Cicilan SPayLater 1/2", amount = 300_000_00L, account = bca.id, loanAccount = spay.id, installmentId = plan.id, principalAmount = 300_000_00L, due = today.plusDays(2).toString(), recurrence = "Once", status = "Active"),
            Bill(id = "credit-gemma-spay", name = "SPayLater payment", amount = 600_000_00L, account = bca.id, loanAccount = spay.id, due = today.plusDays(5).toString(), recurrence = "Once", status = "Active")
        )
        val snap = FinancialSnapshot(
            accounts = listOf(bca, reserve, spay),
            entries = entries,
            bills = bills,
            budgets = listOf(Budget(id = "g-b", category = food.name, month = month.toString(), amount = 1_500_000_00L)),
            goals = emptyList(),
            plans = listOf(plan),
            today = today
        )
        val conv = AgentConversation().apply { detectLanguage("Cek kondisi keuangan gw", "id") }

        try {
            val started1 = SystemClock.elapsedRealtime()
            val turn1 = runBlocking {
                withTimeout(180_000) {
                    AgentOrchestrator.chatWithMode(
                        true, vm.ai, snap, month, "Insight",
                        "Bro, coba cek kondisi keuangan gw bulan ini. Menurut lo masih sehat gak?",
                        categories, emptyList(), conv, options = AiModelOptions.read(vm.prefs), preferences = prefs
                    )
                }
            }
            val t1 = vm.ai.requestTimings()
            Log.i("ArqGemmaQA", "turn1 elapsedMs=${SystemClock.elapsedRealtime() - started1} backend=${vm.ai.backendName} timings=$t1 topic=${conv.activeTopic} period=${conv.activePeriod}")
            assertTrue("Expected real LLM timings on turn 1", t1.isNotEmpty())
            assertTrue(turn1.reply.isNotBlank())
            assertEquals("financial_overview", conv.activeTopic)
            assertEquals(month.toString(), conv.activePeriod)

            val started2 = SystemClock.elapsedRealtime()
            val turn2 = runBlocking {
                withTimeout(180_000) {
                    AgentOrchestrator.chatWithMode(
                        true, vm.ai, snap, month, "Insight",
                        "Yang paling bikin boros apa sih?",
                        categories, emptyList(), conv, options = AiModelOptions.read(vm.prefs), preferences = prefs
                    )
                }
            }
            val t2 = vm.ai.requestTimings()
            Log.i("ArqGemmaQA", "turn2 elapsedMs=${SystemClock.elapsedRealtime() - started2} timings=$t2 diag=${AiDiagnostics.latest()}")
            assertTrue("Expected real LLM timings on turn 2", t2.isNotEmpty())
            assertTrue(turn2.reply.isNotBlank())

            val started3 = SystemClock.elapsedRealtime()
            val turn3 = runBlocking {
                withTimeout(180_000) {
                    AgentOrchestrator.chatWithMode(
                        true, vm.ai, snap, month, "Insight",
                        "Coba analisis seluruh rekening, tagihan, cicilan, dan budget gw. Berapa dana yang benar-benar aman buat gw pakai bulan ini?",
                        categories, emptyList(), conv, options = AiModelOptions.read(vm.prefs), preferences = prefs
                    )
                }
            }
            val t3 = vm.ai.requestTimings()
            Log.i("ArqGemmaQA", "turn3 elapsedMs=${SystemClock.elapsedRealtime() - started3} timings=$t3 diag=${AiDiagnostics.latest()}")
            assertTrue("Expected real LLM timings on turn 3", t3.isNotEmpty())
            assertFalse(turn3.reply.contains("Tidak ada kewajiban belum dibayar yang tercatat"))
        } finally {
            runBlocking { vm.ai.release() }
        }
    }

    @Test
    fun realGemmaPayLaterReconciledWithoutDoubleCount() {
        lateinit var vm: LedgerViewModel
        compose.activityRule.scenario.onActivity { vm = ViewModelProvider(it)[LedgerViewModel::class.java] }
        compose.waitUntil(15_000) { vm.ready.value }

        val today = LocalDate.now()
        val bca = Account(id = "pl-bca", name = "BCA", opening = 5_000_000_00L)
        val spay = Account(id = "pl-spay", name = "SPayLater", type = "Credit", provider = "Shopee", opening = -1_000_000_00L, loanKind = "PayLater")
        val plan = InstallmentPlan(id = "pl-plan", name = "Cicilan Laptop", loanAccount = spay.id, sourceAccount = bca.id, principal = 1_000_000_00L, months = 2, firstDue = today.toString(), createdDate = today.minusDays(5).toString(), status = "Active")
        val bill = Bill(id = "pl-plan-1", name = "Cicilan 1/2", amount = 500_000_00L, account = bca.id, loanAccount = spay.id, installmentId = plan.id, principalAmount = 500_000_00L, due = today.plusDays(3).toString(), recurrence = "Once", status = "Active")
        val staleCredit = Bill(id = "credit-pl-spay", name = "SPayLater payment", amount = 1_000_000_00L, account = bca.id, loanAccount = spay.id, due = today.plusDays(5).toString(), recurrence = "Once", status = "Active")
        val snap = FinancialSnapshot(accounts = listOf(bca, spay), entries = emptyList(), bills = listOf(bill, staleCredit), budgets = emptyList(), goals = emptyList(), plans = listOf(plan), today = today)
        val res = FinancialObligations.read(snap, today.withDayOfMonth(1), today.withDayOfMonth(1).plusMonths(1), "paylater")
        assertEquals(500_000_00L, res.unpaid)
        assertTrue(res.rows.none { it.id == "credit-pl-spay" })

        try {
            val conv = AgentConversation().apply { detectLanguage("Cek SPayLater gw", "id") }
            val reply = runBlocking {
                withTimeout(180_000) {
                    AgentOrchestrator.chatWithMode(
                        true, vm.ai, snap, YearMonth.from(today), "Bills",
                        "Total cicilan SPayLater yang jatuh tempo bulan ini berapa dan aman dibayar pakai BCA nggak?",
                        emptyList(), emptyList(), conv, options = AiModelOptions.read(vm.prefs)
                    )
                }
            }
            Log.i("ArqGemmaQA", "payLaterRealReplyLen=${reply.reply.length} timings=${vm.ai.requestTimings()}")
            assertTrue(vm.ai.requestTimings().isNotEmpty())
            assertFalse(reply.reply.contains("1.500.000"))
        } finally {
            runBlocking { vm.ai.release() }
        }
    }
}
