package com.ledgerai.personal

import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Host runs these separately with force-stop between them. Synthetic benchmark data only. */
class CaptureProcessRecoveryTest {
    private fun context():Context=InstrumentationRegistry.getInstrumentation().targetContext.also {check(it.packageName=="com.ledgerai.personal.benchmark")}
    @Test fun preparePersistentDraft()=runBlocking {
        val context=context();val db=(context.applicationContext as LedgerApplication).db;val repo=CaptureRepository(db)
        val account=db.ledger().currentAccounts().first {it.type=="Bank"}
        repo.dao.put(CaptureBinding("com.gojek.gopay",account.id))
        val candidate=repo.ingest(CapturedEvent("com.gojek.gopay",uid(),System.currentTimeMillis(),"Payment successful","QRIS payment Rp48.000 at QA recovery Ref: REC${uid().take(8)}"))!!
        val draft=repo.entry(candidate).copy(amount=4900000,merchant="QA recovered edit",category="Food & Dining")
        repo.beginReview(candidate.id);repo.draft(candidate.id,draft,"IDR",true)
        File(context.filesDir,"v032-recovery-id").writeText(candidate.id)
        File(context.filesDir,"v032-recovery-count").writeText(db.ledger().currentEntries().size.toString())
        assertNull(db.ledger().entry(draft.id))
    }
    @Test fun verifyDraftAfterProcessRestart()=runBlocking {
        val context=context();val id=File(context.filesDir,"v032-recovery-id").readText()
        val db=(context.applicationContext as LedgerApplication).db;val repo=CaptureRepository(db)
        val c=repo.resolve(id)!!;assertEquals(4900000L,repo.entry(c).amount);assertEquals("QA recovered edit",repo.entry(c).merchant);assertTrue(c.edited)
        assertEquals(File(context.filesDir,"v032-recovery-count").readText().toInt(),db.ledger().currentEntries().size)
        assertNull(db.ledger().entry(repo.entry(c).id));assertEquals(id,repo.dao.notice("capture:$id")!!.target)
        ActivityScenario.launch<MainActivity>(CaptureRoutes.intent(context,"capture:$id")).use {scenario->
            lateinit var vm:LedgerViewModel;scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
            val until=android.os.SystemClock.elapsedRealtime()+10000
            while(!vm.ready.value&&android.os.SystemClock.elapsedRealtime()<until)android.os.SystemClock.sleep(25)
            assertTrue(vm.ready.value)
        }
    }
}
