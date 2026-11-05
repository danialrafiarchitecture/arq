package com.ledgerai.personal

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class V027VisibilityTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()

    @Test fun oneVisibilitySettingControlsAllFiveMoneyMenus() {
        val vm=ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(20000){vm.ready.value}
        compose.runOnIdle {vm.setting("hidden",true)}
        fun screen(content:@androidx.compose.runtime.Composable ()->Unit) {
            compose.runOnUiThread {compose.activity.setContent {LedgerTheme(true){Column(Modifier.verticalScroll(rememberScrollState())){content()}}}}
            compose.waitForIdle()
        }

        screen {AccountsScreen(vm,{})}
        compose.onNodeWithText("NET WORTH").assertExists()
        compose.onNodeWithContentDescription("Show amounts").performClick()
        compose.waitUntil(5000){!vm.hidden.value}

        screen {BudgetScreen(vm,{})}
        compose.onNodeWithText("BUDGET OVERVIEW").assertExists()
        compose.onNodeWithContentDescription("Hide amounts").performClick()
        compose.waitUntil(5000){vm.hidden.value}

        screen {BillsScreen(vm,{})}
        compose.onNodeWithText("THIS MONTH'S BILLS").assertExists()
        compose.onNodeWithContentDescription("Show amounts").performClick()
        compose.waitUntil(5000){!vm.hidden.value}

        screen {DebtScreen(vm,{})}
        compose.onNodeWithText("LOAN OVERVIEW").assertExists()
        compose.onNodeWithContentDescription("Hide amounts").performClick()
        compose.waitUntil(5000){vm.hidden.value}

        compose.runOnUiThread {compose.activity.setContent {LedgerTheme(true){LedgerScreen(vm,{}, {}, {})}}}
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Search transactions").assertExists()
        compose.onNodeWithContentDescription("Show amounts").performClick()
        assertFalse(vm.hidden.value)
        compose.onNodeWithContentDescription("Hide amounts").assertExists()
    }
}
