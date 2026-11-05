package com.ledgerai.personal

import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class V026InstallmentEntryTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()

    @Test fun newCreditTransactionCreatesPlanAndBillsFromTheTransactionForm() {
        val vm=ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(20000){vm.ready.value}
        val suffix=System.currentTimeMillis().toString()
        val bank=Account(id="direct-bank-$suffix",name="Direct bank $suffix",opening=100000000)
        val credit=Account(id="direct-credit-$suffix",name="Direct credit $suffix",type="Credit",statementDay=15,dueDay=1)
        var done=false
        compose.runOnIdle {vm.save(bank){done=true}};compose.waitUntil(10000){done}
        done=false;compose.runOnIdle {vm.save(credit){done=true}};compose.waitUntil(10000){done && vm.accounts.value.any {it.id==credit.id}}
        compose.runOnIdle {vm.prefs.edit().putString("lastAccount",credit.id).apply()}
        var dismissed=false
        compose.runOnUiThread {compose.activity.setContent {LedgerTheme(true){TransactionDialog(vm,null,{dismissed=true})}}}
        compose.onNodeWithText("Amount · IDR").performTextInput("200000")
        compose.onNodeWithText("Merchant or description").performTextInput("Direct purchase $suffix")
        compose.onNodeWithText("Pay in installments").performScrollTo().performClick()
        compose.onNodeWithText("Repayment preview").performScrollTo().assertExists()
        compose.onNodeWithText("Save transaction & installments").performScrollTo().performClick()
        compose.waitUntil(15000){dismissed && vm.installments.value.any {it.name=="Direct purchase $suffix"}}
        val plan=vm.installments.value.first {it.name=="Direct purchase $suffix"}
        compose.waitUntil(10000){vm.bills.value.count {it.installmentId==plan.id}==3}
        assertEquals(3,plan.months)
        val purchase=vm.entries.value.first {it.id==plan.originEntry && it.account==credit.id}
        compose.runOnUiThread {compose.activity.setContent {LedgerTheme(true){TransactionDialog(vm,purchase,{})}}}
        compose.onNodeWithText("Delete through installment plan").performScrollTo().performClick()
        assertEquals(plan.id,vm.requestedPlan.value)
        assertEquals("Loans",vm.requestedPage.value)
    }

    @Test fun existingUnpaidCreditPurchaseCanBeReplannedFromItsTransaction():Unit {
        val vm=ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(20000){vm.ready.value}
        val suffix=System.currentTimeMillis().toString()
        val bank=Account(id="replan-bank-$suffix",name="Replan bank $suffix",opening=100000000)
        val credit=Account(id="replan-credit-$suffix",name="Replan credit $suffix",type="Credit",statementDay=15,dueDay=1)
        var done=false
        fun act(action:(()->Unit)->Unit){done=false;compose.runOnIdle {action {done=true}};compose.waitUntil(15000){done}}
        act {vm.save(bank,it)};act {vm.save(credit,it)}
        val purchase=Entry(id="replan-purchase-$suffix",account=credit.id,merchant="Replan purchase $suffix",amount=20000000,date="2026-09-20")
        act {vm.save(purchase,onDone=it)}
        compose.waitUntil(10000){vm.installments.value.any {it.originEntry==purchase.id}}
        val old=vm.installments.value.first {it.originEntry==purchase.id}
        assertEquals(1,old.months)
        act {vm.save(purchase,installment=InstallmentDraft(3,0,LocalDate.of(2026,11,1),bank.id,"Monthly flat","2.5"),onDone=it)}
        compose.waitUntil(10000){vm.installments.value.any {it.originEntry==purchase.id && it.id!=old.id} && vm.bills.value.count {b->b.installmentId==old.id}==0}
        val replacement=vm.installments.value.first {it.originEntry==purchase.id}
        assertEquals(3,replacement.months)
        assertEquals(21500000L,vm.bills.value.filter {it.installmentId==replacement.id}.sumOf {it.amount})
        assertEquals(1,vm.entries.value.count {it.id==purchase.id})
    }
}
