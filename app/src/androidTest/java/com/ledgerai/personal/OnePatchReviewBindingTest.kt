package com.ledgerai.personal

import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import java.time.LocalDate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Actual review dispatch -> native commit, without loading a model or touching a user ledger. */
class OnePatchReviewBindingTest {
    private val compose=createAndroidComposeRule<MainActivity>()
    private val setup=object:ExternalResource() {
        override fun before() {
            val context=InstrumentationRegistry.getInstrumentation().targetContext
            check(context.packageName=="com.ledgerai.personal.benchmark")
            context.getSharedPreferences("settings",0).edit().putBoolean("arqAgentV2Enabled",true)
                .putBoolean("aiAutomaticInsights",false).putBoolean("lock",false).putString("language","en").commit()
        }
    }
    @get:Rule val rules:RuleChain=RuleChain.outerRule(setup).around(compose)
    private lateinit var vm:LedgerViewModel
    private val prefix="review-binding-"
    private val bank=Account(id=prefix+"bank",name="Synthetic review bank",opening=100000000)
    private val wallet=Account(id=prefix+"wallet",name="Synthetic review wallet",type="E-wallet",opening=50000000)
    private fun ready() {
        compose.activityRule.scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
        compose.waitUntil(15000){vm.ready.value}
        runBlocking {vm.db.ledger().put(bank);vm.db.ledger().put(wallet);vm.openChatSession()}
        compose.waitUntil(10000){vm.accounts.value.any {it.id==wallet.id}}
        compose.runOnIdle {UiCopy.set(compose.activity,"en")}
    }
    private fun review(p:AiProposal) {
        compose.runOnIdle {
            vm.aiChat.value=vm.aiChat.value+AiChatMessage("arq.","",proposal=p)
            compose.activity.setContent {LedgerTheme(true){AiActionReview(vm,p){}}}
        }
    }
    private fun committed(request:String) {
        compose.waitUntil(15000){runBlocking {vm.db.agentState().commit(request)!=null}||vm.actionError.value!=null}
        assertNull(vm.actionError.value)
        assertNotNull(runBlocking {vm.db.agentState().commit(request)})
    }
    private fun cleanup() {
        compose.runOnIdle {vm.clearAiChat()}
        runBlocking {
            val dao=vm.db.ledger();val sql=vm.db.openHelper.writableDatabase
            dao.currentEntries().filter {it.account in listOf(bank.id,wallet.id)}.forEach {dao.removeEntryPermanently(it.id)}
            dao.currentBills().filter {it.id.startsWith(prefix)||it.installmentId.startsWith(prefix)||it.templateId.startsWith(prefix)}.forEach {dao.removeBill(it.id)}
            dao.currentInstallments().filter {it.id.startsWith(prefix)}.forEach {dao.removePlanHistory(it.id);dao.removeInstallment(it.id)}
            sql.execSQL("DELETE FROM bill_templates WHERE id LIKE ?",arrayOf(prefix+"%"))
            sql.execSQL("DELETE FROM schedule_history WHERE planId LIKE ?",arrayOf(prefix+"%"))
            sql.execSQL("DELETE FROM ai_commit_log WHERE requestId LIKE ? OR entityId LIKE ?",arrayOf(prefix+"%",prefix+"%"))
            listOf(bank,wallet).forEach {sql.execSQL("DELETE FROM accounts WHERE id=?",arrayOf(it.id))}
        }
    }

