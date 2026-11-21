package com.ledgerai.personal

import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain

class Release2FlowUiTest {
    private val compose=createAndroidComposeRule<MainActivity>()
    private val setup=object: ExternalResource(){
        override fun before() {
            val context=InstrumentationRegistry.getInstrumentation().targetContext
            check(context.packageName=="com.ledgerai.personal.benchmark")
            context.getSharedPreferences("settings",0).edit().putBoolean("lock",false)
                .putBoolean("aiAutomaticInsights",false).putString("language","en").commit()
        }
    }
    @get:Rule val rule:RuleChain=RuleChain.outerRule(setup).around(compose)

    @Test fun reportHasAnExplicitPrivacyChoiceAndDoesNotReplaceSearch() {
        lateinit var vm:LedgerViewModel
        compose.activityRule.scenario.onActivity { vm=ViewModelProvider(it)[LedgerViewModel::class.java] }
        compose.waitUntil(15000){vm.ready.value}
        if (vm.accounts.value.isEmpty()) {
            compose.runOnIdle { vm.demo() }
            compose.waitUntil(15000){vm.accounts.value.isNotEmpty()}
        }
        compose.activityRule.scenario.onActivity { activity ->
            UiCopy.set(activity,"en")
            vm.hidden.value=true
            activity.setContent { LedgerTheme(true) { LedgerApp(vm,"Insight") } }
        }
        compose.waitUntil(12000){compose.onAllNodesWithTag("flow-export-pdf").fetchSemanticsNodes().isNotEmpty()}
        val export=compose.onNodeWithTag("flow-export-pdf")
        val search=compose.onNodeWithContentDescription("Search transactions")
        assertTrue(export.fetchSemanticsNode().boundsInRoot.right <= search.fetchSemanticsNode().boundsInRoot.left+1)
        export.performClick()
        compose.onNodeWithText("Full Report").assertIsDisplayed()
        compose.onNodeWithText("Redacted Report").assertIsDisplayed()
        compose.onNodeWithText("Screen amounts are hidden. Full Report will still include private amounts.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Close").performClick()
        search.performClick()
        compose.waitUntil(6000){compose.onAllNodesWithTag("v6-page-Search").fetchSemanticsNodes().isNotEmpty()}
    }

    @Test fun flowFinancialDetailsAndReportingAssumptionsWorkWithoutMojibakeOrLedgerWrites() {
        lateinit var vm:LedgerViewModel
        compose.activityRule.scenario.onActivity { vm=ViewModelProvider(it)[LedgerViewModel::class.java] }
        compose.waitUntil(15000){vm.ready.value}
        if (vm.accounts.value.isEmpty()) {
            compose.runOnIdle { vm.demo() }
            compose.waitUntil(15000){vm.accounts.value.isNotEmpty()}
        }
        val beforeEntries = runBlocking { vm.db.ledger().currentEntries() }
        val savedPrefs = vm.reportPreferences.value
        try {
            compose.activityRule.scenario.onActivity { activity ->
                UiCopy.set(activity,"en")
                vm.hidden.value=true
                vm.insightTab.value="Overview"
                activity.setContent { LedgerTheme(true) { LedgerApp(vm,"Insight") } }
            }
            compose.waitUntil(12000){compose.onAllNodesWithTag("flow-financial-details").fetchSemanticsNodes().isNotEmpty()}
            val detailsCard = compose.onNodeWithTag("flow-financial-details")
            detailsCard.performScrollTo()
            compose.onNodeWithText("Financial details").performClick()
            compose.waitUntil(6000){compose.onAllNodesWithText("Liquid balance").fetchSemanticsNodes().isNotEmpty()}
            compose.onAllNodes(hasText("â€", substring = true)).assertCountEquals(0)
            compose.onAllNodes(hasText("Rp", substring = true)).assertCountEquals(0)

            compose.onNodeWithText("Report assumptions & targets").performScrollTo().performClick()
            compose.waitUntil(6000){compose.onAllNodesWithText("Reporting assumptions").fetchSemanticsNodes().isNotEmpty()}
            compose.onAllNodesWithText("Essential").onFirst().performScrollTo().performClick()
            compose.onNodeWithText("Save reporting assumptions").performClick()
            compose.waitUntil(6000){compose.onAllNodesWithText("Reporting assumptions").fetchSemanticsNodes().isEmpty()}
            assertTrue(vm.reportPreferences.value.essential.isNotEmpty())
            assertEquals(beforeEntries, runBlocking { vm.db.ledger().currentEntries() })
        } finally {
            compose.runOnIdle { vm.saveReportPreferences(savedPrefs) }
        }
    }
}
