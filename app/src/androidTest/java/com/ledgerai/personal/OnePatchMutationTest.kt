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
    @Test fun budgetMoveDoubleConfirmationMovesAllocationOnce()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        lateinit var vm:LedgerViewModel
        val source=Budget(id="qa-budget-from",category="Synthetic source allocation",amount=3000000)
        val destination=Budget(id="qa-budget-to",category="Synthetic destination allocation",amount=1000000)
        val request="qa-budget-move"
        ActivityScenario.launch(MainActivity::class.java).use {scenario->
            scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
            withTimeout(15000){while(!vm.ready.value)delay(25)}
            try {
                vm.db.ledger().put(source);vm.db.ledger().put(destination)
                val done=CountDownLatch(2)
                scenario.onActivity {repeat(2){vm.moveBudgetReviewed(source.category,destination.category,500000,request){done.countDown()}}}
                assertTrue(done.await(15,TimeUnit.SECONDS))
                val budgets=vm.db.ledger().currentBudgets()
                assertEquals(-500000L,budgets.single {it.id==source.id}.adjustment)
                assertEquals(500000L,budgets.single {it.id==destination.id}.adjustment)
                assertEquals(1,vm.db.ledger().allAllocations().count {it.id==request})
                assertEquals(1,vm.db.agentState().commits().count {it.requestId==request})
                scenario.onActivity {vm.moveBudgetReviewed(source.category,destination.category,600000,request){}}
                withTimeout(10000){while(vm.actionError.value==null)delay(25)}
                assertEquals(-500000L,vm.db.ledger().currentBudgets().single {it.id==source.id}.adjustment)
            } finally {
                vm.db.ledger().remove(source);vm.db.ledger().remove(destination)
                vm.db.openHelper.writableDatabase.execSQL("DELETE FROM allocations WHERE id=?",arrayOf(request))
                vm.db.openHelper.writableDatabase.execSQL("DELETE FROM ai_commit_log WHERE requestId=?",arrayOf(request))
            }
        }
    }
    @Test fun rewardReviewRetriesOnceAndRejectsChangedOrDeletedPurchase()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java).build()
        try {
            val bank=Account(id="bank",name="Synthetic wallet",opening=10000000)
            val purchase=Entry(id="purchase",account=bank.id,amount=2000000)
            val reward=PendingReward("reward",purchase.id,"Synthetic merchant",100000)
            db.ledger().put(bank);db.ledger().put(purchase);db.ledger().put(reward)
            repeat(2){RewardPosting.receive(db,reward,bank.id,100000,LocalDate.now().toString())}
            assertEquals(1,db.ledger().currentEntries().count {it.id=="received-reward"})
            assertEquals(1,db.agentState().commits().size)
            assertEquals(8100000L,Finance.balance(bank,db.ledger().currentEntries()))
            assertTrue(runCatching {RewardPosting.receive(db,reward,bank.id,200000,LocalDate.now().toString())}.isFailure)
            val removed=purchase.copy(id="removed",deleted=true)
            val pending=reward.copy(id="removed-reward",entryId=removed.id)
            db.ledger().put(removed);db.ledger().put(pending)
            assertTrue(runCatching {RewardPosting.receive(db,pending,bank.id,100000,LocalDate.now().toString())}.isFailure)
            assertNull(db.agentState().commit("reward-received-${pending.id}"))
        } finally {db.close()}
    }

    @Test fun installmentReviewsAreIdempotentAndPaidHistorySurvivesCorrection()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        lateinit var vm:LedgerViewModel
        val bank=Account(id="plan-review-bank",name="Synthetic plan bank",opening=100000000)
        val borrowed=Entry(id="plan-review-origin",type="Borrow",account=bank.id,amount=30000000,merchant="Synthetic lender")
        val first=LocalDate.now().plusMonths(1)
        val plan=InstallmentPlan(id="plan-review",name="Synthetic plan",counterparty=borrowed.merchant,sourceAccount=bank.id,principal=borrowed.amount,months=3,firstDue=first.toString(),originEntry=borrowed.id)
        val parts=CreditEngine.schedule(plan.principal,3,first,"Fixed interest","0")
        val requests=listOf("plan-review-create","plan-review-revise","plan-review-correct","plan-review-delete")
        ActivityScenario.launch(MainActivity::class.java).use {scenario->
            scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
            withTimeout(15000){while(!vm.ready.value)delay(25)}
            try {
                vm.db.ledger().put(bank);vm.db.ledger().put(borrowed)
                val created=CountDownLatch(2)
                scenario.onActivity {repeat(2){vm.saveReviewedPlan(plan,parts,requests[0]){created.countDown()}}}
                assertTrue(created.await(15,TimeUnit.SECONDS))
                assertEquals(3,vm.db.ledger().currentBills().count {it.installmentId==plan.id})
                val original=vm.db.ledger().currentInstallments().single {it.id==plan.id}
                val revised=parts.map {it.copy(interest=10000)}
                val changed=CountDownLatch(2)
                scenario.onActivity {repeat(2){vm.reviseReviewedPlan(original,revised,bank.id,"Fixed interest","0",CreditEngine.encode(revised),requests[1]){changed.countDown()}}}
                assertTrue(changed.await(15,TimeUnit.SECONDS))
                assertEquals(2,vm.db.ledger().currentInstallments().single {it.id==plan.id}.scheduleVersion)
                assertEquals(1,vm.db.ledger().currentHistories().count {it.planId==plan.id})
                val bill=vm.db.ledger().currentBills().filter {it.installmentId==plan.id&&it.status=="Active"}.minBy {it.due}
                val paid=CountDownLatch(1)
                scenario.onActivity {vm.pay(bill,bank.id,LocalDate.now().toString()){paid.countDown()}}
                assertTrue(paid.await(15,TimeUnit.SECONDS))
                val paidRow=vm.db.ledger().bill(bill.id)
                val paidEntries=vm.db.ledger().currentEntries().filter {it.billId==bill.id}
                val current=vm.db.ledger().currentInstallments().single {it.id==plan.id}
                val remaining=vm.db.ledger().currentBills().filter {it.installmentId==plan.id&&it.status=="Active"}.sortedBy {it.due}
                val corrected=remaining.map {it to CreditEngine.Part(LocalDate.parse(it.due),it.principalAmount,20000,it.feeAmount)}
                val correctedLatch=CountDownLatch(2)
                scenario.onActivity {repeat(2){vm.correctReviewedUnpaid(current,corrected,"Fixed interest","0",CreditEngine.encode(parts),requests[2]){correctedLatch.countDown()}}}
                assertTrue(correctedLatch.await(15,TimeUnit.SECONDS))
                assertEquals(3,vm.db.ledger().currentInstallments().single {it.id==plan.id}.scheduleVersion)
                assertEquals(paidRow,vm.db.ledger().bill(bill.id))
                assertEquals(paidEntries,vm.db.ledger().currentEntries().filter {it.billId==bill.id})
                assertEquals(3,vm.db.agentState().commits().count {it.requestId in requests})
                // Deletion review binds the version displayed, rather than deleting a later edit.
                val expense=Entry(id="plan-review-expense",account=bank.id,amount=50000)
                vm.db.ledger().put(expense.copy(amount=60000))
                scenario.onActivity {vm.deleteReviewed(expense,requests[3]){}}
                withTimeout(10000){while(vm.actionError.value==null)delay(25)}
                assertFalse(vm.db.ledger().entry(expense.id)!!.deleted)
                assertNull(vm.db.agentState().commit(requests[3]))
                val deleted=CountDownLatch(2)
                scenario.onActivity {repeat(2){vm.deleteReviewed(expense.copy(amount=60000),requests[3]){deleted.countDown()}}}
                assertTrue(deleted.await(15,TimeUnit.SECONDS))
                assertTrue(vm.db.ledger().entry(expense.id)!!.deleted)
                assertEquals(1,vm.db.agentState().commits().count {it.requestId==requests[3]})
            } finally {
                val dao=vm.db.ledger();val sql=vm.db.openHelper.writableDatabase
                (requests+"bill-payment-${plan.id}-v2-1").forEach {sql.execSQL("DELETE FROM ai_commit_log WHERE requestId=?",arrayOf(it))}
                dao.currentEntries().filter {it.account==bank.id}.forEach {dao.removeEntryPermanently(it.id)}
                dao.currentBills().filter {it.installmentId==plan.id}.forEach {dao.removeBill(it.id)}
                dao.removePlanHistory(plan.id);dao.removeInstallment(plan.id)
                sql.execSQL("DELETE FROM accounts WHERE id=?",arrayOf(bank.id))
            }
        }
    }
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
