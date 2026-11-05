package com.ledgerai.personal

import androidx.compose.ui.test.*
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
