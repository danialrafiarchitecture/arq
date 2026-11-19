package com.ledgerai.personal

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import java.io.File

/** New consistency corrections: only the disposable benchmark ledger, never a physical primary app. */
class V6ConsistencyTest {
    private val compose=createAndroidComposeRule<MainActivity>()
    private lateinit var vm:LedgerViewModel
    private var generation=0
    private val setup=object:ExternalResource(){override fun before(){
        val c=InstrumentationRegistry.getInstrumentation().targetContext
        check(c.packageName=="com.ledgerai.personal.benchmark")
        c.getSharedPreferences("settings",0).edit().putBoolean("lock",false).putBoolean("arqAgentV2Enabled",true).putBoolean("aiAutomaticInsights",false).putString("language","en").commit()
    }}
    @get:Rule val rules:RuleChain=RuleChain.outerRule(setup).around(compose)
    private fun ready(){
        compose.activityRule.scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
        compose.waitUntil(15000){vm.ready.value}
        if(vm.accounts.value.isEmpty()){compose.runOnIdle {vm.demo()};compose.waitUntil(15000){vm.accounts.value.isNotEmpty()&&vm.bills.value.isNotEmpty()}}
        compose.runOnIdle {UiCopy.set(compose.activity,"en");vm.hidden.value=false;vm.message.value=null}
    }
    private fun render(dark:Boolean=true,body:@Composable ()->Unit){
        val identity=++generation
        compose.activityRule.scenario.onActivity {it.setContent {key(identity){LedgerTheme(dark){CompositionLocalProvider(LocalV6ReduceMotion provides true){Surface(Modifier.fillMaxSize(),content=body)}}}}}
        compose.waitForIdle()
    }
    private fun show(page:String,dark:Boolean=true){render(dark){LedgerApp(vm,page)};compose.waitUntil(5000){compose.onAllNodesWithTag("v6-page-$page").fetchSemanticsNodes().isNotEmpty()}}
    private fun shot(name:String){
        compose.mainClock.advanceTimeBy(720);compose.waitForIdle()
        val roots=compose.onAllNodes(isRoot(),useUnmergedTree=true).fetchSemanticsNodes()
        val root=compose.onAllNodes(isDialog(),useUnmergedTree=true).fetchSemanticsNodes().lastOrNull {it.boundsInWindow.width>0&&it.boundsInWindow.height>0}?:roots.maxWith(compareBy({it.boundsInWindow.width*it.boundsInWindow.height},{it.id}))
        val bitmap=compose.onNode(SemanticsMatcher("visible root"){it.id==root.id},useUnmergedTree=true).captureToImage().asAndroidBitmap()
        val folder=File(compose.activity.filesDir,"v031-consistency").apply {mkdirs()}
        File(folder,"$name.png").outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
    }
    @Test fun fullCaptureHasAlignedEditableAmountAndDesignedAccountSelection(){
        ready();val before=runBlocking {vm.db.ledger().currentEntries()}
        for(dark in listOf(true,false)){
            render(dark){TransactionDialog(vm,null,{},initialType="Expense")}
            compose.onNodeWithTag("transaction-amount-input").performClick().performTextInput("12345")
            shot("${if(dark)"dark"else"light"}-capture-focused")
            compose.activityRule.scenario.onActivity {androidx.core.view.WindowInsetsControllerCompat(it.window,it.window.decorView).hide(androidx.core.view.WindowInsetsCompat.Type.ime())}
            compose.onNodeWithText("BCA",substring=false).performScrollTo().performClick()
            compose.onNodeWithTag("v6-option-list").assertExists();shot("${if(dark)"dark"else"light"}-account-picker")
            compose.onAllNodesWithText("GoPay",substring=false).onLast().performClick()
            compose.onNodeWithText("GoPay",substring=false).assertExists()
        }
        assertEquals(before,runBlocking {vm.db.ledger().currentEntries()})
    }
    @Test fun settingsUsesOneTitleCompactSearchAndSharedSwitches(){
        ready();val decimals=DisplayMoney.decimals
        try {for(dark in listOf(true,false)){
            show("Settings",dark);compose.onAllNodesWithText("Settings",substring=false).assertCountEquals(1)
            compose.onAllNodesWithText("Room for your preferences.").assertCountEquals(0)
            shot("${if(dark)"dark"else"light"}-settings")
            compose.onNodeWithTag("v6-settings-list").performTouchInput {swipeUp()}
            shot("${if(dark)"dark"else"light"}-settings-scrolled")
            compose.onNodeWithContentDescription("Search settings").performTextInput("Appearance")
            compose.onAllNodesWithText("Profile",substring=false).assertCountEquals(0)
            show("Appearance",dark)
            compose.onNodeWithText("Dark",substring=false).assertExists()
            compose.onAllNodes(hasText("OLED",substring=true)).assertCountEquals(0)
            compose.onAllNodes(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.Role,androidx.compose.ui.semantics.Role.Switch)).assertCountEquals(2)
            shot("${if(dark)"dark"else"light"}-appearance")
            show("Profile",dark);compose.onNodeWithText("Save name").assertExists();shot("${if(dark)"dark"else"light"}-profile")
            show("Local AI",dark);shot("${if(dark)"dark"else"light"}-ai-settings")
        }}finally {DisplayMoney.decimals=decimals}
    }
    @Test fun transactionSearchOpensFromCompactActionAndHasOneBack(){
        ready();val before=runBlocking {vm.db.ledger().currentEntries()}
        show("Transactions")
        val add=compose.onNodeWithContentDescription(UiCopy.key(R.string.ui_add_transaction_86dd29fb)).fetchSemanticsNode().boundsInRoot
        val decimals=compose.onNodeWithContentDescription("Show decimals").fetchSemanticsNode().boundsInRoot
        assertTrue(kotlin.math.abs(add.center.y-decimals.center.y)<add.height/2)
        shot("dark-transactions")
        compose.onNodeWithContentDescription("Search transactions").performClick()
        compose.waitUntil(5000){compose.onAllNodesWithTag("v6-page-Search").fetchSemanticsNodes().isNotEmpty()}
        compose.onAllNodesWithContentDescription("Back",substring=false).assertCountEquals(1)
        compose.onNodeWithContentDescription("Search transactions").performTextInput("coffee")
        compose.onNodeWithText("Morning coffee",substring=false).assertExists();shot("dark-search")
        assertEquals(before,runBlocking {vm.db.ledger().currentEntries()})
    }
    @Test fun fullInsightLivesInsideFlowSummaryAndIsAbsentFromOtherMenus(){
        ready()
        for(tab in listOf("Overview","Income","Spending")){
            compose.runOnIdle {vm.insightTab.value=tab};show("Insight")
            compose.waitUntil(10000){compose.onAllNodesWithTag("flow-highlight-card").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("flow-highlight-card").assert(hasAnyDescendant(hasText("Record summary")))
            compose.onAllNodesWithText("Record summary",substring=false).assertCountEquals(1)
            shot("flow-${tab.lowercase()}")
        }
        for(page in listOf("Plan","Accounts","Goals","Monthly Budgets","Bills","Loans")){
            show(page);compose.onAllNodesWithText("arq. insight",substring=false).assertCountEquals(0);compose.onAllNodesWithText("Record summary",substring=false).assertCountEquals(0)
        }
    }
    @Test fun walletPreviewFitsAndOpensFlow(){
        ready();show("Home")
        repeat(vm.accounts.value.size+1){
            compose.onNodeWithTag("v6-wallet-stack").performTouchInput {swipe(androidx.compose.ui.geometry.Offset(centerX,height*.8f),androidx.compose.ui.geometry.Offset(centerX,height*.35f),220)}
            compose.mainClock.advanceTimeBy(720);compose.waitForIdle()
        }
        val layouts=mutableListOf<TextLayoutResult>()
        val preview = hasText("accounts for",substring=true) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
        compose.waitUntil(10000) { compose.onAllNodes(preview,useUnmergedTree=true).fetchSemanticsNodes().size == 1 }
        compose.onNode(preview,useUnmergedTree=true).performSemanticsAction(SemanticsActions.GetTextLayoutResult){it(layouts)}
        assertFalse(layouts.single().hasVisualOverflow);shot("wallet-insight-preview")
        compose.onNodeWithTag("v6-wallet-stack").performClick()
        compose.waitUntil(5000){compose.onAllNodesWithTag("v6-page-Insight").fetchSemanticsNodes().isNotEmpty()}
    }
    @Test fun scannerActionsStayInsideSafeViewport(){
        ready();var captured=false
        render {Box(Modifier.fillMaxSize().background(Color(0xFF50564E))){V6ScannerChrome(true,false,"",false,{}, {}, {},{captured=true},.5f)}}
        val toolbar=compose.onNodeWithTag("scanner-toolbar").fetchSemanticsNode().boundsInRoot
        val finder=compose.onNodeWithTag("scanner-viewfinder").fetchSemanticsNode().boundsInRoot
        val actions=compose.onNodeWithTag("scanner-actions").fetchSemanticsNode().boundsInRoot
        assertTrue(toolbar.bottom<finder.top);assertTrue(finder.bottom<actions.top)
        shot("scanner-layout")
        compose.onNodeWithTag("receipt-shutter").performClick();assertTrue(captured)
    }
}
