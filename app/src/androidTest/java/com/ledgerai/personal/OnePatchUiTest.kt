package com.ledgerai.personal

import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.activity.compose.setContent
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain

class OnePatchUiTest {
    private val compose=createAndroidComposeRule<MainActivity>()
    private val setup=object:ExternalResource() {
        override fun before() {
            val context=InstrumentationRegistry.getInstrumentation().targetContext
            check(context.packageName=="com.ledgerai.personal.benchmark")
            context.getSharedPreferences("settings",0).edit().putBoolean("arqAgentV2Enabled",true).putBoolean("aiAutomaticInsights",false).putBoolean("lock",false).putString("language","id").commit()
        }
        override fun after() {
            InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("settings",0).edit().putBoolean("arqAgentV2Enabled",false).commit()
        }
    }
    @get:Rule val rules:RuleChain=RuleChain.outerRule(setup).around(compose)

    @Test fun supersededAiReviewCannotWriteButActiveReviewCanCommitOnce() {
        lateinit var vm:LedgerViewModel
        compose.activityRule.scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
        compose.waitUntil(15000){vm.ready.value}
        runBlocking {vm.openChatSession()}
        val old=AiProposal(action="goal",requestId="obsolete-goal-review",merchant="Synthetic obsolete goal",amount="100000")
        val active=old.copy(requestId="active-goal-review",merchant="Synthetic active goal",amount="200000")
        val oldGoal=Goal(id=old.requestId,name=old.merchant,target=10000000)
        val newGoal=Goal(id=active.requestId,name=active.merchant,target=20000000)
        try {
            compose.runOnIdle {
                vm.aiChat.value=listOf(AiChatMessage("arq.","",proposal=old),AiChatMessage("arq.","",proposal=active))
                vm.saveReviewed(oldGoal,old.requestId)
            }
            compose.waitUntil(10000){vm.actionError.value!=null}
            assertNull(runBlocking {vm.db.agentState().commit(old.requestId)})
            assertTrue(runBlocking {vm.db.ledger().currentGoals().none {it.id==oldGoal.id}})
            val applied=java.util.concurrent.CountDownLatch(2)
            compose.runOnIdle {repeat(2){vm.saveReviewed(newGoal,active.requestId){applied.countDown()}}}
            assertTrue(applied.await(15,java.util.concurrent.TimeUnit.SECONDS))
            assertEquals(newGoal,runBlocking {vm.db.ledger().currentGoals().single {it.id==newGoal.id}})
            assertEquals(1,runBlocking {vm.db.agentState().commits().count {it.requestId==active.requestId}})
        } finally {
            compose.runOnIdle {vm.clearAiChat()}
            runBlocking {
                vm.db.ledger().remove(newGoal)
                vm.db.ledger().remove(oldGoal)
                vm.db.openHelper.writableDatabase.execSQL("DELETE FROM ai_commit_log WHERE requestId IN (?,?)",arrayOf(old.requestId,active.requestId))
            }
        }
    }

    @Test fun clearingChatCannotResurrectQueuedMessagesOrKeepPreviousTaskContext() {
        lateinit var vm:LedgerViewModel
        compose.activityRule.scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
        compose.waitUntil(15000){vm.ready.value}
        runBlocking {vm.openChatSession()}
        val previous=vm.activeChatSessionId
        val ledgerBefore=runBlocking {vm.db.ledger().currentEntries()}
        compose.runOnIdle {
            vm.aiLastEntryId="synthetic-old-context"
            vm.aiChat.value=listOf(AiChatMessage("You","Synthetic queued message"))
            vm.aiTranscriptDraft.value="Synthetic queued transcription"
            vm.clearAiChat()
        }
        compose.waitUntil(10000){vm.activeChatSessionId!=previous&&vm.aiChat.value.isEmpty()}
        // Let the existing debounced writer run; its stale session snapshot must be discarded.
        runBlocking {kotlinx.coroutines.delay(650)}
        assertEquals("",vm.aiLastEntryId);assertNull(vm.aiTranscriptDraft.value)
        assertTrue(runBlocking {vm.db.agentState().sessions().none {it.id==previous}})
        assertNull(runBlocking {vm.db.agentState().task(previous)})
        assertEquals(ledgerBefore,runBlocking {vm.db.ledger().currentEntries()})
    }