    @Test fun paidLoanReviewChangesOnlyUnpaidAccountAndDateAndRejectsStaleRows() {
        ready()
        val first=LocalDate.now().plusMonths(1)
        val origin=Entry(id=prefix+"origin",type="Borrow",account=bank.id,amount=30000000,merchant="Synthetic lender")
        val plan=InstallmentPlan(id=prefix+"plan",name="Synthetic retained schedule",counterparty=origin.merchant,
            sourceAccount=bank.id,principal=origin.amount,interest=600000,months=3,firstDue=first.toString(),originEntry=origin.id)
        val parts=CreditEngine.schedule(plan.principal,3,first,"Fixed interest","0",600000).mapIndexed {i,p->p.copy(fee=(i+1)*10000L)}
        try {
            runBlocking {vm.db.ledger().put(origin)}
            val created=CountDownLatch(1)
            compose.runOnIdle {vm.saveReviewedPlan(plan,parts,prefix+"create"){created.countDown()}}
            assertTrue(created.await(15,TimeUnit.SECONDS))
            val firstBill=runBlocking {vm.db.ledger().currentBills().filter {it.installmentId==plan.id}.minBy {it.due}}
            val paid=CountDownLatch(1)
            compose.runOnIdle {vm.pay(firstBill,bank.id,LocalDate.now().toString()){paid.countDown()}}
            assertTrue(paid.await(15,TimeUnit.SECONDS))
            compose.waitUntil(10000){vm.bills.value.any {it.id==firstBill.id&&it.status=="Paid"}}
            val paidRow=runBlocking {vm.db.ledger().bill(firstBill.id)}
            val beforeEntries=runBlocking {vm.db.ledger().currentEntries()}
            val beforePlan=runBlocking {vm.db.ledger().currentInstallments().single {it.id==plan.id}}
            val beforeActive=runBlocking {vm.db.ledger().currentBills().filter {it.installmentId==plan.id&&it.status=="Active"}.sortedBy {it.due}}
            val next=LocalDate.parse(beforeActive.first().due).plusDays(4).toString()
            review(AiProposal(action="loan_edit",targetId=plan.id,requestId=prefix+"plan-edit",account=wallet.id,date=next,changedFields=listOf("source","date")))
            compose.onNodeWithText(wallet.name).assertExists()
            // Account/date-only edits open the saved payment review directly, without recalculating.
            compose.onNodeWithText("Review & adjust monthly amounts").assertDoesNotExist()
            compose.onNodeWithText("Save payment plan").performScrollTo().performClick()
            committed(prefix+"plan-edit")
            val after=runBlocking {vm.db.ledger().currentInstallments().single {it.id==plan.id}}
            val active=runBlocking {vm.db.ledger().currentBills().filter {it.installmentId==plan.id&&it.status=="Active"}.sortedBy {it.due}}
            assertEquals(beforePlan.principal,after.principal);assertEquals(beforePlan.originEntry,after.originEntry)
            assertEquals(beforePlan.months,after.months);assertEquals(beforePlan.firstDue,after.firstDue)
            assertEquals(beforePlan.interest,after.interest);assertEquals(wallet.id,after.sourceAccount)
            assertEquals(next,active.first().due);assertEquals(beforeActive.last().due,active.last().due)
            assertEquals(beforeActive.map {Triple(it.principalAmount,it.interestAmount,it.feeAmount)},active.map {Triple(it.principalAmount,it.interestAmount,it.feeAmount)})
            assertTrue(active.all {it.account==wallet.id})
            assertEquals(paidRow,runBlocking {vm.db.ledger().bill(firstBill.id)})
            assertEquals(beforeEntries,runBlocking {vm.db.ledger().currentEntries()})
            review(AiProposal(action="loan_edit",targetId=plan.id,requestId=prefix+"stale-plan",account=bank.id,changedFields=listOf("source")))
            val secondPaid=CountDownLatch(1)
            compose.runOnIdle {vm.pay(active.first(),wallet.id,LocalDate.now().toString()){secondPaid.countDown()}}
            assertTrue(secondPaid.await(15,TimeUnit.SECONDS))
            compose.waitUntil(10000){vm.bills.value.any {it.id==active.first().id&&it.status=="Paid"}}
            compose.onNodeWithText("Save payment plan").performScrollTo().performClick()
            compose.waitUntil(10000){vm.actionError.value!=null}
            assertNull(runBlocking {vm.db.agentState().commit(prefix+"stale-plan")})
            assertEquals("Paid",runBlocking {vm.db.ledger().bill(active.first().id)!!.status})
        } finally {cleanup()}
    }

