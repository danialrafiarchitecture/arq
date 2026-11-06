package com.ledgerai.personal

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import java.io.File
import kotlinx.coroutines.runBlocking

/** Device-only: prove a mounted fallback card upgrades to actual AI after enabling analysis. */
class OnePatchInsightUiTest {
    private val compose=createAndroidComposeRule<MainActivity>()
    private val setup=object:ExternalResource() {
        override fun before() {
            val context=InstrumentationRegistry.getInstrumentation().targetContext
            check(context.packageName=="com.ledgerai.personal.benchmark")
            context.getSharedPreferences("settings",0).edit().putBoolean("arqAgentV2Enabled",true).putBoolean("aiAutomaticInsights",false).putBoolean("lock",false).putString("language","id").commit()
        }
        override fun after() {InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("settings",0).edit().putBoolean("aiAutomaticInsights",false).commit()}
    }
    @get:Rule val rules:RuleChain=RuleChain.outerRule(setup).around(compose)

    @Test fun enablingAnalysisUpgradesExistingCardWithoutNavigation() {
        lateinit var vm:LedgerViewModel
        compose.activityRule.scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
        compose.waitUntil(15000){vm.ready.value}
        assertTrue("Use the verified on-device QA model",vm.ai.installed())
        assertTrue("Device must be cool for this foreground test",AiBenchmark.thermal(compose.activity)<2)
        assertTrue("The host Activity must be foreground",vm.aiForeground.value)
        assertFalse("Chat must not suppress automatic cards in this test",vm.aiChatActive.value)
        val bank=Account(id="qa-insight-card-bank",name="Synthetic insight bank",opening=1000000000)
        val expense=Entry(id="qa-insight-card-rent",account=bank.id,amount=145000000,merchant="Sewa Studio",category="Home & Utilities")
        runBlocking {vm.db.ledger().put(bank);vm.db.ledger().put(expense)}
        compose.waitUntil(10000){vm.entries.value.any {it.id==expense.id}}
        try {
        compose.runOnIdle {
            vm.aiOverviewText.clear()
            compose.activity.setContent {LedgerTheme(true){Column(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp)){ContextInsight(vm,"Transactions") {}}}}
        }
        compose.onNodeWithText("Ringkasan catatan").assertIsDisplayed()
        compose.runOnIdle {vm.prefs.edit().putBoolean("aiAutomaticInsights",true).apply()}
        compose.waitUntil(45000) {
            var generated=false
            compose.runOnIdle {generated=vm.aiOverviewText.isNotEmpty()}
            generated
        }
        compose.onNodeWithText("arq. insight").assertIsDisplayed()
        compose.runOnIdle {assertTrue(vm.aiOverviewText.values.all {it.isNotBlank()&&!it.startsWith("Aktivitas periode")} )}
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        File(context.getExternalFilesDir(null),"qa-onepatch-insight-card.png").outputStream().use {stream->compose.onRoot().captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG,100,stream)}
        compose.runOnIdle {vm.prefs.edit().putBoolean("aiAutomaticInsights",false).apply()}
        } finally {
            val diagnostic=com.google.gson.Gson().toJson(mapOf("foreground" to vm.aiForeground.value,"chatActive" to vm.aiChatActive.value,"busy" to vm.ai.busy.value,"modelStatus" to vm.ai.status.value,"installed" to vm.ai.installed(),"automatic" to vm.prefs.getBoolean("aiAutomaticInsights",true),"insights" to vm.prefs.getBoolean("aiInsights",true),"thermal" to AiBenchmark.thermal(compose.activity),"cacheSize" to vm.aiOverviewText.size,"timings" to vm.ai.requestTimings()))
            File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null),"qa-onepatch-insight-ui-state.json").writeText(diagnostic)
            compose.runOnIdle {vm.prefs.edit().putBoolean("aiAutomaticInsights",false).apply()}
            runBlocking {
                vm.ai.release()
                vm.db.ledger().removeEntryPermanently(expense.id)
                vm.db.openHelper.writableDatabase.execSQL("DELETE FROM accounts WHERE id=?",arrayOf(bank.id))
            }
        }
    }
}
