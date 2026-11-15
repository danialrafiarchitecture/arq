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
class V0311UiTest {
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
        compose.activityRule.scenario.onActivity {it.setContent {key(identity){LedgerTheme(dark){CompositionLocalProvider(LocalV6ReduceMotion provides false){Surface(Modifier.fillMaxSize(),content=body)}}}}}
        compose.waitForIdle()
    }
    private fun show(page:String,dark:Boolean=true){render(dark){LedgerApp(vm,page)};compose.waitUntil(5000){compose.onAllNodesWithTag("v6-page-$page").fetchSemanticsNodes().isNotEmpty()}}
    private fun shot(name:String){
        compose.mainClock.advanceTimeBy(720);compose.waitForIdle()
        val roots=compose.onAllNodes(isRoot(),useUnmergedTree=true).fetchSemanticsNodes()
        val root=compose.onAllNodes(isDialog(),useUnmergedTree=true).fetchSemanticsNodes().lastOrNull {it.boundsInWindow.width>0&&it.boundsInWindow.height>0}?:roots.maxWith(compareBy({it.boundsInWindow.width*it.boundsInWindow.height},{it.id}))
        val bitmap=compose.onNode(SemanticsMatcher("visible root"){it.id==root.id},useUnmergedTree=true).captureToImage().asAndroidBitmap()
        val folder=File(compose.activity.filesDir,"v0311-ui").apply {mkdirs()}
        File(folder,"$name.png").outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
    }

    @Test fun walletHeaderCalendarAndPlanUseTheRequestedHierarchy(){
        ready();val before=runBlocking {vm.db.ledger().currentEntries()};show("Home")
        val hide=compose.onNodeWithContentDescription("Hide amounts").fetchSemanticsNode().boundsInRoot
        val decimals=compose.onNodeWithContentDescription("Show decimals").fetchSemanticsNode().boundsInRoot
        val settings=compose.onNodeWithContentDescription("Settings").fetchSemanticsNode().boundsInRoot
        assertTrue(hide.left<decimals.left&&decimals.left<settings.left)
        assertTrue(kotlin.math.abs(hide.center.y-settings.center.y)<2f);assertTrue(kotlin.math.abs(decimals.center.y-settings.center.y)<2f)
        shot("wallet-header")
        show("Calendar");compose.onAllNodesWithText("Bills this month",substring=false).assertCountEquals(0);compose.onAllNodesWithText("M",substring=false).assertCountEquals(1);compose.onAllNodesWithText("T",substring=false).assertCountEquals(2);shot("calendar")
        show("Plan");compose.onNodeWithTag("plan-all-tools").performScrollTo()
        compose.onNode(hasScrollAction() and hasAnyDescendant(hasTestTag("plan-all-tools"))).performSemanticsAction(SemanticsActions.ScrollBy){it(0f,10000f)}
        compose.onNodeWithText("All your financial tools",substring=false).assertIsDisplayed();shot("plan-tools")
        compose.onNodeWithText("View all",substring=false).performClick()
        compose.waitUntil(5000){compose.onAllNodesWithTag("v6-page-Features").fetchSemanticsNodes().isNotEmpty()}
        assertEquals(before,runBlocking {vm.db.ledger().currentEntries()})
    }
    @Test fun settingsEveryPageAndAdvancedLeafRendersBothThemesWithoutWrites(){
        ready();val before=runBlocking {vm.db.ledger().currentEntries()}
        for(dark in listOf(true,false))for(item in V6Preferences.pages){
            show(item.route,dark)
            compose.onNodeWithText(item.title,substring=false).assertExists()
            shot("${if(dark)"dark"else"light"}-${item.route.replace(' ','-')}")
        }
        assertEquals(before,runBlocking {vm.db.ledger().currentEntries()})
    }
    @Test fun settingsSearchFindsAdvancedParametersAndInvalidSaveIsRejected(){
        ready();val before=vm.prefs.getInt("aiTopK",64);show("Settings")
        compose.onNodeWithContentDescription("Search settings").performTextInput("top p")
        compose.onNodeWithText("Advanced settings",substring=false).performClick()
        compose.waitUntil(5000){compose.onAllNodesWithTag("v6-page-AI advanced").fetchSemanticsNodes().isNotEmpty()}
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("101")
        compose.onNodeWithText("Save settings",substring=false).performScrollTo().performClick()
        compose.onNodeWithText("Check the model parameter ranges.",substring=false).assertExists()
        assertEquals(before,vm.prefs.getInt("aiTopK",64));shot("advanced-validation")
    }
    @Test fun cameraControlsAreInsetFromBothScreenEnds(){
        ready();var captured=false
        render {Box(Modifier.fillMaxSize().background(Color(0xFF555950))){V6ScannerChrome(true,false,"",false,{}, {}, {},{captured=true},.5f)}}
        val bounds=compose.onRoot().fetchSemanticsNode().boundsInRoot
        val top=compose.onNodeWithTag("scanner-toolbar").fetchSemanticsNode().boundsInRoot
        val shutter=compose.onNodeWithTag("receipt-shutter").fetchSemanticsNode().boundsInRoot
        assertTrue(top.center.y>bounds.height*.10f);assertTrue(top.center.y<bounds.height*.25f)
        assertTrue(shutter.center.y>bounds.height*.65f);assertTrue(shutter.bottom<bounds.height*.90f)
        shot("scanner-ergonomics");compose.onNodeWithTag("receipt-shutter").performClick();assertTrue(captured)
    }
    @Test fun rootTransitionCanBeInterruptedAndKeepsOneSharedDock(){
        ready();val before=runBlocking {vm.db.ledger().currentEntries()};show("Home")
        compose.mainClock.autoAdvance=false
        try {
            compose.onNodeWithContentDescription("Flow",useUnmergedTree=true).performClick();compose.mainClock.advanceTimeBy(60)
            compose.onNodeWithContentDescription("Plan",useUnmergedTree=true).performClick();compose.mainClock.advanceTimeBy(360)
            compose.onNodeWithTag("v6-page-Plan").assertExists();compose.onAllNodesWithTag("v6-dock").assertCountEquals(1)
            compose.onNodeWithContentDescription("Ask arq.",useUnmergedTree=true).performClick();compose.mainClock.advanceTimeBy(360)
            compose.onNodeWithTag("ask-arq-fullscreen").assertExists();compose.onAllNodesWithTag("v6-dock").assertCountEquals(1)
            compose.onNodeWithContentDescription("Wallet",useUnmergedTree=true).performClick();compose.mainClock.advanceTimeBy(360)
            compose.onNodeWithTag("v6-page-Home").assertExists();compose.onAllNodesWithTag("ask-arq-fullscreen").assertCountEquals(0)
        }finally {compose.mainClock.autoAdvance=true}
        assertEquals(before,runBlocking {vm.db.ledger().currentEntries()})
    }
    @Test fun recentChatsEditSelectDeleteAndAnimatedExitUseTheRealRepository(){
        ready();val before=runBlocking {vm.db.ledger().currentEntries()}
        val ids=List(3){uid()};val repository=SqlChatSessions(compose.activity,vm.db)
        runBlocking {ids.forEachIndexed {i,id->repository.save(id,listOf(AiChatMessage("You","QA recent conversation ${i+1}"),AiChatMessage("arq.","Synthetic response")))}}
        try {
            render {LedgerApp(vm,"Assistant")}
            compose.waitUntil(10000){vm.activeChatSessionId.isNotBlank()}
            compose.onNodeWithContentDescription(UiCopy.key(R.string.ui_chat_history_4eb5e2b6)).performClick()
            compose.onNodeWithTag("chat-history-panel").assertExists();shot("history-default")
            compose.onNodeWithText("Edit",substring=false).performClick()
            compose.onNodeWithTag("chat-session-${ids[0]}").performClick();compose.onNodeWithTag("chat-session-${ids[1]}").performClick()
            compose.onNodeWithTag("chat-session-${ids[0]}").assertIsSelected();shot("history-selected")
            val action=compose.onNodeWithText("Delete chats (2)",substring=false)
            action.assertIsDisplayed()
            val fullScreen=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()!!
            val actionBounds=action.fetchSemanticsNode().boundsInWindow
            val clearance=32f*compose.activity.resources.displayMetrics.density
            assertTrue("Delete must clear the physical display bottom",actionBounds.bottom<fullScreen.height-clearance)
            File(compose.activity.filesDir,"v0311-ui/history-safe-footer-fullscreen.png").outputStream().use {fullScreen.compress(Bitmap.CompressFormat.PNG,100,it)}
            fullScreen.recycle()
            action.performClick()
            compose.waitUntil(10000){vm.aiSessions.value.none {it.id in ids.take(2)}}
            val retained=runBlocking {repository.load()};assertTrue(retained.any {it.id==ids[2]});assertFalse(retained.any {it.id in ids.take(2)})
            compose.mainClock.autoAdvance=false
            compose.onNodeWithContentDescription("Close",substring=false).performClick();compose.mainClock.advanceTimeBy(80)
            compose.onNodeWithTag("chat-history-panel").assertExists()
            compose.mainClock.advanceTimeBy(300);compose.onAllNodesWithTag("chat-history-panel").assertCountEquals(0)
        }finally {compose.mainClock.autoAdvance=true;runBlocking {repository.delete(ids.toSet())}}
        assertEquals(before,runBlocking {vm.db.ledger().currentEntries()})
    }
    @Test fun settingsTouchIsBoundedAndKeepsNativeNavigation(){
        ready();show("Settings")
        compose.mainClock.autoAdvance=false
        try {
            compose.onNodeWithText("Profile",substring=false).performTouchInput {down(center)}
            compose.mainClock.advanceTimeBy(100);shot("settings-pressed")
            compose.onNodeWithText("Profile",substring=false).performTouchInput {up()}
            compose.mainClock.advanceTimeBy(400)
            compose.onNodeWithTag("v6-page-Profile").assertExists()
        }finally {compose.mainClock.autoAdvance=true}
    }

}
