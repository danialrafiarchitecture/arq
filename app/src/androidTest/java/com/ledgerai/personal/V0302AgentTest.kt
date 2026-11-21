package com.ledgerai.personal

import androidx.activity.compose.setContent
import androidx.lifecycle.ViewModelProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.io.File
import android.graphics.Bitmap
import com.google.gson.Gson

class V0302AgentTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private fun vm():LedgerViewModel {val vm=ViewModelProvider(compose.activity)[LedgerViewModel::class.java];compose.waitUntil(20000){vm.ready.value};compose.runOnIdle {vm.aiChatActive.value=true};return vm}
    private fun capture(name:String){val instrumentation=InstrumentationRegistry.getInstrumentation();instrumentation.waitForIdleSync();android.os.SystemClock.sleep(300);val ctx=instrumentation.targetContext;val bitmap=instrumentation.uiAutomation.takeScreenshot();File(ctx.getExternalFilesDir(null),"0302-$name.png").outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()}
    @Test fun actualLocalModelCallsAgentToolsForSlangAndGroundedQuestions()=runBlocking {
        val vm=vm();assertTrue("Verified model required",vm.ai.installed());val ctx=InstrumentationRegistry.getInstrumentation().targetContext;ctx.getSharedPreferences("settings",0).edit().putString("aiBackend","CPU").commit()
        val today=LocalDate.of(2026,10,3);val month=YearMonth.from(today)
        val accounts=listOf(Account(id="bca",name="BCA"),Account(id="gopay",name="GoPay",type="E-money"))
        val s=FinancialSnapshot(accounts,listOf(Entry(id="pln",merchant="PLN",amount=34900000,account="bca",category="Home & Utilities",date="2026-10-02"),Entry(merchant="Tobys",amount=3450000,account="gopay",category="Food & Dining",date="2026-09-30"),Entry(amount=2000000,date="2026-09-23")),listOf(Bill(name="BPJS",amount=15150000,due="2026-10-10"),Bill(name="Google One",amount=3552000,due="2026-10-12")),emptyList(),emptyList(),emptyList(),today)
        val categories=listOf(Category("Food & Dining"),Category("Home & Utilities"),Category("Salary","Income"))
        suspend fun ask(q:String):Pair<AgentTools,String>{val t=AgentTools(s,month,categories,emptyList(),request=q);val input=Gson().toJson(mapOf("today" to today.toString(),"selectedMonth" to month.toString(),"accounts" to accounts.map {mapOf("id" to it.id,"name" to it.name)},"categories" to categories.map {it.name},"originalRequest" to q,"languageHints" to AgentLanguage.normalize(q)));val answer=vm.ai.infer(AgentTools.instruction,input+"\nUSER MESSAGE: $q",tools=t.providers(),dispatch={call->println("AGENT_0302_TOOL ${call.name}: ${call.arguments}");t.execute(call)},complete={t.proposal!=null||t.navigation.isNotBlank()});println("AGENT_0302 $q -> calls=${t.called} draft=${t.proposal} nav=${t.navigation} answer=$answer");return t to answer}
        try {
            val (tf,_)=ask("tf bca ke gopay 45k biaya admin 1k");assertTrue(tf.called.contains("prepare_transaction"));assertEquals("Transfer",tf.proposal!!.type);assertEquals(4500000L,Money.parse(tf.proposal!!.amount));assertEquals(100000L,Money.parse(tf.proposal!!.fee));assertEquals("bca",tf.proposal!!.account);assertEquals("gopay",tf.proposal!!.destination)
            val (salary,_)=ask("gajian 6jt bca");assertEquals("Income",salary.proposal!!.type);assertEquals(600000000L,Money.parse(salary.proposal!!.amount))
            val (food,_)=ask("makan tobys 34.5k gopay");assertEquals("Expense",food.proposal!!.type);assertEquals(3450000L,Money.parse(food.proposal!!.amount));assertTrue(food.proposal!!.merchant.contains("Tobys",true));assertEquals("gopay",food.proposal!!.account);assertEquals("Food & Dining",food.proposal!!.category)
            val (weekly,answer)=ask("analisis pengeluaranku minggu ini");assertTrue(weekly.called.contains("read_ledger"));assertEquals("2026-09-28 — 2026-10-03",weekly.lastRead["period"]);val explanation=weekly.render(answer);assertTrue(explanation.isNotBlank());assertFalse(explanation.contains("cash flow",true));println("AGENT_0302_WEEKLY $explanation")
            val (followup,detail)=ask("349k itu tagihan apa?");assertTrue(followup.called.contains("read_ledger"));assertTrue(followup.render(detail).contains("PLN",true))
            val (nav,_)=ask("buka menu tf");assertEquals("Transactions",nav.navigation);assertEquals("Transfer",nav.navigationForm)
            val overview=OverviewNarrative.generate(vm,s,"Transactions",month);println("AGENT_0302_OVERVIEW $overview");assertTrue(overview.isNotBlank());assertFalse(overview.contains("cash flow",true));assertFalse(overview.contains("cek laporan",true));val real=vm.financialSnapshot();val actual=OverviewNarrative.generate(vm,real,"Transactions",YearMonth.now());println("AGENT_0302_REAL_OVERVIEW $actual");compose.runOnIdle {vm.aiOverviewText[FinancialAgent.key(real,"Transactions",YearMonth.now())]=actual;vm.aiChatActive.value=false};compose.runOnUiThread {compose.activity.setContent {LedgerTheme(true){LedgerApp(vm,"Transactions")}}};compose.waitForIdle();compose.onNodeWithText("arq. insight").assertExists();capture("automatic-overview")
        } finally {vm.ai.release()}
    }
    @Test fun inlineDraftAndCameraControlsAreVisibleWithoutReviewStep() {
        val vm=vm();val accounts=vm.accounts.value;val source=accounts.firstOrNull()?:return
        runBlocking {vm.db.ledger().removeEntryPermanently("qa-inline-only");vm.db.ledger().removeEntryPermanently("transfer-fee-qa-inline-only")}
        val p=AiProposal(action="transaction",type="Transfer",amount="45000",fee="1000",merchant="QA inline transfer",account=source.id,destination=accounts.getOrNull(1)?.id.orEmpty(),requestId="qa-inline-only")
        compose.runOnIdle {vm.aiChat.value=listOf(AiChatMessage("You","tf bca ke gopay 45k biaya admin 1k"),AiChatMessage("arq.","",p))}
        compose.runOnUiThread {compose.activity.setContent {LedgerTheme(true){AskArq(vm,"Transactions") {}}}}
        compose.waitForIdle();compose.onNodeWithText("Simpan").performScrollTo().assertIsDisplayed();compose.onNodeWithText("Review transaction").assertDoesNotExist();capture("inline-transfer")
        compose.onNodeWithText("Simpan").performClick();compose.waitUntil(10000){vm.entries.value.any {it.id==p.requestId}};runBlocking {assertEquals(4500000L,vm.db.ledger().entry(p.requestId)!!.amount);assertEquals(100000L,vm.db.ledger().entry("transfer-fee-${p.requestId}")!!.amount)};assertTrue(vm.aiAppliedDrafts.value.contains(p.requestId))
        compose.runOnUiThread {compose.activity.setContent {LedgerTheme(true){ReceiptCamera({},captured={})}}}
        compose.waitForIdle();compose.onNodeWithContentDescription("Nyalakan senter").assertExists();val shutter=compose.onNodeWithContentDescription("Capture receipt").fetchSemanticsNode().boundsInWindow
        val height=InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.heightPixels;assertTrue("Shutter must clear bottom edge: $shutter / $height",shutter.bottom<height-60);capture("camera-safe-area")
        val screen=InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot();val buttonPixel=screen.getPixel((shutter.left+shutter.width*.8f).toInt(),shutter.center.y.toInt());screen.recycle();assertTrue("Camera shutter must be visibly drawn above the preview",android.graphics.Color.red(buttonPixel)>150&&android.graphics.Color.green(buttonPixel)>100)
        compose.runOnUiThread {compose.activity.setContent {LedgerTheme(true){LedgerApp(vm,"Transactions")}}};compose.waitForIdle();compose.runOnIdle {vm.aiChatActive.value=true;vm.requestedPage.value="Transactions";vm.requestedTransactionType.value="Transfer"};compose.waitForIdle();compose.onNodeWithText("Transfer fee · IDR").performScrollTo().assertIsDisplayed();capture("navigate-transfer-form")
    }
}
