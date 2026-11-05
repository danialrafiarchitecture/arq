package com.ledgerai.personal

import androidx.room.Room
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class OnePatchMutationTest {
    @Test fun accountClassificationReviewPreservesIdOpeningAndHistoricalTransactions()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        lateinit var vm:LedgerViewModel
        val bank=Account(id="review-account",name="Synthetic classification",opening=10000000)
        val entry=Entry(id="review-account-history",account=bank.id,amount=1500000,merchant="Synthetic purchase")
        ActivityScenario.launch(MainActivity::class.java).use {scenario->
            scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
            withTimeout(15000){while(!vm.ready.value)delay(25)}
            try {
                vm.db.ledger().put(bank);vm.db.ledger().put(entry)
                withTimeout(10000){while(vm.accounts.value.none {it.id==bank.id})delay(25)}
                val saved=CountDownLatch(2)
                scenario.onActivity {repeat(2){vm.saveReviewed(bank.copy(type="E-wallet"),"review-account-request"){saved.countDown()}}}
                assertTrue(saved.await(15,TimeUnit.SECONDS))
                val changed=vm.db.ledger().currentAccounts().single {it.id==bank.id}
                assertEquals("E-wallet",changed.type);assertEquals(bank.opening,changed.opening)
                assertEquals(entry,vm.db.ledger().entry(entry.id))
                assertEquals(8500000L,Finance.balance(changed,vm.db.ledger().currentEntries()))
                assertEquals(1,vm.db.agentState().commits().count {it.requestId=="review-account-request"})
                scenario.onActivity {vm.saveReviewed(changed.copy(opening=5000000),"review-account-overwrite")}
                withTimeout(10000){while(vm.actionError.value==null)delay(25)}
                assertEquals(bank.opening,vm.db.ledger().currentAccounts().single {it.id==bank.id}.opening)
                assertNull(vm.db.agentState().commit("review-account-overwrite"))
            } finally {
                vm.db.openHelper.writableDatabase.execSQL("DELETE FROM ai_commit_log WHERE requestId IN (?,?)",arrayOf("review-account-request","review-account-overwrite"))
                vm.db.ledger().removeEntryPermanently(entry.id)
                vm.db.openHelper.writableDatabase.execSQL("DELETE FROM accounts WHERE id=?",arrayOf(bank.id))
            }
        }
    }
    @Test fun reviewedMutationIsAtomicConcurrentAndRejectsReusedChangedPayload()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java).build()
        try {
            val goal=Goal(id="synthetic-goal",name="Synthetic reserve",target=50000000)
            assertTrue(runCatching {ReviewedMutation.commit(db,"rollback","goal",goal.id,goal){db.ledger().put(goal);error("Synthetic failure")}}.isFailure)
            assertTrue(db.ledger().currentGoals().isEmpty());assertNull(db.agentState().commit("rollback"))
            var writes=0
            val results=coroutineScope {(1..2).map {async(Dispatchers.Default){ReviewedMutation.commit(db,"once","goal",goal.id,goal){writes++;db.ledger().put(goal)}}}.awaitAll()}
            assertEquals(1,writes);assertEquals(1,results.count {it});assertEquals(1,db.agentState().commits().size)
            assertEquals(goal,db.ledger().currentGoals().single())
            assertTrue(runCatching {ReviewedMutation.commit(db,"once","goal",goal.id,goal.copy(target=60000000)){error("Must not execute")}}.isFailure)
            assertEquals(goal,db.ledger().currentGoals().single())
        } finally {db.close()}
    }

    @Test fun repeatedBillReviewAndSettlementCreateOneScheduleAndOnePayment()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        lateinit var vm:LedgerViewModel
        val bank=Account(id="review-bill-bank",name="Synthetic review bank",opening=100000000)
        val bill=Bill(id="review-bill",name="Synthetic reviewed service",amount=34900000,account=bank.id,due=LocalDate.now().withDayOfMonth(10).toString(),recurrence="Monthly",anchor=10)
        ActivityScenario.launch(MainActivity::class.java).use {scenario->
            scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
            withTimeout(15000){while(!vm.ready.value)delay(25)}
            try {
                vm.db.ledger().put(bank)
                withTimeout(10000){while(vm.accounts.value.none {it.id==bank.id})delay(25)}
                val saved=CountDownLatch(2)
                scenario.onActivity {repeat(2){vm.saveReviewed(bill,"review-bill-request"){saved.countDown()}}}
                assertTrue(saved.await(15,TimeUnit.SECONDS))
                assertEquals(1,vm.db.ledger().currentTemplates().count {it.id==bill.id})
                assertEquals(1,vm.db.agentState().commits().count {it.requestId=="review-bill-request"})
                val occurrences=vm.db.ledger().currentBills().filter {it.templateId==bill.id}
                assertEquals(occurrences.size,occurrences.map {it.due}.distinct().size)
                assertTrue(vm.db.ledger().currentEntries().none {it.account==bank.id})
                val paid=CountDownLatch(2)
                scenario.onActivity {repeat(2){vm.pay(bill,bank.id,LocalDate.now().toString()){paid.countDown()}}}
                assertTrue(paid.await(15,TimeUnit.SECONDS))
                val payments=vm.db.ledger().currentEntries().filter {it.billId==bill.id}
                assertEquals(1,payments.size);assertEquals(bill.amount,payments.single().amount)
                assertEquals(LocalDate.now().toString(),payments.single().date)
                assertEquals("Paid",vm.db.ledger().bill(bill.id)?.status)
                assertEquals(bank.opening-bill.amount,Finance.balance(bank,vm.db.ledger().currentEntries()))
            } finally {
                val sql=vm.db.openHelper.writableDatabase
                listOf("review-bill-request","bill-payment-${bill.id}").forEach {sql.execSQL("DELETE FROM ai_commit_log WHERE requestId=?",arrayOf(it))}
                vm.db.ledger().currentEntries().filter {it.billId==bill.id}.forEach {vm.db.ledger().removeEntryPermanently(it.id)}
                vm.db.ledger().currentBills().filter {it.id==bill.id||it.templateId==bill.id}.forEach {vm.db.ledger().removeBill(it.id)}
                sql.execSQL("DELETE FROM bill_templates WHERE id=?",arrayOf(bill.id))
                sql.execSQL("DELETE FROM accounts WHERE id=?",arrayOf(bank.id))
            }
        }
    }
}
