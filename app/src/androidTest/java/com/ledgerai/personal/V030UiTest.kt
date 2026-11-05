package com.ledgerai.personal

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import android.graphics.Bitmap
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class V030UiTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private fun capture(name:String) {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot().also {bitmap->
            File(context.getExternalFilesDir(null),"030-$name.png").outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()
        }
    }
    @Test fun dockChatManualEntryAndBothThemesRemainUsable() {
        val vm=ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(20000){vm.ready.value&&vm.accounts.value.isNotEmpty()}
        compose.runOnIdle {vm.setting("hidden",false)}
        fun app(dark:Boolean,page:String="Home") {
            compose.runOnUiThread {androidx.core.view.WindowCompat.getInsetsController(compose.activity.window,compose.activity.window.decorView).isAppearanceLightStatusBars=!dark;androidx.core.view.WindowCompat.getInsetsController(compose.activity.window,compose.activity.window.decorView).isAppearanceLightNavigationBars=!dark;compose.activity.setContent {LedgerTheme(dark){LedgerApp(vm,page)}}}
            compose.waitForIdle()
        }
        app(true);compose.onNodeWithText("TOTAL BALANCE").assertExists()
        compose.onAllNodesWithText("Quick Actions").assertCountEquals(0);capture("home-dark")
        compose.onNodeWithContentDescription("Ask arq.").performClick()
        compose.onNodeWithText("Ask about your money…").assertExists();capture("ask-dark")
        compose.onNodeWithContentDescription("Close Ask arq.").performClick()
        compose.onAllNodesWithText("Transactions").onLast().performClick()
        compose.onNodeWithContentDescription("Add transaction").assertExists()
        compose.onNodeWithContentDescription("Search transactions").assertExists();capture("transactions-dark")
        listOf("Home","Transactions","Monthly Budgets","Insight","Loans","Home").forEach {page->val start=android.os.SystemClock.uptimeMillis();compose.runOnIdle {vm.requestedPage.value=page};compose.waitForIdle();println("ARQ_NAVIGATION $page ${android.os.SystemClock.uptimeMillis()-start}ms")}
        val before=vm.entries.value.size;val merchant="QA arq review ${System.nanoTime()}"
        val account=vm.accounts.value.first {it.type!="Credit"}
        compose.runOnUiThread {compose.activity.setContent {LedgerTheme(true){AiTransactionReview(vm,AiProposal("transaction",amount="25500",merchant=merchant,account=account.id,category="Food & Dining"),{})}}}
        compose.waitForIdle();compose.onNodeWithText("Apply").performScrollTo().assertExists();capture("review-dark")
        assertEquals(before,vm.entries.value.size)
        compose.onNodeWithText("Remember merchant category").performScrollTo();compose.onNode(isToggleable()).performClick();compose.onNodeWithText("Apply").performScrollTo().performClick();compose.waitUntil(10000){vm.entries.value.any {it.merchant==merchant}&&vm.rules.value.any {it.contains==merchant}};assertEquals(2550000L,vm.entries.value.first {it.merchant==merchant}.amount)
        app(false);compose.onNodeWithText("TOTAL BALANCE").assertExists();capture("home-light")
        compose.onNodeWithContentDescription("Ask arq.").performClick();compose.onNodeWithText("Ask about your money…").assertExists();capture("ask-light")
        compose.onNodeWithContentDescription("Close Ask arq.").performClick()
        compose.runOnUiThread {compose.activity.setContent {LedgerTheme(true){Column(Modifier.verticalScroll(rememberScrollState())){ReportsScreen(vm)}}}}
        compose.waitForIdle();compose.onNodeWithText("CASH FLOW").assertExists();capture("insight-dark")
    }
}
