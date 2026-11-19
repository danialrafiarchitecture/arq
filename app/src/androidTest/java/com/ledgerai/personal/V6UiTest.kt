package com.ledgerai.personal

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import java.io.File

/** Disposable synthetic ledger only. Never run against the primary package. */
class V6UiTest {
    private val compose=createAndroidComposeRule<MainActivity>()
    private lateinit var vm:LedgerViewModel
    private val setup=object:ExternalResource(){
        override fun before(){
            val context=InstrumentationRegistry.getInstrumentation().targetContext
            check(context.packageName=="com.ledgerai.personal.benchmark")
            context.getSharedPreferences("settings",0).edit().putBoolean("arqAgentV2Enabled",true).putBoolean("aiAutomaticInsights",false).putBoolean("lock",false).putBoolean("hidden",false).putString("language","en").commit()
        }
    }
    @get:Rule val rules:RuleChain=RuleChain.outerRule(setup).around(compose)

    private fun prepare(){
        compose.activityRule.scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
        compose.waitUntil(15000){vm.ready.value}
        if(vm.accounts.value.isEmpty()){compose.runOnIdle {vm.demo()};compose.waitUntil(15000){vm.accounts.value.isNotEmpty()&&vm.entries.value.isNotEmpty()}}
        compose.runOnIdle {UiCopy.set(compose.activity,"en");vm.hidden.value=false;vm.message.value=null}
    }
    private fun show(page:String,dark:Boolean=true){
        compose.activityRule.scenario.onActivity {activity->activity.setContent {key(page,dark){LedgerTheme(dark){LedgerApp(vm,page)}}}}
        compose.waitUntil(5000){compose.onAllNodesWithTag("v6-page-$page").fetchSemanticsNodes().isNotEmpty()}
        compose.waitForIdle()
    }
    private fun screenshot(name:String){
        compose.mainClock.advanceTimeBy(720);compose.waitForIdle()
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val folder=File(context.filesDir,"v6-ui").apply {mkdirs()}
        val roots=compose.onAllNodes(isRoot(),useUnmergedTree=true).fetchSemanticsNodes().joinToString {it.boundsInWindow.toString()}
        File(folder,"$name-metrics.txt").writeText("density=${context.resources.displayMetrics.density};height=${context.resources.displayMetrics.heightPixels};roots=$roots")
        // Capture the current Compose window, not the compositor's previous surface buffer.
        // Dialogs have a second root; choose the actual visible root rather than the zero-size host.
        val root=compose.onAllNodes(isDialog(),useUnmergedTree=true).fetchSemanticsNodes().lastOrNull {it.boundsInWindow.width>0&&it.boundsInWindow.height>0}?:compose.onAllNodes(isRoot(),useUnmergedTree=true).fetchSemanticsNodes().maxBy {it.boundsInWindow.width*it.boundsInWindow.height}
        compose.onNode(SemanticsMatcher("visible window root"){it.id==root.id},useUnmergedTree=true).captureToImage().asAndroidBitmap().let {bitmap->
            val themedRoots=setOf("Home","Insight","Plan","Accounts","Bills","Goals","Loans","Import","Features")
            val prefix=name.substringBefore('-');val route=name.substringAfter('-',"")
            if(route in themedRoots&&prefix in setOf("oled","light")){
                assertEquals("Captured theme must match the current route, not the previous surface",if(prefix=="oled")0x000000 else 0xFAF8F4,bitmap.getPixel(2,bitmap.height/2) and 0xFFFFFF)
            }
            File(folder,"$name.png").outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
        }
    }

