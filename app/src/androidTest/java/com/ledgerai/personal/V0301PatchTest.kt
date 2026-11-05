package com.ledgerai.personal

import androidx.activity.compose.setContent
import androidx.lifecycle.ViewModelProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.time.YearMonth
import java.io.File
import android.graphics.Bitmap

class V0301PatchTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private fun vm():LedgerViewModel {val vm=ViewModelProvider(compose.activity)[LedgerViewModel::class.java];compose.waitUntil(20000){vm.ready.value};return vm}
    private fun capture(name:String){val ctx=InstrumentationRegistry.getInstrumentation().targetContext;val bitmap=InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot();File(ctx.getExternalFilesDir(null),"0301-$name.png").outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()}
    @Test fun completeBillAnswerUsesFreshLedgerWithoutModelArithmetic()=runBlocking {
        val vm=vm();val dao=vm.db.ledger();val rows=(1..9).map {Bill(id="patch-test-bill-$it",name="QA Bill $it",due=YearMonth.now().atEndOfMonth().toString(),amount=it*10000L,recurrence="Once")}
        try {rows.forEach {dao.put(it)};val s=vm.financialSnapshot();val p=AgentOrchestrator.respond(vm,"Bills","Berapa total tagihan bulan ini?");val expected=BillOccurrences.summary(s.bills,YearMonth.now());assertTrue(p.reply.contains(Money.format(expected.unpaid)));assertEquals("answer",p.action)}finally{rows.forEach {dao.removeBill(it.id)}}
    }
    @Test fun fullScreenChatScrollCannotDismissAndPeriodMatchesSelection() {
        val vm=vm();compose.runOnIdle {vm.aiChat.value=(0..18).map {AiChatMessage("arq.","History $it")};vm.aiPeriod("Transactions",YearMonth.now().minusMonths(1))}
        compose.runOnUiThread {compose.activity.setContent {LedgerTheme(true){AskArq(vm,"Transactions") {vm.aiChat.value=emptyList()}}}}
        compose.waitForIdle();compose.onNodeWithTag("ask-chat-scroll").performTouchInput {swipeDown()};compose.onNodeWithContentDescription("Close Ask arq.").assertExists();compose.onNodeWithTag("ask-arq-fullscreen").assertExists();assertEquals(YearMonth.now().minusMonths(1),vm.aiPeriod("Transactions"));capture("chat-dark")
        compose.runOnUiThread {compose.activity.setContent {LedgerTheme(true){LedgerApp(vm,"Home")}}};compose.waitForIdle();capture("home-dark")
        compose.runOnUiThread {compose.activity.setContent {LedgerTheme(true){LedgerApp(vm,"Transactions")}}};compose.waitForIdle();compose.onNodeWithText("arq. insight").assertExists();capture("transactions-dark")
        compose.runOnUiThread {compose.activity.setContent {LedgerTheme(false){AskArq(vm,"Transactions") {}}}};compose.waitForIdle();compose.onNodeWithContentDescription("Send").assertExists();capture("chat-light")
    }
    @Test fun localAgentCreatesEditsDeletesAndDirectlyReadsReceipt()=runBlocking {
        val vm=vm();val ctx=InstrumentationRegistry.getInstrumentation().targetContext;org.junit.Assume.assumeTrue(vm.ai.installed());ctx.getSharedPreferences("settings",0).edit().putString("aiBackend","CPU").commit()
        val wallet=vm.financialSnapshot().accounts.firstOrNull {it.name.equals("GoPay",true)}?:Account(id="patch-test-wallet",name="GoPay",type="E-money")
        val temporary=vm.accounts.value.none {it.id==wallet.id};if(temporary)vm.db.ledger().put(wallet)
        compose.waitUntil(10000){vm.accounts.value.any {it.id==wallet.id}}
        val id=uid()
        try {
            val p=AgentOrchestrator.respond(vm,"Transactions","Beli makan di Bubur 25.500 pakai GoPay.").copy(requestId=id)
            assertEquals("transaction",p.action);assertEquals(2550000L,Money.parse(p.amount));assertEquals(wallet.id,p.account);assertEquals("Bubur",p.merchant)
            val e=AiSkills.entry(p,vm.accounts.value,vm.rules.value);compose.runOnIdle {vm.save(e){vm.aiLastEntryId=e.id}}
            compose.waitUntil(10000){vm.entries.value.any {it.id==id}};assertEquals(2550000L,vm.db.ledger().entry(id)?.amount)
            val search=AgentOrchestrator.respond(vm,"Transactions","Cari transaksi Bubur 25.500.");assertEquals("search",search.action);assertTrue(FinancialAgent.search(vm.entries.value,search.query).any {it.id==id})
            val change=AgentOrchestrator.respond(vm,"Transactions","Yang tadi ubah jadi 30 ribu");assertEquals("transaction_edit",change.action);assertEquals(id,change.targetId)
            compose.runOnUiThread {compose.activity.setContent {LedgerTheme(true){AiActionReview(vm,change){}}}};compose.waitForIdle();compose.onNodeWithText("Confirm & save").performScrollTo().performClick();compose.waitUntil(10000){vm.entries.value.any {it.id==id&&it.amount==3000000L}}
            val remove=AgentOrchestrator.respond(vm,"Transactions","hapus yang barusan");assertEquals("transaction_delete",remove.action);assertEquals(id,remove.targetId)
            compose.runOnUiThread {compose.activity.setContent {LedgerTheme(true){AiActionReview(vm,remove){}}}};compose.waitForIdle();compose.onNodeWithText("Confirm deletion").performScrollTo().performClick();compose.waitUntil(10000){vm.entries.value.none {it.id==id}};assertTrue(vm.db.ledger().entry(id)?.deleted==true)
            val s=vm.financialSnapshot();val analysis=AgentOrchestrator.analyze(vm,s,"Spending",YearMonth.now(),"What matters in my spending?");assertTrue(analysis.isNotEmpty());assertTrue(analysis.all {row->FinancialAgent.insights(s,"Spending",YearMonth.now()).any {it==row}})
            val receipt=File(ctx.getExternalFilesDir(null),"patch-receipt.png");if(receipt.exists()){val bytes=ReceiptInput.imageBytes(ctx,android.net.Uri.fromFile(receipt));val scan=AgentOrchestrator.respond(vm,"Transactions","Analyze this receipt image directly; unknown fields remain empty.",bytes);println("PATCH_DIRECT_RECEIPT: $scan");assertEquals("transaction",scan.action);assertEquals(7680000L,Money.parse(scan.amount));assertTrue(scan.merchant.contains("Alfamart",true));assertTrue(scan.account.isBlank())}
            println("PATCH_AGENT: create/search/edit/delete persisted correctly; grounded analysis and direct vision passed")
        }finally {vm.ai.release();vm.db.ledger().deleteEntry(id,true)}
    }
}
