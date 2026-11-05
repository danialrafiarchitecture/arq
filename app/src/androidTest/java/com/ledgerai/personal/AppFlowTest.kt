package com.ledgerai.personal

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import android.graphics.Bitmap
import java.io.File
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppFlowTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private fun vm()=androidx.lifecycle.ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
    private fun screenshot(name:String) {
        compose.waitForIdle();Thread.sleep(600)
        val device=InstrumentationRegistry.getInstrumentation().uiAutomation
        val file=File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null),"021-$name.png")
        device.takeScreenshot().also {bitmap->file.outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()}
    }
    private fun tab(name:String)=compose.onAllNodesWithText(name).onLast().performClick()
    private fun moreTool(name:String){tab("More");if(name in listOf("Calendar","Import","Rules"))compose.onNodeWithText("View all tools →").performScrollTo().performClick();compose.onNodeWithText(name).performScrollTo().performClick()}
    @Test fun goalRoutingAndCameraSheet() {
        compose.waitUntil(20_000){compose.onAllNodesWithText("TOTAL BALANCE").fetchSemanticsNodes().isNotEmpty() || compose.onAllNodesWithText("Explore with sample data").fetchSemanticsNodes().isNotEmpty()}
        if(compose.onAllNodesWithText("Explore with sample data").fetchSemanticsNodes().isNotEmpty())compose.onNodeWithText("Explore with sample data").performClick()
        compose.waitUntil(20_000){compose.onAllNodesWithText("TOTAL BALANCE").fetchSemanticsNodes().isNotEmpty()}
        val suffix=System.currentTimeMillis().toString()
        val savings=Account(id="qa-savings-$suffix",name="QA savings $suffix",type="Savings")
        compose.runOnIdle{vm().save(savings)}
        compose.waitUntil(10_000){vm().accounts.value.any {it.id==savings.id}}
        val goal=Goal(id="qa-goal-$suffix",name="QA goal $suffix",target=1_000_000,account=savings.id)
        compose.runOnIdle{vm().save(goal)}
        compose.waitUntil(10_000){vm().goals.value.any {it.id==goal.id}}
        compose.onNodeWithContentDescription("Add transaction").performClick()
        compose.onNodeWithText("Savings").performScrollTo().performClick()
        compose.onNodeWithText("Amount · IDR").performTextInput("123456")
        compose.onNodeWithText("Goal").performScrollTo().performClick()
        compose.onAllNodesWithText(goal.name).onLast().performScrollTo().performClick()
        try {compose.waitUntil(5000){compose.onAllNodesWithText("To ${savings.name}").fetchSemanticsNodes().isNotEmpty()}}catch(e:Exception){screenshot("goal-choice-failure");throw AssertionError(compose.onRoot().printToString(),e)}
        compose.onNodeWithText("Merchant or description").performScrollTo().performTextInput("QA goal deposit $suffix")
        compose.onNodeWithText("Save transaction").performScrollTo().performClick()
        try {compose.waitUntil(10_000){vm().entries.value.any {it.goalId==goal.id}}} catch(e:Exception){screenshot("goal-save-failure");throw AssertionError("Goal save failed: ${vm().message.value}; ${compose.onRoot().printToString()}",e)}
        compose.runOnIdle{val entry=vm().entries.value.first {it.goalId==goal.id};assertEquals(savings.id,entry.destination);assertEquals(12345600,Finance.goalSaved(goal,vm().entries.value))}
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("pm grant com.ledgerai.personal android.permission.CAMERA").close()
        compose.waitUntil(10_000){vm().message.value==null}
        compose.onNodeWithText("Scan").performScrollTo().performClick()
        compose.onNodeWithText("Scan receipt").assertExists();compose.onNodeWithText("Gallery").performScrollTo().assertExists()
        screenshot("camera")
        compose.onNodeWithContentDescription("Capture receipt").performClick()
        compose.waitUntil(15_000){compose.onAllNodesWithText("Scan receipt").fetchSemanticsNodes().isEmpty()}
        compose.onNodeWithText("A faster way to enter").assertExists()
    }
    @Test fun feedbackFlowsAndAppearance() {
        compose.waitUntil(20_000){compose.onAllNodesWithText("Explore with sample data").fetchSemanticsNodes().isNotEmpty()||compose.onAllNodesWithText("TOTAL BALANCE").fetchSemanticsNodes().isNotEmpty()}
        if(compose.onAllNodesWithText("Explore with sample data").fetchSemanticsNodes().isNotEmpty())compose.onNodeWithText("Explore with sample data").performClick()
        compose.waitUntil(20_000){compose.onAllNodesWithText("TOTAL BALANCE").fetchSemanticsNodes().isNotEmpty()}
        compose.runOnIdle{assertTrue(vm().hidden.value);vm().appearance("Dark")}
        screenshot("home-hidden");compose.onNodeWithContentDescription("Toggle balances").performClick();compose.runOnIdle {assertFalse(vm().hidden.value)};screenshot("home-dark")
        compose.onNodeWithContentDescription("Add transaction").performClick()
        compose.onNodeWithText("Amount · IDR").performTextInput("65000")
        val merchant="QA notes lunch ${System.currentTimeMillis()}"
        compose.onNodeWithText("Merchant or description").performScrollTo().performTextInput(merchant)
        compose.onNodeWithText("Date").performScrollTo().performClick();compose.onNodeWithText("Choose date").assertExists();screenshot("date-picker");compose.onNodeWithText("Choose date").performClick()
        compose.onNodeWithText("Save transaction").performScrollTo().performClick()
        compose.waitUntil(10_000){compose.onAllNodesWithText("Save transaction").fetchSemanticsNodes().isEmpty()}
        tab("Transactions");screenshot("transactions");compose.onNodeWithContentDescription("Search transactions").performClick()
        compose.onNodeWithText("Popular searches").assertExists();compose.onNode(hasSetTextAction()).performTextInput(merchant);screenshot("search-keyboard");compose.onNode(hasSetTextAction()).performImeAction()
        compose.onNode(hasText(merchant) and !hasSetTextAction()).performScrollTo().performClick();compose.onNodeWithText("Transaction details").assertExists();compose.onNodeWithContentDescription("Close").performClick();compose.onNodeWithContentDescription("Back from search").performClick()
        moreTool("Monthly Budgets");screenshot("budgets")
        tab("Insight");compose.onNodeWithText("CASH FLOW").assertExists();screenshot("insight-overview")
        compose.onNode(hasText("Spending") and hasClickAction()).performClick();compose.onNodeWithText("TOTAL SPENDING").assertExists();compose.onNodeWithText("CASH FLOW").assertDoesNotExist();screenshot("insight-spending")
        compose.onNode(hasText("Income") and hasClickAction()).performClick();compose.onNodeWithText("TOTAL INCOME").assertExists();screenshot("insight-income")
        moreTool("Calendar");compose.onNodeWithText(merchant).performScrollTo().performClick();compose.onNodeWithText("Transaction details").assertExists();compose.onNodeWithContentDescription("Close").performClick()
        val billName="QA service ${System.currentTimeMillis()}"
        compose.runOnIdle {vm().save(Bill(name=billName,plan="Basic",amount=99000,account=vm().accounts.value.first {it.type!="Credit"}.id,due=LocalDate.now().toString()))}
        compose.waitUntil(10_000){compose.onAllNodesWithText(billName).fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText(billName).performScrollTo().performClick();compose.onNodeWithText("Edit bill").assertExists();compose.onNodeWithText("Subscription / plan").performTextReplacement("Premium");compose.onNodeWithText("Save bill").performScrollTo().performClick()
        compose.waitUntil(10_000){compose.onAllNodesWithText("Edit bill").fetchSemanticsNodes().isEmpty()}
        moreTool("Bills");compose.onAllNodesWithText("Premium").onLast().assertExists();screenshot("bills")
        moreTool("Accounts");compose.runOnUiThread{compose.activity.onBackPressedDispatcher.onBackPressed()};compose.onNodeWithText("Your money toolkit.").assertExists();screenshot("more")
        moreTool("Assistant");compose.onNodeWithText("Describe a transaction").performTextInput("Spent 42k on coffee ${System.currentTimeMillis()}");compose.onNodeWithText("Review transaction").performScrollTo().performClick();compose.onNodeWithText("Confirm & save").performScrollTo().performClick()
        compose.waitUntil(10_000){vm().naturalDraft.value.isEmpty()}
        tab("Home");compose.runOnIdle{vm().appearance("Light")};screenshot("home-light")
        compose.activityRule.scenario.recreate();compose.waitUntil(10_000){compose.onAllNodesWithText("TOTAL BALANCE").fetchSemanticsNodes().isNotEmpty()};compose.runOnIdle{assertTrue(vm().hidden.value)}
    }
}
