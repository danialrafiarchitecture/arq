package com.ledgerai.personal

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
class V023CreditFlowTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    @Test fun purchaseRevisionStatementPaymentAndUnpaidCorrection() {
        val vm=ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(20000){vm.ready.value}
        var done=false
        fun act(action:(()->Unit)->Unit){done=false;compose.runOnIdle {vm.message.value=null;action {done=true}};compose.waitUntil(15000){done}}
        val suffix=System.currentTimeMillis().toString()
        val bank=Account(id="v023-bank-$suffix",name="V023 bank $suffix",opening=1000000)
        val credit=Account(id="v023-credit-$suffix",name="V023 GoPayLater $suffix",type="Credit",statementDay=15,dueDay=1)
        act {vm.save(bank,it)};act {vm.save(credit,it)}
        compose.waitUntil(10000){vm.accounts.value.any {it.id==credit.id}}
        val purchase=Entry(id="v023-purchase-$suffix",account=credit.id,merchant="McDonald's QA",category="Food & Dining",amount=200000,date="2026-09-20")
        act {vm.save(purchase,installment=InstallmentDraft(3,0,LocalDate.of(2026,11,1),bank.id,"Monthly flat","2.5"),onDone=it)}
        compose.waitUntil(10000){vm.installments.value.any {it.originEntry==purchase.id}}
        var plan=vm.installments.value.first {it.originEntry==purchase.id}
        compose.waitUntil(10000){vm.bills.value.count {it.installmentId==plan.id}==3}
        assertEquals("2026-10-15",plan.statementDate)
        assertEquals(listOf(71667L,71667L,71666L),vm.bills.value.filter {it.installmentId==plan.id}.sortedBy {it.due}.map {it.amount})
        val revised=CreditEngine.schedule(200000,3,LocalDate.of(2026,11,1),"Monthly flat","3")
        act {vm.revisePlan(plan,revised,bank.id,"Monthly flat","3",CreditEngine.encode(revised),it)}
        compose.waitUntil(10000){vm.installments.value.first {it.id==plan.id}.scheduleVersion==2 && vm.bills.value.filter {it.installmentId==plan.id && it.status=="Active"}.sumOf {it.amount}==218000L}
        plan=vm.installments.value.first {it.id==plan.id}
        assertEquals(218000L,vm.bills.value.filter {it.installmentId==plan.id && it.status=="Active"}.sumOf {it.amount})
        act {vm.payCreditStatement(credit.id,"2026-11-01",bank.id,72667,it)}
        compose.waitUntil(10000){vm.bills.value.any {it.installmentId==plan.id && it.status=="Paid"} && Finance.balance(credit,vm.entries.value)==-133333L}
        val paid=vm.bills.value.single {it.installmentId==plan.id && it.status=="Paid"}
        assertEquals(-133333L,Finance.balance(credit,vm.entries.value))
        assertEquals(927333L,Finance.balance(bank,vm.entries.value))
        assertEquals(206000L,vm.entries.value.filter {it.account in listOf(bank.id,credit.id) && it.type=="Expense"}.sumOf {it.amount})
        val active=vm.bills.value.filter {it.installmentId==plan.id && it.status=="Active"}.sortedBy {it.due}
        val correction=active.map {it to CreditEngine.Part(LocalDate.parse(it.due),it.principalAmount,it.interestAmount,100)}
        act {vm.correctUnpaid(plan,correction,it)}
        compose.waitUntil(10000){vm.bills.value.any {it.id==active.first().id && it.feeAmount==100L}}
        assertEquals(paid,vm.bills.value.first {it.id==paid.id})
        assertEquals(72667L,BillOccurrences.summary(vm.bills.value.filter {it.loanAccount==credit.id},YearMonth.of(2026,11)).paid)
        // Duplicate statement payment is rejected without a second ledger event.
        compose.runOnIdle {vm.payCreditStatement(credit.id,"2026-11-01",bank.id,72667){}}
        compose.waitUntil(10000){vm.message.value?.contains("Statement changed")==true}
        assertEquals(1,vm.entries.value.count {it.id=="installment-principal-${paid.id}"})
        val wallet=Account(id="v023-wallet-$suffix",name="V023 wallet $suffix",type="E-wallet")
        act {vm.save(wallet,it)};compose.waitUntil(10000){vm.accounts.value.any {it.id==wallet.id}}
        val transfer=Entry(id="v023-transfer-$suffix",type="Transfer",amount=100000,account=bank.id,destination=wallet.id,transferFee=2500)
        act {vm.save(transfer,onDone=it)}
        compose.waitUntil(10000){vm.entries.value.any {it.id=="transfer-fee-${transfer.id}"}}
        assertEquals(824833L,Finance.balance(bank,vm.entries.value));assertEquals(100000L,Finance.balance(wallet,vm.entries.value))
        act {vm.delete(transfer,it)};compose.waitUntil(10000){vm.entries.value.none {it.id=="transfer-fee-${transfer.id}"}}
        assertEquals(927333L,Finance.balance(bank,vm.entries.value))
        val linkedBillIds=vm.bills.value.filter {it.installmentId==plan.id}.map {it.id}.toSet()
        val linkedEntryIds=vm.entries.value.filter {it.id==purchase.id || it.billId in linkedBillIds}.map {it.id}.toSet()
        assertTrue(linkedEntryIds.size>1)
        act {vm.deleteLoanPlan(vm.installments.value.first {p->p.id==plan.id},it)}
        compose.waitUntil(10000){vm.installments.value.none {it.id==plan.id} && vm.bills.value.none {it.installmentId==plan.id} && vm.entries.value.none {it.id in linkedEntryIds}}
        assertEquals(0L,Finance.balance(credit,vm.entries.value))
        assertEquals(bank.opening,Finance.balance(bank,vm.entries.value))
        compose.runOnIdle {vm.run {vm.syncCreditBills(setOf(credit.id))}}
        compose.waitForIdle()
        assertFalse(vm.bills.value.any {it.loanAccount==credit.id && it.status=="Active"})
    }
}
