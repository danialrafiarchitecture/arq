package com.ledgerai.personal

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import android.graphics.Bitmap
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlinx.coroutines.runBlocking

class V024UiTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private fun shot(name:String) {
        compose.waitForIdle();Thread.sleep(350);val i=InstrumentationRegistry.getInstrumentation();val image=i.uiAutomation.takeScreenshot()
        File(i.targetContext.getExternalFilesDir(null),"024-$name.png").outputStream().use {image.compress(Bitmap.CompressFormat.PNG,100,it)};image.recycle()
    }
    @Test fun categoryRenameMergeAndFixedHeroPages() {
        val vm=ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(20000){vm.ready.value}
        var done=false
        fun act(action:(()->Unit)->Unit){done=false;compose.runOnIdle {vm.message.value=null;action {done=true}};compose.waitUntil(15000){done}}
        val suffix=System.currentTimeMillis();val name="QA Category $suffix";val renamed="QA Renamed $suffix"
        act {vm.saveCategory(null,name,"Expense",icon="Pets",done=it)}
        compose.waitUntil(10000){vm.categories.value.any {it.name==name && it.icon=="Pets"}}
        val bank=vm.accounts.value.first {it.type!="Credit"}
        val entry=Entry(account=bank.id,merchant="Category QA $suffix",category=name,amount=Money.parse("1.000,56"))
        act {vm.save(entry,onDone=it)}
        val rule=Rule(contains="Category QA $suffix",category=name);act {vm.save(rule,it)}
        act {vm.saveCategory(Category(name),renamed,"Expense",done=it)}
        compose.waitUntil(10000){vm.entries.value.any {it.id==entry.id && it.category==renamed} && vm.rules.value.any {it.id==rule.id && it.category==renamed}}
        assertEquals(renamed,Taxonomy.canonical(name))
        val replacement=vm.categories.value.first {it.group=="Expense" && it.name!=renamed}.name
        act {vm.deleteCategory(Category(renamed),replacement,it)}
        compose.waitUntil(10000){vm.entries.value.any {it.id==entry.id && it.category==replacement} && vm.categoryRecords.value.any {it.name==renamed && it.archived}}
        assertEquals(replacement,Taxonomy.canonical(name));assertEquals(Money.parse("1.000,56"),vm.entries.value.first {it.id==entry.id}.amount)
        assertTrue(runBlocking {Backup.snapshot(vm)}.categories.any {it.name==renamed && it.archived})
        compose.runOnIdle {vm.remove(rule);vm.appearance("Dark");vm.hidden.value=false}
        compose.onAllNodesWithText("Home").onLast().performClick()
        compose.onNodeWithTag("home-hero").performScrollToIndex(0)
        compose.onNodeWithText("Quick Actions").assertIsDisplayed()
        shot("home-balance")
        compose.onNodeWithTag("home-hero").performScrollToIndex(1)
        compose.waitForIdle();shot("home-analysis")
        compose.onNodeWithText("Quick Actions").assertIsDisplayed()
        compose.onNodeWithText("EXPENSE ANALYSIS").assertIsDisplayed()
        compose.onNodeWithTag("home-hero").performScrollToIndex(2)
        compose.waitForIdle();shot("home-accounts")
        compose.onNodeWithText("Quick Actions").assertIsDisplayed()
        compose.onNodeWithText("ACCOUNT ACTIVITY").assertIsDisplayed()
        compose.onAllNodesWithText("More").onLast().performClick()
        compose.onNodeWithText("View all tools →").performScrollTo().performClick()
        compose.onNodeWithText("Rules").performScrollTo().performClick()
        compose.onNodeWithText("Rules & categories").assertExists();shot("categories")
        compose.onNodeWithText("Personal").performScrollTo().assertExists()
        compose.onNodeWithText("Pets").performScrollTo().assertExists()
        compose.onAllNodesWithText("Add").onLast().performScrollTo().performClick()
        compose.onNodeWithContentDescription("Pets category icon").performScrollTo().performClick();shot("icon-picker")
        compose.onNodeWithContentDescription("Close").performClick()
        compose.onAllNodesWithText("Insight").onLast().performClick()
        compose.runOnIdle {vm.insightTab.value="Spending"}
        compose.onNodeWithText("TOTAL SPENDING").performScrollTo();shot("spending-summary")
        compose.onNodeWithText("Spending trend").performScrollTo();shot("spending-trend")
        compose.runOnIdle {vm.insightTab.value="Income"}
        compose.onNodeWithText("Income trend").performScrollTo();shot("income-trend")
    }
}
