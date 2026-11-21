package com.ledgerai.personal

import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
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

/** Run explicitly on an isolated benchmark installation with a verified supported pack. */
class Release2RealModelTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    private val setup = object : ExternalResource() {
        override fun before() {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            check(context.packageName == "com.ledgerai.personal.benchmark")
            val args = InstrumentationRegistry.getArguments()
            val pack = AiModels.get(args.getString("arqModel"))
            val model = File(context.getExternalFilesDir(null),"models/${pack.filename}")
            assumeTrue("OPEN RELEASE GATE: supported LiteRT-LM pack absent",model.isFile && model.length() == pack.size)
            val sha = MessageDigest.getInstance("SHA-256")
            model.inputStream().buffered().use { stream ->
                val buffer = ByteArray(1024 * 1024)
                while (true) {
                    val read = stream.read(buffer)
                    if (read == -1) break
                    sha.update(buffer,0,read)
                }
            }
            assertEquals(pack.hash,sha.digest().joinToString("") { "%02x".format(it) })
            context.getSharedPreferences("ai_pack",0).edit().putString("verified-${pack.id}",pack.hash).commit()
            context.getSharedPreferences("settings",0).edit().putBoolean("lock",false).putBoolean("envelope",false)
                .putBoolean("aiAutomaticInsights",false).putString("language","en").putString("aiModel",pack.id)
                .putString("aiBackend",args.getString("arqBackend") ?: "CPU").commit()
        }
    }

    @get:Rule val rule: RuleChain = RuleChain.outerRule(setup).around(compose)

    @Test fun confirmedPreferencesReachAnActualModelBudgetTurn() {
        lateinit var vm:LedgerViewModel
        compose.activityRule.scenario.onActivity { vm=ViewModelProvider(it)[LedgerViewModel::class.java] }
        compose.waitUntil(15_000){vm.ready.value}
        runBlocking {
            val store=PersonalMemory(vm.db)
            check(store.dao.page(0,1,0).isEmpty()) { "Use a fresh synthetic benchmark profile." }
            val before=vm.financialSnapshot()
            check(before.entries.isEmpty() && before.accounts.isEmpty())
            val now=YearMonth.from(before.today)
            val category=Category(key="qa",name="QA groceries")
            val wallet=Account(id="qa",name="QA wallet",opening=500_000)
            val rows=(1L..4).map { Entry(type="Income",amount=100_000,date=now.minusMonths(it).atDay(1).toString(),account=wallet.id) }
            try {
                store.suggest("fixture","chat-a",SuggestedMemory(MemorySlot.SAVINGS_PERCENT,"20"))
                val pending=store.dao.page(0,1,0).single()
                store.confirm(pending.id,pending.revision,pending.content)
                val requests=listOf("Put together next month's spending plan using my saved preferences",
                    "Buatkan anggaran bulan depan dengan preferensi saya", "Bikin budget bulan depan pakai my preferences")
                val successful=requests.mapIndexed { index,query ->
                val reply=withTimeout(120_000) {
                    AgentOrchestrator.chatWithMode(true,vm.ai,before.copy(accounts=listOf(wallet),entries=rows),now,"Plan",
                        query,listOf(category),emptyList(),AgentConversation(),personalized=store.profile(query))
                }
                    assertTrue(vm.ai.requestTimings().isNotEmpty())
                    assertEquals(before.budgets,vm.financialSnapshot().budgets)
                    val correct = reply.action=="budget_plan" && reply.budgetPlan?.evidence?.requestedSavings==20_000L
                    android.util.Log.i("ArqSkillQA","syntheticCase="+index+" correct="+correct+" action="+reply.action)
                    correct
                }
                assertEquals(listOf(true,true,true),successful)
            } finally {store.clear();vm.ai.release()}
        }
    }

    @Test fun nativeToolChoiceBudgetRevisionAndExplicitReview() {
        lateinit var vm: LedgerViewModel
        compose.activityRule.scenario.onActivity { vm=ViewModelProvider(it)[LedgerViewModel::class.java] }
        compose.waitUntil(15_000) { vm.ready.value }
        val before = runBlocking { vm.financialSnapshot() }
        check(before.accounts.isEmpty() && before.entries.isEmpty() && before.budgets.isEmpty()) {
            "Start on a clean benchmark installation containing only the verified model pack."
        }
        val day = LocalDate.now()
        val month = YearMonth.from(day)
        val cash = Account(id="real-qa-cash",name="QA Wallet",opening=2_000_000)
        val food = Category(name="QA Groceries",key="qa_groceries")
        val rent = Category(name="QA Rent",key="qa_rent")
        runBlocking {
            vm.db.ledger().put(cash)
            vm.db.ledger().put(food)
            vm.db.ledger().put(rent)
            (1L..4L).forEach { offset ->
                val date = month.minusMonths(offset).atDay(1).toString()
                vm.db.ledger().put(Entry(type="Income",account=cash.id,amount=1_600_000,date=date))
                vm.db.ledger().put(Entry(type="Expense",account=cash.id,category=food.name,amount=80_000,date=date))
                vm.db.ledger().put(Entry(type="Expense",account=cash.id,category=rent.name,amount=120_000,date=date))
            }
        }
        val snapshot = runBlocking { vm.financialSnapshot(includeAgentFacts=true) }
        val memory = AgentConversation()
        fun ask(text: String,skill: String,active: AiProposal? = null): AiProposal = runBlocking {
            check(AiBenchmark.thermal(vm.getApplication()) < 2) { "The isolated test device is thermally constrained." }
            val start = SystemClock.elapsedRealtime()
            val answer = withTimeout(120_000) {
                AgentOrchestrator.chat(vm.ai,snapshot,month,"Insight",text,listOf(food,rent),emptyList(),memory,
                    options=AiModelOptions.read(vm.prefs),activeBudget=active)
            }
            assertTrue("Actual inference timings must be present",vm.ai.requestTimings().isNotEmpty())
            assertTrue("Chosen tool must include $skill, got ${vm.ai.lastToolNames}",skill in vm.ai.lastToolNames)
            println("ARQ_RELEASE2_MODEL skill=$skill elapsedMs=${SystemClock.elapsedRealtime()-start} action=${answer.action}")
            answer
        }
        try {
            val balance = ask("Which of my tracked accounts can I access? Use the account context and give its recorded balance.","read_context")
            assertTrue(balance.reply.contains(cash.name))
            val draft = ask("Bikinin rencana lengkap buat bulan depan dari empat bulan lalu, pakai kategori belanjaku.","prepare_budget_plan")
            assertEquals("budget_plan",draft.action)
            assertEquals(setOf(food.key,rent.key),draft.budgetPlan?.lines?.map { it.key }?.toSet())
            val revised = ask("Ubah QA Groceries jadi Rp1.250, keep the other allocation as is ya.","revise_budget_plan",draft)
            assertEquals(draft.requestId,revised.requestId)
            val plan = requireNotNull(revised.budgetPlan)
            assertEquals(125_000L,plan.lines.single { it.key==food.key }.amount)
            assertEquals(draft.budgetPlan?.lines?.single { it.key==rent.key }?.amount,plan.lines.single { it.key==rent.key }.amount)
            assertTrue(runBlocking { vm.db.ledger().currentBudgets().isEmpty() })
            compose.activityRule.scenario.onActivity { activity ->
                UiCopy.set(activity,"en")
                vm.envelope.value=false
                activity.setContent { LedgerTheme(true) { BudgetPlanReview(vm,revised.requestId,plan) {} } }
            }
            compose.waitUntil(15_000) { compose.onAllNodesWithText("Save all allocations").fetchSemanticsNodes().isNotEmpty() }
            assertTrue(runBlocking { vm.db.ledger().currentBudgets().isEmpty() })
            compose.onNodeWithText("Save all allocations").performClick()
            compose.waitUntil(15_000) { runBlocking { vm.db.budgetPlans().get(revised.requestId)?.state == BudgetPlanState.FUNDED.name } }
            val saved = runBlocking { vm.db.ledger().currentBudgets() }
            assertEquals(plan.lines.associate { it.name to it.amount },saved.associate { it.category to it.amount })
        } finally {
            runBlocking { vm.ai.release() }
        }
    }
}
