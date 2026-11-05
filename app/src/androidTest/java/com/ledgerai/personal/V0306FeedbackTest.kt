package com.ledgerai.personal

import androidx.activity.compose.setContent
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.platform.app.InstrumentationRegistry
import com.google.gson.Gson
import kotlinx.coroutines.delay
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.io.StringWriter
import android.view.accessibility.AccessibilityNodeInfo
import android.os.Bundle
import android.graphics.Bitmap

/** Synthetic data in the separate benchmark app only. No model inference or production ledger writes. */
class V0306FeedbackTest {
    @get:Rule val activity=ActivityScenarioRule(MainActivity::class.java)
    private val instrumentation get()=InstrumentationRegistry.getInstrumentation()
    private val context get()=InstrumentationRegistry.getInstrumentation().targetContext
    private fun onUi(block:()->Unit)=instrumentation.runOnMainSync(block)
    private fun waitFor(condition:()->Boolean) {val end=android.os.SystemClock.elapsedRealtime()+20000;while(!condition()&&android.os.SystemClock.elapsedRealtime()<end)Thread.sleep(80);assertTrue("Timed out",condition())}
    private fun nodes():List<AccessibilityNodeInfo> {
        fun walk(node:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(node==null)emptyList()else listOf(node)+(0 until node.childCount).flatMap {walk(node.getChild(it))}
        return walk(instrumentation.uiAutomation.rootInActiveWindow)
    }
    private fun click(label:String) {
        waitFor {nodes().any {it.text?.toString()==label||it.contentDescription?.toString()==label}}
        var node=nodes().first {it.text?.toString()==label||it.contentDescription?.toString()==label}
        repeat(5){if(!node.isClickable)node=node.parent?:node}
        assertTrue("Cannot click $label",node.performAction(AccessibilityNodeInfo.ACTION_CLICK))
    }
    private fun fill(label:String,value:String) {
        // Compose exposes floating labels separately from EditText on this Android version.
        waitFor {nodes().count {it.isEditable}>=2}
        val fields=nodes().filter {it.isEditable}
        val node=fields[if(label.startsWith("Apa"))0 else 1]
        assertTrue(node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,Bundle().apply {putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,value)}))
    }
    private fun vm():LedgerViewModel {
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        lateinit var vm:LedgerViewModel
        activity.scenario.onActivity {it.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
        waitFor {vm.ready.value};return vm
    }
    private fun record()=AiFeedbackRecord.capture(listOf(AiChatMessage("You","QA PRIVATE input",createdAt=System.currentTimeMillis()+10),AiChatMessage("arq.","QA PRIVATE answer",id=uid(),createdAt=System.currentTimeMillis()+11)),1)
    @Test fun encryptedRatingsExportAndClearDoNotResurrectHistory() {
        val vm=vm();onUi {vm.clearAiChat()};waitFor {!vm.aiWorking.value}
        AiFeedbackLog.clear(context);val r=record()
        assertTrue(AiFeedbackLog.capture(context,r));assertFalse(AiFeedbackLog.capture(context,r.copy(response="changed")))
        assertEquals(1,AiFeedbackLog.rate(context,r,1).ratings[r.id]);assertEquals(-1,AiFeedbackLog.rate(context,r,-1).ratings[r.id])
        AiFeedbackLog.annotate(context,r,"Salah akun","Gunakan BCA")
        val output=StringWriter();assertEquals(1,AiFeedbackLog.export(context,output))
        val exported=Gson().fromJson(output.toString().trim(),AiFeedbackRecord::class.java)
        assertEquals("QA PRIVATE answer",exported.response);assertEquals("Gunakan BCA",exported.expectedAnswer);assertEquals(-1,exported.rating)
        val folder=File(context.noBackupFilesDir,"ai-feedback")
        folder.listFiles()!!.filter {it.name.endsWith(".bin")}.forEach {assertFalse(String(it.readBytes()).contains("QA PRIVATE"))}
        val chat=listOf(AiChatMessage("You","Retained chat"));AiChatJournal.save(context,chat)
        AiFeedbackLog.clear(context);assertEquals(chat,AiChatJournal.read(context));assertEquals(0,AiFeedbackLog.summary(context).count)
        assertFalse(AiFeedbackLog.capture(context,r));assertEquals(0,AiFeedbackLog.summary(context).count)
        // Explicit feedback on an old bubble is allowed; automatic replay is not.
        assertEquals(1,AiFeedbackLog.rate(context,r,1).count)
        assertTrue(AiFeedbackLog.rate(context,r,1).ratings.isEmpty())
        AiFeedbackLog.rate(context,r,1)
        val now=System.currentTimeMillis()+10;val newer=r.copy(id=uid(),createdAt=now,updatedAt=now)
        AiFeedbackLog.capture(context,newer);AiFeedbackLog.prune(context,maxRecords=1)
        assertEquals(1,AiFeedbackLog.summary(context).count);assertNull(AiFeedbackLog.record(context,r.id));assertTrue(AiFeedbackLog.summary(context).ratings.isEmpty())
        AiFeedbackLog.prune(context,maxBytes=1);assertEquals(0,AiFeedbackLog.summary(context).count)
    }
    @Test fun olderEncryptedChatMigratesToStableMessageIds() {
        vm();val target=File(context.noBackupFilesDir,"ai-chat.bin")
        AiChatJournal.writeEncrypted(target,"[{\"role\":\"You\",\"text\":\"lama\"},{\"role\":\"arq.\",\"text\":\"jawaban lama\"}]".toByteArray())
        val restored=AiChatJournal.read(context);assertEquals(2,restored.size);assertTrue(restored.all {it.id.isNotBlank()&&it.createdAt>0})
        AiChatJournal.save(context,restored);assertEquals(restored,AiChatJournal.read(context))
    }
    @Test fun chatThumbsToggleAndOptionalCorrectionSaveInLog() {
        val vm=vm();val id=uid();val t=System.currentTimeMillis()+20
        onUi {vm.aiChat.value=listOf(AiChatMessage("You","beli makan 32900 gopay",createdAt=t),AiChatMessage("arq.","Aku siapkan catatan makanmu.",id=id,createdAt=t+1))}
        activity.scenario.onActivity {it.setContent {LedgerTheme(true){AskArq(vm,"Transactions") {}}}}
        waitFor {vm.aiFeedback.value.count>0}
        click("Jawaban membantu");waitFor {vm.aiFeedback.value.ratings[id]==1}
        click("Jawaban kurang membantu");waitFor {vm.aiFeedback.value.ratings[id]==-1}
        click("Catatan")
        fill("Apa yang perlu diperbaiki? (opsional)","Akun salah")
        fill("Jawaban atau draft yang benar (opsional)","Pakai BCA")
        click("Simpan catatan")
        waitFor {AiFeedbackLog.record(context,id)?.expectedAnswer=="Pakai BCA"}
        click("Jawaban kurang membantu");waitFor {vm.aiFeedback.value.ratings[id]==null}
        assertEquals("Akun salah",AiFeedbackLog.record(context,id)!!.note)
        assertTrue(nodes().any {it.packageName==context.packageName})
        val bitmap=instrumentation.uiAutomation.takeScreenshot();File(context.getExternalFilesDir(null),"0306-feedback.png").outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()
        click("Clear conversation");waitFor {vm.aiChat.value.isEmpty()}
        assertNotNull(AiFeedbackLog.record(context,id))
    }
    @Test fun clearingChatDuringRequestDoesNotBringBackErrorBubble() {
        val vm=vm();onUi {vm.aiChat.value=listOf(AiChatMessage("You","request"));vm.launchAiRequest(captureFailure=true){delay(5000)}}
        waitFor {vm.aiWorking.value}
        onUi {vm.clearAiChat()};waitFor {!vm.aiWorking.value}
        // Wait for any queued onCreate/onStartCommand to be delivered and destroyed.
        Thread.sleep(500);waitFor {!AiTaskService.running()}
        assertTrue(vm.aiChat.value.isEmpty());assertTrue(AiChatJournal.read(context).isEmpty());assertFalse(AiTaskService.active())
    }
}

