package com.ledgerai.personal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Build
import android.view.WindowManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.google.gson.Gson
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import java.io.ByteArrayOutputStream
import java.io.File

/** Explicitly consented physical QA only; all financial records and media are synthetic. */
class V6PhoneWidgetTest {
    private val compose=createAndroidComposeRule<QuickAskActivity>()
    private lateinit var vm:LedgerViewModel
    private val rows=mutableListOf<Map<String,Any?>>()
    private val setup=object:ExternalResource(){override fun before(){
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        check(context.packageName=="com.ledgerai.personal.benchmark")
        check(InstrumentationRegistry.getArguments().getString("arq_user_consented")=="true")
        check(Build.HARDWARE !in setOf("ranchu","goldfish"))
        context.getSharedPreferences("settings",0).edit().putBoolean("lock",true).putString("language","id")
            .putBoolean("arqAgentV2Enabled",true).putBoolean("aiAutomaticInsights",false).commit()
    }}
    @get:Rule(order=0) val rules:RuleChain=RuleChain.outerRule(setup).around(compose)
    private fun ready(){
        compose.activityRule.scenario.onActivity {activity->vm=ViewModelProvider(activity)[LedgerViewModel::class.java];activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)}
        compose.waitUntil(15000){vm.ready.value&&compose.onAllNodesWithTag("ask-chat-scroll").fetchSemanticsNodes().isNotEmpty()}
        if(vm.accounts.value.isEmpty()){compose.runOnIdle {vm.demo()};compose.waitUntil(10000){vm.accounts.value.any {it.name=="GoPay"}}}
        assertTrue(vm.quickAskOnly);assertTrue(vm.ai.installed())
        compose.onAllNodesWithTag("v6-dock").assertCountEquals(0)
    }
    private fun ask(text:String):AiChatMessage {
        assertTrue("Stop at severe heat rather than stress the phone",AiBenchmark.thermal(compose.activity)<3)
        val before=vm.aiChat.value.size;val start=android.os.SystemClock.elapsedRealtime()
        compose.onNodeWithTag("ask-message-input").performTextReplacement(text)
        compose.onNodeWithContentDescription(UiCopy.key(R.string.ui_send_11c7a905)).performClick()
        compose.waitUntil(115000){!vm.aiWorking.value&&vm.aiChat.value.size>before&&vm.aiChat.value.last().role=="arq."}
        val row=vm.aiChat.value.last()
        rows+=mapOf("input" to text,"result" to row,"elapsedMs" to android.os.SystemClock.elapsedRealtime()-start,"timings" to vm.ai.requestTimings(),"tools" to vm.ai.lastToolNames)
        assertTrue("Real inference must run",vm.ai.requestTimings().isNotEmpty())
        return row
    }
    private fun finish(){
        vm.cancelAiRequest();runBlocking {vm.ai.release()}
        compose.activityRule.scenario.onActivity {it.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)}
        File(compose.activity.getExternalFilesDir(null),"qa-v6-widget-model.json").writeText(Gson().toJson(rows))
    }
    @Test fun realModelChatFollowupReviewedSaveAndRecallStayInsideWidget(){
        ready();val before=runBlocking {vm.db.ledger().currentEntries()};var savedId=""
        try {
            val first=requireNotNull(ask("Barusan makan pasta di Kedai Kenanga 58.750 pake GoPay, catetin dong.").proposal)
            assertEquals("transaction",first.action);assertEquals("Expense",first.type)
            assertEquals(Money.parse("58750"),Money.parse(first.amount));assertTrue(first.merchant.contains("Kenanga",true))
            assertEquals("GoPay",AiSkills.account(first.account,vm.accounts.value)?.name)
            assertEquals(before,runBlocking {vm.db.ledger().currentEntries()})
            val amended=requireNotNull(ask("Eh nominalnya 61.250, yang lain tetap.").proposal)
            assertEquals(first.requestId,amended.requestId);assertEquals(Money.parse("61250"),Money.parse(amended.amount))
            assertEquals(first.account,amended.account);assertEquals(first.merchant,amended.merchant)
            compose.onNodeWithTag("ask-chat-scroll").performScrollToNode(hasText(UiCopy.text("Simpan transaksi")))
            savedId=amended.requestId
            compose.onNodeWithText(UiCopy.text("Simpan transaksi")).performClick()
            compose.waitUntil(10000){vm.entries.value.any {it.id==savedId}}
            assertEquals(1,runBlocking {vm.db.ledger().currentEntries()}.count {it.id==savedId})
            val answer=ask("Transaksi makan yang barusan dicatat berapa dan pakai akun apa?").text
            assertTrue(answer,Regex("61[.,]250").containsMatchIn(answer));assertTrue(answer,answer.contains("GoPay",true))
            compose.onNodeWithTag("ask-arq-fullscreen").assertExists()
            assertTrue(compose.activity.getSharedPreferences("settings",0).getBoolean("lock",false))
        }finally {
            if(savedId.isNotBlank())runBlocking {vm.db.ledger().deleteEntry(savedId,true)}
            finish()
        }
        assertEquals(before,runBlocking {vm.db.ledger().currentEntries()})
    }
    @Test fun realReceiptVisionReturnsReviewableFieldsWithoutSaving(){
        ready();val before=runBlocking {vm.db.ledger().currentEntries()}
        val bitmap=Bitmap.createBitmap(900,700,Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.WHITE)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply {color=android.graphics.Color.BLACK;textSize=45f;typeface=android.graphics.Typeface.MONOSPACE}
        val canvas=Canvas(bitmap)
        listOf("KEDAI LANGIT","15 NOVEMBER 2026","PASTA            53.750","TOTAL IDR        53.750","PAYMENT GOPAY","LUNAS").forEachIndexed {i,line->canvas.drawText(line,45f,90f+i*95f,paint)}
        val bytes=ByteArrayOutputStream().use {bitmap.compress(Bitmap.CompressFormat.JPEG,95,it);it.toByteArray()};bitmap.recycle()
        try {
            assertTrue(AiBenchmark.thermal(compose.activity)<3)
            val start=android.os.SystemClock.elapsedRealtime()
            compose.runOnIdle {vm.launchAiRequest {
                val input=AgentInput(vm.activeChatSessionId,source=InputSource.PHOTO,rawUserText="Foto struk sintetis",processingText="Read this receipt and prepare a transaction draft; unknown fields stay empty.",locale="id")
                val result=AgentOrchestrator.respondInput(vm,"Assistant",input,bytes){}
                vm.aiChat.value=vm.aiChat.value+AiChatMessage("arq.","",result)
            }}
            compose.waitUntil(115000){!vm.aiWorking.value&&vm.aiChat.value.any {it.proposal!=null}}
            val result=requireNotNull(vm.aiChat.value.last {it.proposal!=null}.proposal)
            rows+=mapOf("source" to "synthetic receipt vision","result" to result,"elapsedMs" to android.os.SystemClock.elapsedRealtime()-start,"timings" to vm.ai.requestTimings())
            assertEquals("transaction",result.action);assertEquals(Money.parse("53750"),Money.parse(result.amount))
            assertTrue(result.merchant.contains("Langit",true));assertEquals("GoPay",AiSkills.account(result.account,vm.accounts.value)?.name)
            compose.onNodeWithTag("ask-chat-scroll").performScrollToNode(hasText(UiCopy.text("Simpan transaksi")))
            assertEquals(before,runBlocking {vm.db.ledger().currentEntries()})
        }finally {finish()}
    }
}
