package com.ledgerai.personal

import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert
import org.junit.Test

/** Host posts events with the Activity closed, screen off and after ordinary process death. */
class CaptureBackgroundTest {
    @Test fun prepareOwnedBackgroundDelivery(){
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        check(context.packageName=="com.ledgerai.personal.benchmark")
        context.getSharedPreferences("settings",0).edit().putBoolean("lock",false).commit()
        ActivityScenario.launch(MainActivity::class.java).use {scenario->
            lateinit var vm:LedgerViewModel
            scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
            val until=android.os.SystemClock.elapsedRealtime()+15000
            while(!vm.ready.value&&android.os.SystemClock.elapsedRealtime()<until)android.os.SystemClock.sleep(30)
            Assert.assertTrue(vm.ready.value)
            runBlocking {
                val repo=CaptureRepository(vm.db);repo.clear()
                val bank=vm.db.ledger().currentAccounts().first {it.type=="Bank"}
                repo.dao.put(CaptureBinding("com.ledgerai.personal.capturefixture",bank.id,accountHint="QA funding"))
            }
            vm.prefs.edit().putBoolean("autoCapture",true).putString("captureMode","Manual Review").putBoolean("captureSystemNotifications",true).putBoolean("captureSavedNotifications",true).putStringSet("captureSources",setOf("com.ledgerai.personal.capturefixture")).commit()
            context.getSystemService(android.app.NotificationManager::class.java).cancelAll()
            Assert.assertTrue(CaptureSources.granted(context))
            CaptureRecovery.rebind(context,explicit=true)
        }
    }
    @Test fun verifyBackgroundEventsWereDurableWithoutLedgerWrites(){
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        check(context.packageName=="com.ledgerai.personal.benchmark")
        runBlocking {
            val db=(context.applicationContext as LedgerApplication).db;val repo=CaptureRepository(db)
            Assert.assertNotNull("Source mapping must survive process restart",repo.dao.binding("com.ledgerai.personal.capturefixture"))
            Assert.assertNotNull("Synthetic source payment must parse",CaptureParser.parse(CapturedEvent("com.ledgerai.personal.capturefixture","qa",System.currentTimeMillis(),"Payment successful","QRIS payment Rp45.101 at QABackgroundOne Ref: BG101 QA funding")))
            val notices=repo.dao.page(50,0).filter {it.category=="AUTO_CAPTURE"}
            Assert.assertEquals(3,notices.size)
            notices.forEach {n->val c=repo.resolve(n.target)!!;Assert.assertEquals("NEEDS_REVIEW",c.state);Assert.assertTrue(c.entryId.isBlank());Assert.assertNull(db.ledger().entry(repo.entry(c).id))}
        }
    }
    @Test fun concealedEventIsAnInformationalNoticeWithoutFinancialWrites(){
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        check(context.packageName=="com.ledgerai.personal.benchmark")
        runBlocking {
            val db=(context.applicationContext as LedgerApplication).db;val repo=CaptureRepository(db)
            Assert.assertTrue(repo.dao.allCandidates().isEmpty())
            Assert.assertEquals("CAPTURE_BLOCKED",repo.dao.page(50,0).single().category)
        }
    }

}