    @Test fun rootNavigationUsesFourNativeDestinationsAndKeepsLedgerUnchanged(){
        prepare();val before=runBlocking {vm.db.ledger().currentEntries()}
        show("Home");compose.onNodeWithTag("v6-dock").assertExists();screenshot("wallet-oled")
        compose.onNodeWithContentDescription("Flow",useUnmergedTree=true).performClick();compose.waitUntil(5000){compose.onAllNodesWithText("Know your money flow.").fetchSemanticsNodes().isNotEmpty()};screenshot("flow-oled")
        compose.onNodeWithContentDescription("Plan",useUnmergedTree=true).performClick();compose.onNodeWithText("Room for your plans.").assertExists();screenshot("plan-oled")
        compose.onNodeWithContentDescription("Ask arq.",useUnmergedTree=true).performClick();compose.onNodeWithTag("ask-arq-fullscreen").assertExists();compose.waitUntil(10000){vm.activeChatSessionId.isNotBlank()};screenshot("ask-oled")
        compose.onNodeWithContentDescription("Wallet",useUnmergedTree=true).performClick();compose.onNodeWithTag("v6-wallet-stack").assertExists()
        compose.onNodeWithTag("v6-wallet-stack").performTouchInput {
            swipe(androidx.compose.ui.geometry.Offset(centerX,height*.8f),androidx.compose.ui.geometry.Offset(centerX,height*.35f),220)
        }
        compose.onNodeWithTag("v6-wallet-stack").assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription,"2/${vm.accounts.value.size+2}"))
        assertEquals(before,runBlocking {vm.db.ledger().currentEntries()})
    }

    @Test fun nativeRouteMatrixRendersLightAndOledWithoutFinancialWrites(){
        prepare();val before=runBlocking {vm.db.ledger().currentEntries()}
        val pages=listOf("Home","Insight","Plan","Transactions","Accounts","Monthly Budgets","Bills","Goals","Loans","Calendar","Import","Rules","Category list","Merchant rules","Cashback","Settings","Appearance","Privacy","Backup","Backup create","Backup restore","Export","Reminders","Budget method","Profile","About","Local AI","AI install","AI preferences","AI capabilities","AI benchmark","AI feedback","AI guide","Features")
        for(dark in listOf(true,false))for(page in pages){show(page,dark);compose.onRoot().assertExists();screenshot("${if(dark)"oled"else"light"}-${page.replace(' ','-')}")}
        assertEquals(before,runBlocking {vm.db.ledger().currentEntries()})
    }

    @Test fun walletAccountAndTransactionDetailNavigationUseRealIds(){
        prepare();show("Home")
        compose.onNodeWithTag("v6-wallet-stack").performClick();compose.onNodeWithText("All accounts").assertExists()
        compose.onNodeWithText("BCA",substring=false).performScrollTo().performClick();compose.onNodeWithText("Reconcile balance").assertExists();screenshot("account-detail-oled")
        val first=vm.entries.value.first {it.merchant=="Morning coffee"}
        compose.runOnIdle {vm.openEntry(first.id)};compose.waitForIdle();compose.onNodeWithText("Transaction details").assertExists();compose.onNodeWithText("Morning coffee").assertExists();screenshot("transaction-detail-oled")
        assertEquals(first,runBlocking {vm.db.ledger().entry(first.id)})
    }

    @Test fun amountPrivacyAndDecimalsChangePresentationOnly(){
        prepare();val before=runBlocking {vm.db.ledger().currentEntries()};show("Insight")
        compose.waitUntil(10000) { compose.onAllNodesWithContentDescription("Hide amounts").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Hide amounts").performClick();compose.waitForIdle()
        compose.onAllNodes(hasText("Rp",substring=true)).assertCountEquals(0)
        compose.onNodeWithContentDescription("Comparison chart; amounts hidden.").assertExists()
        val initial=DisplayMoney.decimals
        compose.onNodeWithContentDescription("Show decimals",useUnmergedTree=true).performClick();compose.runOnIdle {assertEquals(!initial,DisplayMoney.decimals)}
        assertEquals(before,runBlocking {vm.db.ledger().currentEntries()})
    }

    @Test fun fullScreenComposerKeepsAllTransactionTypesAndHasNoOverviewAmountControls(){
        prepare();val before=runBlocking {vm.db.ledger().currentEntries()}
        for(dark in listOf(true,false))for(type in listOf("Expense","Income","Refund","Transfer","Savings","Savings withdrawal","Loan payment","Borrow","Repay","Lend","Collect")){
            compose.activityRule.scenario.onActivity {activity->activity.setContent {key(type,dark){LedgerTheme(dark){TransactionDialog(vm,null,{},initialType=type)}}}}
            compose.waitForIdle();compose.onNodeWithText("Record transaction").assertExists();compose.onAllNodesWithContentDescription("Show decimals",useUnmergedTree=true).assertCountEquals(0);screenshot("${if(dark)"oled"else"light"}-composer-${type.replace(' ','-')}")
        }
        assertEquals(before,runBlocking {vm.db.ledger().currentEntries()})
    }

    @Test fun captureGroupsScrollWithoutRemovingAnyFinancialOperation(){
        prepare();val selected=mutableStateOf("Expense")
        render {Column {QuickTransactionComposer("12900",{},selected.value,{selected.value=it});androidx.compose.material3.Text(selected.value,Modifier.testTag("capture-selected-value"))}}
        val tags=listOf("Expense","Income","Transfer")
        tags.forEach {compose.onNodeWithTag("capture-type-$it").assertIsDisplayed()}
        val first=compose.onNodeWithTag("capture-type-Expense").fetchSemanticsNode().boundsInRoot
        val track=compose.onNodeWithTag("capture-types").fetchSemanticsNode().boundsInRoot
        assertTrue(first.width>track.width*.29f&&first.width<track.width*.35f)
        val groups=listOf("Expense" to listOf("Expense"),"Income" to listOf("Income"),"Transfer" to listOf("Transfer"),"Refund" to listOf("Refund"),"Savings" to listOf("Savings","Savings withdrawal"),"Loans" to listOf("Borrow","Repay","Loan payment"),"Receivables" to listOf("Lend","Collect"))
        groups.forEach {(group,types)->
            compose.onNodeWithTag("capture-type-$group").performScrollTo().performClick()
            types.forEach {type->
                if(types.size>1)compose.onAllNodesWithTag("capture-type-$type").onLast().performClick()
                compose.onNodeWithTag("capture-selected-value").assertTextEquals(type)
            }
        }
        // The component harness includes an assertion-only value. Do not present it as app UI.
    }

    @Test fun walletAttentionAndCompactNavigationUseRealBillsAndReferenceActions(){
        prepare();val before=runBlocking {vm.db.ledger().currentEntries()}
        for(dark in listOf(true,false)){
            show("Home",dark)
            compose.onNodeWithTag("wallet-attention-heading").performScrollTo()
            compose.onNodeWithText("Needs attention").assertExists()
            compose.onNodeWithTag("wallet-attention-records").performScrollTo()
            compose.onNodeWithText("Home internet").assertExists()
            compose.onNodeWithTag("wallet-all-tools").performScrollTo()
            // Scroll past the overlay dock, just as the final upward user swipe does.
            compose.onNode(hasScrollAction() and hasAnyDescendant(hasTestTag("wallet-all-tools"))).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.ScrollBy){it(0f,10000f)}
            compose.waitForIdle()
            compose.onNodeWithText("All your financial tools").assertIsDisplayed()
            assertTrue(compose.onNodeWithText("View all",substring=false).fetchSemanticsNode().boundsInRoot.bottom<compose.onNodeWithTag("v6-dock").fetchSemanticsNode().boundsInRoot.top)
            screenshot("${if(dark)"oled"else"light"}-wallet-attention")
            compose.onNodeWithText("View all",substring=false).performClick()
            compose.waitUntil(5000){compose.onAllNodesWithTag("v6-page-Features").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("v6-page-Features").assertExists()
            compose.activityRule.scenario.onActivity {it.onBackPressedDispatcher.onBackPressed()}
            compose.waitUntil(5000){compose.onAllNodesWithTag("v6-page-Home").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("wallet-all-transactions").performScrollTo().performClick()
            compose.waitUntil(5000){compose.onAllNodesWithTag("v6-page-Transactions").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("v6-page-Transactions").assertExists()
        }
        assertEquals(before,runBlocking {vm.db.ledger().currentEntries()})
    }

    @Test fun askStandaloneKeepsReferenceFooterAndUsesCancelableResponseDots(){
        prepare()
        compose.activityRule.scenario.onActivity {it.setContent {LedgerTheme(true){V6MotionPolicy {AskArq(vm,"Assistant") {}}}}}
        compose.waitUntil(10000){compose.onAllNodesWithTag("ask-footer-dock").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("ask-message-input").assertExists();compose.onNodeWithTag("v6-dock").assertExists()
        screenshot("ask-reference-footer")
        compose.runOnIdle {vm.aiWorking.value=true}
        compose.waitUntil(5000){compose.onAllNodesWithTag("ask-thinking-dots").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("ask-footer-dock").assertExists()
        compose.onAllNodesWithContentDescription(UiCopy.key(R.string.ui_stop_4c65829a)).assertCountEquals(1)
        screenshot("ask-response-dots")
        compose.runOnIdle {vm.aiWorking.value=false}
        var stopped=false;render {V6ThinkingIndicator {stopped=true}}
        compose.onNodeWithContentDescription(UiCopy.key(R.string.ui_stop_4c65829a)).performClick();assertTrue(stopped)
        render {LockScreen {}};screenshot("coolicons-unlock")
    }

    private fun render(dark:Boolean=true,content:@Composable ()->Unit){
        compose.activityRule.scenario.onActivity {activity->activity.setContent {LedgerTheme(dark){CompositionLocalProvider(LocalV6ReduceMotion provides true){androidx.compose.material3.Surface {content()}}}}};compose.waitForIdle()
    }

    @Test fun secondaryEditorsAndRealReviewStatesRenderBothThemesWithoutAutoWrites(){
        prepare();val before=runBlocking {vm.db.ledger().currentEntries()}
        val account=vm.accounts.value.first {it.type=="Bank"};val entry=vm.entries.value.first()
        val plan=InstallmentPlan(name="UI fixture plan",principal=12_000_000_00L,months=12,sourceAccount=account.id)
        val receipt=File(compose.activity.cacheDir,"v6-ui-receipt.png")
        android.graphics.Bitmap.createBitmap(240,320,android.graphics.Bitmap.Config.ARGB_8888).let {bitmap->bitmap.eraseColor(android.graphics.Color.WHITE);receipt.outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()}
        try{
            val states=linkedMapOf<String,@Composable ()->Unit>()
            states["new-account"]={AccountDialog(vm,{})}
            states["account-interest"]={V6AccountSettings(vm,account,false){}}
            states["account-credit"]={V6AccountSettings(vm,account.copy(type="Credit"),true){}}
            states["balance-reconciliation"]={ReconciliationSheet(vm,account){}}
            states["budget-allocation"]={BudgetDialog(vm,null,{})}
            states["new-goal"]={GoalDialog(vm,null,{})}
            states["new-bill"]={BillDialog(vm,{})}
            states["plan-editor"]={InstallmentDialog(vm,plan){}}
            states["loan-detail"]={V6LoanDetail(vm,plan,{},{},{},{})}
            states["credit-statement"]={V6CreditStatement(vm,account.id,java.time.LocalDate.now().toString(),{},{})}
            states["split-categories"]={V6SplitEditor("",entry.amount,vm.categories.value.filter {it.group=="Expense"},{},{})}
            states["transaction-review"]={V6TransactionReview(entry,vm.accounts.value,null,{},{})}
            states["duplicate-review"]={V6DuplicateReview(entry.copy(id=uid()),entry,vm.accounts.value,{},{},{})}
            states["receipt-photo-review"]={V6ReceiptPhotoReview(android.net.Uri.fromFile(receipt),{},{})}
            states["import-guide"]={V6ImportGuide {}}
            states["chat-drawer"]={V6ChatHistory(true,{},{},listOf(ChatSession(title="Synthetic session")),false,{},{_,done->done(true)})}
            states["onboarding"]={Onboarding({},{},{})}
            states["lock"]={LockScreen {}}
            states["loading"]={V6LedgerLoading()}
            for(dark in listOf(true,false))for((name,screen) in states){render(dark,screen);screenshot("${if(dark)"oled"else"light"}-state-$name")}
            assertEquals(before,runBlocking {vm.db.ledger().currentEntries()})
        }finally {receipt.delete()}
    }

    @Test fun manualReviewAndDuplicateReviewNeverCommitUntilConfirmed(){
        prepare();val before=runBlocking {vm.db.ledger().currentEntries()}
        val entry=Entry(account=vm.accounts.value.first {it.type=="Bank"}.id,amount=1_234_500,merchant="V6 review only fixture",category="Food & Dining")
        render {TransactionDialog(vm,entry,{},expectedOriginal=null)}
        compose.onNodeWithText("Review transaction").performClick();compose.onNodeWithText("Confirm & save").assertExists();screenshot("review-real-draft")
        assertEquals(before,runBlocking {vm.db.ledger().currentEntries()})
        compose.onNodeWithText("Adjust").performClick();compose.onNodeWithText("Record transaction").assertExists()
        val existing=before.first {it.type=="Expense"}
        render {TransactionDialog(vm,existing.copy(id=uid()),{},expectedOriginal=null)}
        compose.onNodeWithText("Review transaction").performClick();compose.onNodeWithText("Possible duplicate").assertExists();screenshot("duplicate-real-draft")
        assertEquals(before,runBlocking {vm.db.ledger().currentEntries()})
    }

    @Test fun reviewedNewDraftCommitsExactlyOnceInDisposableLedger(){
        prepare();val before=runBlocking {vm.db.ledger().currentEntries()}
        val entry=Entry(account=vm.accounts.value.first {it.type=="Bank"}.id,amount=1_234_500,merchant="V6 confirmed QA ${uid()}",category="Food & Dining")
        try{
            render {var open by remember {mutableStateOf(true)};if(open)TransactionDialog(vm,entry,{open=false},expectedOriginal=null)}
            compose.onNodeWithText("Review transaction").performClick()
            assertEquals(before,runBlocking {vm.db.ledger().currentEntries()})
            compose.onNodeWithText("Confirm & save").performTouchInput {doubleClick()}
            compose.waitUntil(10000){vm.entries.value.any {it.id==entry.id}}
            val rows=runBlocking {vm.db.ledger().currentEntries()}
            assertEquals(before.size+1,rows.size);assertEquals(1,rows.count {it.id==entry.id});assertEquals(entry.amount,rows.first {it.id==entry.id}.amount)
        }finally {runBlocking {vm.db.ledger().deleteEntry(entry.id,true)}}
        assertEquals(before,runBlocking {vm.db.ledger().currentEntries()})
    }

    @Test fun chartScrubAndBudgetHistoryNavigateWithoutChangingFinancialData(){
        prepare();val before=runBlocking {vm.db.ledger().currentEntries()};show("Insight")
        compose.waitUntil(10000){compose.onAllNodes(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription,java.time.LocalDate.now().toString())).fetchSemanticsNodes().isNotEmpty()}
        compose.onNode(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription,java.time.LocalDate.now().toString())).performTouchInput {swipeRight()}
        screenshot("flow-after-scrub")
        show("Monthly Budgets");compose.onNodeWithText("Allocation history").performScrollTo().performClick();compose.onNodeWithText("No allocation moves").assertExists();screenshot("allocation-history-native")
        assertEquals(before,runBlocking {vm.db.ledger().currentEntries()})
    }

    @Test fun walletStackAnimatesVerticallyKeepsTouchActiveAndHonorsReducedMotion(){
        prepare();val before=runBlocking {vm.db.ledger().currentEntries()}
        val index=mutableIntStateOf(0);val reduced=mutableStateOf(false);var clicked=-1
        compose.mainClock.autoAdvance=false
        try {
            render {
                CompositionLocalProvider(LocalV6ReduceMotion provides reduced.value){
                    V6WalletStack(3,index.intValue,{index.intValue=it},{androidx.compose.ui.graphics.Color(0xFFE8DCA9)},{"Card $it"}){card,modifier,interactive->
                        androidx.compose.material3.Surface(onClick={clicked=card},enabled=interactive,modifier=modifier){androidx.compose.material3.Text("Card $card")}
                    }
                }
            }
            compose.mainClock.advanceTimeBy(32);compose.waitForIdle()
            val restingTop=compose.onNodeWithTag("v6-wallet-current").fetchSemanticsNode().boundsInRoot.top
            compose.runOnIdle {index.intValue=1}
            compose.mainClock.advanceTimeBy(160);compose.waitForIdle()
            assertEquals(1,index.intValue)
            val enteringTop=compose.onNodeWithTag("v6-wallet-current").fetchSemanticsNode().boundsInRoot.top
            assertTrue("Incoming card must enter vertically",enteringTop>restingTop)
            compose.onNodeWithTag("v6-wallet-current").performTouchInput {click(bottomCenter-androidx.compose.ui.geometry.Offset(0f,16f))}
            assertEquals("The visible card remains actionable during its animation",1,clicked)
            compose.mainClock.advanceTimeBy(720);compose.waitForIdle()
            assertEquals(restingTop,compose.onNodeWithTag("v6-wallet-current").fetchSemanticsNode().boundsInRoot.top,1f)
            compose.runOnIdle {reduced.value=true;index.intValue=0}
            compose.mainClock.advanceTimeBy(32);compose.waitForIdle()
            assertEquals(restingTop,compose.onNodeWithTag("v6-wallet-current").fetchSemanticsNode().boundsInRoot.top,1f)
            compose.mainClock.autoAdvance=true
            compose.onNodeWithTag("v6-wallet-stack").performTouchInput {
                swipe(androidx.compose.ui.geometry.Offset(centerX,height*.8f),androidx.compose.ui.geometry.Offset(centerX,height*.35f),220)
            }
            assertEquals("A real upward swipe selects the next card",1,index.intValue)
            assertEquals(before,runBlocking {vm.db.ledger().currentEntries()})
        }finally {compose.mainClock.autoAdvance=true}
    }

    @Test fun summaryAmountsUseSurfaceInkInsteadOfWhiteOnStrawInOled(){
        prepare()
        for(dark in listOf(true,false))for(tone in listOf(V6SummaryTone.Straw,V6SummaryTone.Charcoal)){
            render(dark){GradientSummaryCard("Summary",false,{},tone){V6MoneyText("Rp1.234");Caption("Small description");V6DetailLine("Label","Value")}}
            compose.onNodeWithText("Rp1.234").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult){action->
                val results=mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                assertTrue(action(results));assertEquals(1,results.size)
                assertEquals(if(tone==V6SummaryTone.Straw)BrightCardInk else androidx.compose.ui.graphics.Color(0xFFF5F1E5),results.single().layoutInput.style.color)
            }
        }
    }

    @Test fun brightCardsAcrossScreensKeepEveryRenderedTextDarkInBothThemes(){
        prepare();val before=runBlocking {vm.db.ledger().currentEntries()}
        val bright=SemanticsMatcher.expectValue(V6BrightSurfaceKey,true)
        val text=SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) and hasAnyAncestor(bright)
        for(dark in listOf(true,false))for(screen in listOf("Wallet","Plan","Accounts","Budgets","Onboarding","Legacy hero","Summary")){
            render(dark){key(screen,dark){
                if(screen=="Onboarding")Onboarding({},{},{})
                else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){
                    when(screen){
                        "Wallet"->V6Wallet(vm,{},{},{},{},{})
                        "Plan"->V6Plan(vm,{},{})
                        "Accounts"->V6Accounts(vm,{},{},{})
                        "Budgets"->BudgetScreen(vm,{})
                        "Legacy hero"->Box(Modifier.height(240.dp)){val accounts by vm.accounts.collectAsState();val entries by vm.entries.collectAsState();val metrics by vm.homeMetrics.collectAsState();CompactHero(0,accounts,entries,metrics.balances,emptyMap(),false,"Budget status",{},{},{},{})}
                        else->GradientSummaryCard("Summary",false,{},V6SummaryTone.Straw){V6MoneyText("Rp1.234");Caption("Small description");V6DetailLine("Label","Value")}
                    }
                }
            }}
            compose.waitUntil(10000){compose.onAllNodes(text,useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()}
            val nodes=compose.onAllNodes(text,useUnmergedTree=true)
            repeat(nodes.fetchSemanticsNodes().size){index->nodes[index].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult){action->
                val results=mutableListOf<androidx.compose.ui.text.TextLayoutResult>();assertTrue(action(results))
                results.forEach {result->val ink=result.layoutInput.style.color
                    assertNotEquals("$screen text color must resolve",androidx.compose.ui.graphics.Color.Unspecified,ink)
                    assertTrue("$screen has bright text on a bright card: ${result.layoutInput.text}",ink.luminance()<.12f)
                }
            }}
        }
        assertEquals(before,runBlocking {vm.db.ledger().currentEntries()})
    }
}