    @Test fun scanOpensCameraWithVisibleSafeShutterAndLocalizedFlashlight() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        instrumentation.uiAutomation.grantRuntimePermission(instrumentation.targetContext.packageName,android.Manifest.permission.CAMERA)
        lateinit var vm:LedgerViewModel
        compose.activityRule.scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
        compose.waitUntil(15000){vm.ready.value}
        val account=Account(id="camera-ui-bank",name="Synthetic camera bank")
        runBlocking {vm.db.ledger().put(account)}
        compose.waitUntil(10000){vm.accounts.value.any {it.id==account.id}}
        try {
            compose.runOnIdle {vm.requestedPage.value="Scan"}
            compose.onNodeWithTag("receipt-camera").assertIsDisplayed()
            val frame=compose.onNodeWithTag("receipt-camera").fetchSemanticsNode().boundsInRoot
            val shutter=compose.onNodeWithTag("receipt-shutter").assertIsDisplayed().assertWidthIsEqualTo(72.dp).fetchSemanticsNode().boundsInRoot
            assertTrue(shutter.bottom<=frame.bottom);assertTrue(shutter.top>=frame.top)
            assertTrue(shutter.left>=frame.left&&shutter.right<=frame.right)
            compose.onNodeWithContentDescription("Nyalakan senter").assertIsDisplayed()
            compose.runOnIdle {UiCopy.set(compose.activity,"en")}
            compose.onNodeWithContentDescription("Turn on flashlight").assertIsDisplayed()
            compose.onNodeWithContentDescription("Close camera").performClick()
            compose.onNodeWithTag("receipt-camera").assertDoesNotExist()
            compose.onNodeWithTag("ask-arq-fullscreen").assertIsDisplayed()
        } finally {runBlocking {vm.db.openHelper.writableDatabase.execSQL("DELETE FROM accounts WHERE id=?",arrayOf(account.id))}}
    }

    @Test fun backgroundNotificationsAndTransactionAmountsFollowSavedPreferences() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        compose.runOnIdle {
            UiCopy.set(context,"en")
            assertEquals("Ask arq. is working",context.arqText(R.string.aiux_task_title))
            assertEquals("Due today: Synthetic bill",context.arqText(R.string.aiux_due_today,"Synthetic bill"))
            UiCopy.set(context,"id")
            assertEquals("Ask arq. sedang memproses",context.arqText(R.string.aiux_task_title))
            assertEquals("Jatuh tempo hari ini: Synthetic bill",context.arqText(R.string.aiux_due_today,"Synthetic bill"))
            assertEquals("Tanggal cetak 5 · Jatuh tempo 20",UiCopy.text("Statement day 5 · Due day 20"))
            assertEquals("Cicilan 2/6",UiCopy.text("Payment 2/6"))
            assertEquals("Pokok Rp.50.000,00 + bunga Rp.1.000,00",UiCopy.text("Principal Rp.50.000,00 + interest Rp.1.000,00"))
            UiCopy.set(context,"en")
            assertEquals("Statement day 5 · Due day 20",UiCopy.text("Tanggal cetak 5 · Jatuh tempo 20"))
            assertEquals("Payment 2/6",UiCopy.text("Cicilan 2/6"))
            DisplayMoney.decimals=false
            compose.activity.setContent {LedgerTheme(true){EntryRow(Entry(amount=1234567,merchant="Synthetic decimal check"),emptyList()) {}}}
        }
        try {
            compose.onNodeWithText("−Rp.12.346").assertIsDisplayed()
            compose.runOnIdle {DisplayMoney.decimals=true}
            compose.onNodeWithText("−Rp.12.345,67").assertIsDisplayed()
        } finally {compose.runOnIdle {DisplayMoney.decimals=true}}
    }

    @Test fun newChatExplicitReopenAndConfigurationRecoveryKeepDistinctSemantics() {
        lateinit var vm:LedgerViewModel
        compose.activityRule.scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
        compose.waitUntil(15000){vm.ready.value}
        val account=Account(id="uiux-bank",name="Synthetic UI bank")
        runBlocking {vm.db.ledger().put(account)}
        compose.waitUntil(10000){vm.accounts.value.any {it.id==account.id}}
        compose.runOnIdle {vm.requestedPage.value="Assistant"}
        compose.waitUntil(10000){vm.aiChatActive.value}
        compose.onNodeWithTag("ask-arq-fullscreen").assertIsDisplayed()
        val original=vm.activeChatSessionId
        compose.runOnIdle {vm.aiChat.value=listOf(AiChatMessage("You","Synthetic session message"))}
        compose.runOnIdle {vm.aiTranscriptDraft.value="Synthetic unsent transcript"}
        compose.onNode(hasSetTextAction()).assertTextEquals("Synthetic unsent transcript")
        compose.activityRule.scenario.recreate()
        compose.activityRule.scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
        compose.waitUntil(10000){vm.aiChatActive.value}
        compose.onNodeWithText("Synthetic session message").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).assertTextEquals("Synthetic unsent transcript")
        assertEquals(original,vm.activeChatSessionId)
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("input keyevent 4").close()
        compose.waitUntil(10000){!vm.aiChatActive.value}
        compose.runOnIdle {vm.requestedPage.value="Assistant"}
        compose.waitUntil(10000){vm.aiChatActive.value&&vm.activeChatSessionId!=original}
        assertTrue(vm.aiChat.value.isEmpty());assertTrue(vm.aiSessions.value.any {it.id==original})
        compose.onNode(hasSetTextAction()).assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.EditableText,androidx.compose.ui.text.AnnotatedString("")))
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("input keyevent 4").close()
        compose.waitUntil(10000){!vm.aiChatActive.value}
        compose.runOnIdle {vm.requestedTransactionType.value="Expense"}
        compose.onNodeWithText("Jenis transaksi lain").assertIsDisplayed()
        compose.runOnIdle {UiCopy.set(compose.activity,"en")}
        compose.onNodeWithText("More transaction types").assertIsDisplayed()
        compose.onNodeWithText("Save transaction").performScrollTo().assertIsDisplayed()
        assertEquals("Account",UiCopy.original(R.string.ui_account_9a4a5c23))
        val before=runBlocking {vm.db.ledger().currentBills().size}
        compose.runOnIdle {
            compose.activity.setContent {LedgerTheme(true){AiNewBillReview(vm,AiProposal(action="bill_new",type="Once",merchant="Synthetic unknown due",amount="25000",account=account.id,category="Food & Dining",requestId="ui-unknown-due")) {}}}
        }
        compose.onNodeWithText("Choose").assertExists()
        compose.onNodeWithText("Apply").performScrollTo().performClick()
        compose.onNodeWithText("Choose a due date").assertExists()
        assertEquals(before,runBlocking {vm.db.ledger().currentBills().size})
    }
}