    @Test fun futureBillPriceAndBankReviewRetainsHistoryAndBankOnlyEditRetainsFuturePrice() {
        ready()
        val due=LocalDate.now().withDayOfMonth(10)
        val raw=Bill(id=prefix+"service",name="Synthetic recurring service",amount=34900000,account=bank.id,category="Home & Utilities",due=due.toString(),recurrence="Monthly",anchor=10)
        val history=Entry(id=prefix+"old-payment",account=bank.id,amount=32900000,billId=raw.id,date=due.minusMonths(1).toString(),note="Payment for ${due.minusMonths(1)}")
        val effective=due.plusMonths(1).withDayOfMonth(1).toString()
        try {
            runBlocking {vm.db.ledger().put(raw);vm.db.ledger().put(history)}
            compose.waitUntil(10000){vm.bills.value.any {it.id==raw.id}&&vm.categories.value.any {it.name=="Health"}}
            review(AiProposal(action="bill_edit",targetId=raw.id,requestId=prefix+"price",amount="399000",account=wallet.id,category="Health",effectiveFrom=effective,changedFields=listOf("amount","source","category","effectiveFrom")))
            compose.onNodeWithText("Apply").performScrollTo().performClick()
            committed(prefix+"price")
            val dao=vm.db.ledger()
            val current=runBlocking {dao.bill(raw.id)!!}
            val future=runBlocking {dao.currentBills().first {it.templateId==raw.id&&it.due>=effective&&it.status=="Active"}}
            assertEquals(raw.amount,current.amount);assertEquals(bank.id,current.account)
            assertEquals(39900000L,future.amount);assertEquals(wallet.id,future.account);assertEquals("Health",future.category)
            assertEquals(10,LocalDate.parse(future.due).dayOfMonth)
            assertEquals(history,runBlocking {dao.entry(history.id)})
            compose.waitUntil(10000){vm.bills.value.any {it.id==current.id&&it.templateId.isNotBlank()}}
            review(AiProposal(action="bill_edit",targetId=raw.id,requestId=prefix+"bank-only",account=bank.id,effectiveFrom=effective,changedFields=listOf("source","effectiveFrom")))
            compose.onNodeWithText("New amount · IDR").assertDoesNotExist()
            compose.onNodeWithText("Apply").performScrollTo().performClick()
            committed(prefix+"bank-only")
            val updated=runBlocking {dao.currentBills().first {it.templateId==raw.id&&it.due>=effective&&it.status=="Active"}}
            assertEquals(bank.id,updated.account);assertEquals(39900000L,updated.amount);assertEquals("Health",updated.category)
            assertEquals(history,runBlocking {dao.entry(history.id)})
            assertEquals(listOf(history),runBlocking {dao.currentEntries().filter {it.account in listOf(bank.id,wallet.id)}})
            // An external change after opening review must not be silently overwritten.
            review(AiProposal(action="bill_edit",targetId=raw.id,requestId=prefix+"stale-bill",amount="499000",changedFields=listOf("amount")))
            runBlocking {dao.put(current.copy(amount=current.amount+100))}
            compose.waitUntil(10000){vm.bills.value.any {it.id==raw.id&&it.amount==current.amount+100}}
            compose.onNodeWithText("Apply").performScrollTo().performClick()
            compose.waitUntil(10000){vm.actionError.value!=null}
            assertNull(runBlocking {vm.db.agentState().commit(prefix+"stale-bill")})
            assertEquals(current.amount+100,runBlocking {dao.bill(raw.id)!!.amount})
        } finally {cleanup()}
    }

    @Test fun savedTransactionEditRejectsSupersededDraftAndConcurrentLedgerChange() {
        ready()
        val entry=Entry(id=prefix+"expense",account=bank.id,amount=5200000,merchant="Synthetic merchant",category="Food & Dining")
        try {
            runBlocking {vm.db.ledger().put(entry)}
            compose.waitUntil(10000){vm.entries.value.any {it.id==entry.id}}
            val old=AiProposal(action="transaction_edit",targetId=entry.id,requestId=prefix+"obsolete",amount="53000",account=bank.id,merchant=entry.merchant,category=entry.category,changedFields=listOf("amount"))
            val active=old.copy(requestId=prefix+"active",amount="54000")
            review(old)
            compose.runOnIdle {vm.aiChat.value=vm.aiChat.value+AiChatMessage("arq.","",proposal=active)}
            compose.onNodeWithText("Confirm & save").performScrollTo().performClick()
            compose.waitUntil(10000){vm.actionError.value!=null}
            assertEquals(entry,runBlocking {vm.db.ledger().entry(entry.id)})
            assertNull(runBlocking {vm.db.agentState().commit(old.requestId)})
            review(active)
            runBlocking {vm.db.ledger().put(entry.copy(amount=5500000))}
            compose.waitUntil(10000){vm.entries.value.any {it.id==entry.id&&it.amount==5500000L}}
            compose.onNodeWithText("Confirm & save").performScrollTo().performClick()
            compose.waitUntil(10000){vm.actionError.value!=null}
            assertEquals(5500000L,runBlocking {vm.db.ledger().entry(entry.id)!!.amount})
            assertNull(runBlocking {vm.db.agentState().commit(active.requestId)})
            val fresh=active.copy(requestId=prefix+"fresh",amount="56000")
            review(fresh)
            compose.onNodeWithText("Confirm & save").performScrollTo().performClick()
            committed(fresh.requestId)
            compose.waitUntil(10000){fresh.requestId in vm.aiAppliedDrafts.value}
            val stored=runBlocking {vm.db.ledger().entry(entry.id)!!}
            assertEquals(5600000L,stored.amount)
            // Saving a newer review must not reactivate an earlier superseded edit.
            compose.runOnIdle {vm.saveReviewed(stored.copy(amount=5700000),old.requestId,proposal=old,expectedEntry=stored)}
            compose.waitUntil(10000){vm.actionError.value!=null}
            assertNull(runBlocking {vm.db.agentState().commit(old.requestId)})
            assertEquals(stored,runBlocking {vm.db.ledger().entry(entry.id)})
        } finally {cleanup()}
    }
}
