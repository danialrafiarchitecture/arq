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

/** Physical screen coordinates include dialog origin, navigation and a visible software keyboard. */
@androidx.test.filters.SdkSuppress(minSdkVersion=30)
class V0311cInsetTest {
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
    private fun safeBounds(node:SemanticsNodeInteraction,label:String){
        compose.waitForIdle()
        android.os.SystemClock.sleep(300) // Wait for the native compositor, not only Compose semantics.
        val bounds=node.assertIsDisplayed().fetchSemanticsNode().boundsInWindow
        val view=android.view.inspector.WindowInspector.getGlobalWindowViews().last {it.isAttachedToWindow&&it.isShown}
        val origin=IntArray(2);view.getLocationOnScreen(origin)
        val visible=android.graphics.Rect();view.getWindowVisibleDisplayFrame(visible)
        val screen=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()!!
        val folder=File(compose.activity.filesDir,"v0311c-ui").apply {mkdirs()}
        File(folder,"$label.png").outputStream().use {screen.compress(Bitmap.CompressFormat.PNG,100,it)}
        screen.recycle()
        assertTrue("$label must have positive visible height",bounds.height>0)
        assertTrue("$label top must stay inside the visible window",bounds.top+origin[1]>=visible.top-3)
        val gap=24*compose.activity.resources.displayMetrics.density
        assertTrue("$label physical bottom=${bounds.bottom+origin[1]} must clear visible bottom=${visible.bottom} by24dp",bounds.bottom+origin[1]<=visible.bottom-gap+3)
    }
    private fun safeAction(label:String)=safeBounds(compose.onNode(hasText(label,substring=false) and hasClickAction() and !hasSetTextAction()),label.replace(' ','-'))
    private fun imeVisible()=android.view.inspector.WindowInspector.getGlobalWindowViews().any {
        androidx.core.view.ViewCompat.getRootWindowInsets(it)?.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime())==true
    }
    private fun expectKeyboard(){compose.waitUntil(7000){imeVisible()};android.os.SystemClock.sleep(450);compose.waitForIdle()}
    private fun hideKeyboard(){
        compose.activityRule.scenario.onActivity {android.view.inspector.WindowInspector.getGlobalWindowViews().forEach {view->view.windowInsetsController?.hide(android.view.WindowInsets.Type.ime())}}
        compose.waitUntil(7000){!imeVisible()};android.os.SystemClock.sleep(450);compose.waitForIdle()
    }
    @Test fun feedbackNotesKeepBothFieldsAndSavingReachableWithKeyboard(){
        ready()
        val now=System.currentTimeMillis()
        val record=AiFeedbackRecord(id=uid(),createdAt=now,updatedAt=now,input="Synthetic question",
            response="Synthetic answer",draft=null,context=emptyList(),trace=null)
        val note=(1..14).joinToString("\n") { "Feedback line $it" }
        for(dark in listOf(true,false)){
            render(dark){AiFeedbackButtons(vm,record)}
            if(vm.aiFeedback.value.ratings[record.id]==null){
                compose.onNodeWithTag("ai-feedback-down-${record.id}").performClick()
            }
            compose.waitUntil(7000){compose.onAllNodesWithText("Notes",substring=false).fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithText("Notes",substring=false).performClick()
            compose.waitUntil(5000){compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size==2}
            val first=compose.onAllNodes(hasSetTextAction())[0]
            first.performScrollTo().performClick()
            expectKeyboard()
            first.performTextReplacement(note)
            safeBounds(first,if(dark)"feedback-first-dark" else "feedback-first-light")
            val second=compose.onAllNodes(hasSetTextAction())[1]
            second.performScrollTo().performClick().performTextReplacement("Expected answer")
            safeBounds(second,if(dark)"feedback-last-dark" else "feedback-last-light")
            val save=compose.onNode(hasText("Save notes",substring=false) and hasClickAction())
            save.performScrollTo()
            safeBounds(save,if(dark)"feedback-save-dark" else "feedback-save-light")
            save.performClick()
            compose.waitUntil(10000){compose.onAllNodesWithText("Feedback notes",substring=false).fetchSemanticsNodes().isEmpty()}
            val saved=runBlocking {AiFeedbackLog.record(compose.activity,record.id)}
            assertEquals(note,saved?.note)
            assertEquals("Expected answer",saved?.expectedAnswer)
        }
    }
    @Test fun optionSearchAndChatKeepTheirInputsAboveKeyboard(){
        ready()
        render {V6OptionPicker("Account",(1..30).map {"Account $it"},"Account 1",{it},{},{})}
        val options=compose.onNodeWithContentDescription("Search options")
        options.performClick().performTextInput("Account 30")
        expectKeyboard()
        // The top input can move upward as the modal resizes, but remains inside its window.
        safeBounds(options,"picker-search-keyboard")
        compose.onNodeWithTag("v6-option-list").performScrollToNode(hasText("Account 30",substring=false))
        safeAction("Account 30")
        hideKeyboard()
        render {LedgerApp(vm,"Assistant")}
        val composer=compose.onNodeWithTag("ask-message-input")
        composer.performClick().performTextInput("A long draft ".repeat(12))
        expectKeyboard()
        safeBounds(composer,"ask-composer-keyboard")
        hideKeyboard()
        composer.assertTextContains("A long draft ".repeat(12),substring=true)
    }
    @Test fun realLedgerFormsKeepFirstAndLastInputsReachable(){
        ready()
        val bank=vm.accounts.value.first {it.type=="Bank"}
        val forms:List<Triple<String,String,@Composable ()->Unit>> = listOf(
            Triple("account","Create account",{AccountDialog(vm,{})}),
            Triple("budget","Save",{BudgetDialog(vm,null,{})}),
            Triple("bill","Save bill",{BillDialog(vm,{})}),
            Triple("goal","Save",{GoalDialog(vm,null,{})}),
            Triple("installment","Review & adjust monthly amounts",{
                InstallmentDialog(vm,InstallmentPlan(name="Synthetic plan",principal=30000,sourceAccount=bank.id),{})
            })
        )
        for((name,action,screen) in forms){
            render(body=screen)
            val fields=compose.onAllNodes(hasSetTextAction())
            val count=fields.fetchSemanticsNodes().size
            assertTrue("$name has editable fields",count>0)
            fields[0].performScrollTo().performClick()
            expectKeyboard()
            safeBounds(fields[0],"$name-first-keyboard")
            if(count>1)fields[count-1].performScrollTo().performClick()
            safeBounds(fields[count-1],"$name-last-keyboard")
            val save=compose.onNode(hasText(action,substring=false) and hasClickAction())
            // A pinned action is already visible; an in-flow action remains reachable by scroll.
            if(!save.isDisplayed())save.performScrollTo()
            safeBounds(save,"$name-action-keyboard")
            hideKeyboard()
        }
    }
    @Test fun recordedActionsClearNavigation(){
        ready();val entry=vm.entries.value.first();var done=false
        render {val accounts by vm.accounts.collectAsState();V6Recorded(entry,accounts,false,{done=true}, {})}
        safeAction("Done");safeAction("View transaction")
        compose.onNodeWithText("Done",substring=false).performClick();assertTrue(done)
    }
    @Test fun transactionDetailsClearNavigation(){
        ready();val entry=vm.entries.value.first();var back=false
        render {V6TransactionDetail(vm,entry,{}, {back=true})}
        safeAction("Back to transactions");safeAction("Adjust transaction")
        compose.onNodeWithText("Back to transactions",substring=false).performClick();assertTrue(back)
    }
    @Test fun searchAndSettingsBarsClearNavigationAndKeyboard(){
        ready();val before=runBlocking {vm.db.ledger().currentEntries()}
        show("Search");compose.onNodeWithContentDescription("Search transactions").performClick().performTextInput("coffee");expectKeyboard()
        safeBounds(compose.onNodeWithTag("transaction-search-bar"),"search-keyboard")
        compose.onNodeWithContentDescription("Search transactions").performImeAction();hideKeyboard()
        safeBounds(compose.onNodeWithTag("transaction-search-bar"),"search-hidden-keyboard")
        show("Transactions");safeBounds(compose.onNodeWithTag("transaction-search-launcher"),"transactions-search")
        show("Settings");safeBounds(compose.onNodeWithTag("settings-search-bar"),"settings-search")
        assertEquals(before,runBlocking {vm.db.ledger().currentEntries()})
    }
    @Test fun fullScreenEditorsKeepActionsAboveKeyboardAndNavigation(){
        ready();val before=runBlocking {vm.db.ledger().currentEntries()}
        render {TransactionDialog(vm,null,{},initialType="Expense")}
        compose.onNodeWithTag("transaction-amount-input").performClick().performTextInput("12345");expectKeyboard()
        safeAction("Review transaction")
        hideKeyboard();render {val categories by vm.categories.collectAsState();V6SplitEditor("",10000,categories,{}, {})}
        safeAction("Apply split")
        hideKeyboard()
        render {var value by remember {mutableStateOf("")};Form("Reconcile",{},fullScreen=true){repeat(10){Text("Account line $it")};Field("Note",value,{value=it});SaveButton("Confirm") {}}}
        compose.onNode(hasSetTextAction()).performScrollTo().performClick().performTextInput("Owned synthetic note");expectKeyboard()
        compose.onNodeWithText("Confirm",substring=false).performScrollTo();safeAction("Confirm");hideKeyboard()
        assertEquals(before,runBlocking {vm.db.ledger().currentEntries()})
    }
    @Test fun modalReviewAndLongOptionListClearNavigation(){
        ready();var continued=false;var selected=""
        render {Form("Review",{}){repeat(12){Text("Review line $it")};SaveButton("Continue"){continued=true}}}
        compose.onNodeWithText("Continue",substring=false).performScrollTo();safeAction("Continue")
        compose.onNodeWithText("Continue",substring=false).performClick();assertTrue(continued)
        render {V6OptionPicker("Account",(1..30).map {"Account $it"},"Account 1",{it},{selected=it},{})}
        compose.onNodeWithTag("v6-option-list").performScrollToNode(hasText("Account 30",substring=false))
        safeAction("Account 30");compose.onNodeWithText("Account 30",substring=false).performClick();assertEquals("Account 30",selected)
    }
    @Test fun footerTransitionsFadeBeforeTheScrollBoundaryInBothThemes(){
        ready()
        listOf(true,false).forEach {dark->
            render(dark){V6FullForm("Footer transition",{},footer={SaveButton("Continue") {}}){Box(Modifier.fillMaxWidth().height(1600.dp).background(MaterialTheme.colorScheme.onBackground))}}
            safeBounds(compose.onNode(hasText("Continue") and hasClickAction()),if(dark)"gradient-dark"else"gradient-light")
            val bounds=compose.onNodeWithTag("v6-form-scroll").fetchSemanticsNode().boundsInWindow
            val view=android.view.inspector.WindowInspector.getGlobalWindowViews().last {it.isAttachedToWindow&&it.isShown}
            val origin=IntArray(2);view.getLocationOnScreen(origin)
            val bitmap=InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()!!
            val density=compose.activity.resources.displayMetrics.density
            val x=(bounds.center.x+origin[0]).toInt()
            val background=android.graphics.Color.red(bitmap.getPixel(3,(bounds.center.y+origin[1]).toInt()))
            val contrast=listOf(50,30,15,2).map {offset->
                kotlin.math.abs(android.graphics.Color.red(bitmap.getPixel(x,(bounds.bottom+origin[1]-offset*density).toInt()))-background)
            }
            bitmap.recycle()
            assertTrue("Footer must fade gradually before clipping: $contrast",contrast.zipWithNext().all {(a,b)->a>b+5}&&contrast.last()<25)
        }
    }
    @Test fun notificationsClearNavigationAndTheDock(){
        ready();show("Home");compose.runOnIdle {vm.message.value="Safe notification"}
        compose.waitUntil(5000){compose.onAllNodesWithText("Safe notification").fetchSemanticsNodes().isNotEmpty()}
        safeBounds(compose.onNodeWithTag("v6-snackbar"),"notification")
        val notice=compose.onNodeWithTag("v6-snackbar").fetchSemanticsNode().boundsInWindow
        val dock=compose.onNodeWithTag("v6-dock").fetchSemanticsNode().boundsInWindow
        assertTrue("Notification must stay above the dock",notice.bottom<=dock.top)
    }
    @Test fun rootDockAndAskComposerShareTheSafeBottomBoundary(){
        ready();show("Home");safeBounds(compose.onNodeWithTag("v6-dock"),"wallet-dock")
        compose.onNodeWithContentDescription("Ask arq.",useUnmergedTree=true).performClick()
        safeBounds(compose.onNodeWithTag("v6-dock"),"ask-dock")
        compose.onAllNodesWithTag("v6-dock").assertCountEquals(1)
    }
}
