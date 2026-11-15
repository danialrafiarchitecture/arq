package com.ledgerai.personal

import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class OnePatchReviewedWriteTest {
    @Test fun twoConfirmationsAndRestartProduceOneTransferAndOneFee()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        // This case tests commit idempotency independently of preceding lock-screen cases.
        context.getSharedPreferences("settings",0).edit().putBoolean("lock",false).commit()
        lateinit var vm:LedgerViewModel
        val bank=Account(id="onepatch-bank",name="Onepatch bank",opening=10000000)
        val wallet=Account(id="onepatch-wallet",name="Onepatch wallet",type="E-wallet")
        val row=Entry(id="onepatch-entry",type="Transfer",account=bank.id,destination=wallet.id,amount=9900000,transferFee=100000,merchant="QA transfer")
        suspend fun ready() {withTimeout(15000){while(!vm.ready.value||vm.accounts.value.none {it.id==bank.id})delay(25)}}
        try {
            ActivityScenario.launch(MainActivity::class.java).use {scenario->
                scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
                val dao=vm.db.ledger()
                require(dao.allAccounts().none {it.id==bank.id||it.id==wallet.id})
                dao.put(bank);dao.put(wallet);ready()
                val callbacks=CountDownLatch(2)
                scenario.onActivity {repeat(2){vm.saveReviewed(row,"onepatch-request"){callbacks.countDown()}}}
                assertTrue(callbacks.await(15,TimeUnit.SECONDS))
                assertEquals(2,dao.currentEntries().count {it.id==row.id||it.id=="transfer-fee-${row.id}"})
                assertEquals(1,vm.db.agentState().commits().count {it.requestId=="onepatch-request"})
                assertEquals(0L,Finance.balance(bank,dao.currentEntries()))
                assertEquals(9900000L,Finance.balance(wallet,dao.currentEntries()))
            }
            ActivityScenario.launch(MainActivity::class.java).use {scenario->
                scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]};ready()
                val completed=CountDownLatch(1)
                scenario.onActivity {vm.saveReviewed(row.copy(created=row.created+1000),"onepatch-request"){completed.countDown()}}
                assertTrue(completed.await(15,TimeUnit.SECONDS))
                assertEquals(2,vm.db.ledger().currentEntries().count {it.id==row.id||it.id=="transfer-fee-${row.id}"})
                scenario.onActivity {vm.saveReviewed(row.copy(amount=5000000),"onepatch-request")}
                withTimeout(10000){while(vm.actionError.value==null)delay(25)}
                assertEquals(9900000L,vm.db.ledger().entry(row.id)?.amount)
            }
        } finally {
            val sql=vm.db.openHelper.writableDatabase
            sql.execSQL("DELETE FROM ai_commit_log WHERE requestId=?",arrayOf("onepatch-request"))
            listOf(row.id,"transfer-fee-${row.id}").forEach {vm.db.ledger().removeEntryPermanently(it)}
            listOf(bank.id,wallet.id).forEach {sql.execSQL("DELETE FROM accounts WHERE id=?",arrayOf(it))}
        }
    }
}
