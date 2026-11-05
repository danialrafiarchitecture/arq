package com.ledgerai.personal

import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.lifecycle.ViewModelProvider
import android.graphics.Bitmap
import java.io.File
import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FinalPolishTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private fun shot(name:String){compose.waitForIdle();Thread.sleep(400);val i=InstrumentationRegistry.getInstrumentation();val bitmap=i.uiAutomation.takeScreenshot();File(i.targetContext.getExternalFilesDir(null),"022-$name.png").outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()}
    @Test fun welcomeAndLockFollowThemeAndActions() {
        var action=""
        compose.runOnUiThread {compose.activity.setContent {LedgerTheme(true){Onboarding({action="create"},{action="demo"},{action="restore"})}}}
        compose.onNodeWithText("Create my first account").performScrollTo().performClick();assertEquals("create",action)
        compose.onNodeWithText("Explore with sample data").performScrollTo().performClick();assertEquals("demo",action)
        compose.onNodeWithText("Restore an existing backup").performScrollTo().performClick();assertEquals("restore",action)
        compose.onNodeWithText("arq.").performScrollTo();shot("welcome-dark")
        compose.runOnUiThread {compose.activity.setContent {LedgerTheme(false){Onboarding({},{},{})}}};shot("welcome-light")
        compose.runOnUiThread {compose.activity.setContent {LedgerTheme(false){LockScreen {action="unlock"}}}}
        compose.onNodeWithText("Unlock arq.").performScrollTo().performClick();assertEquals("unlock",action);shot("lock-light")
        compose.runOnUiThread {compose.activity.setContent {LedgerTheme(true){LockScreen {}}}}
        shot("lock-dark")
    }
    @Test fun monthlySaveMoveAndDuplicateGuard() {
        val vm=ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(20000){vm.ready.value}
        compose.runOnIdle {vm.setting("envelope",false)}
        val category="History QA ${System.currentTimeMillis()}";val now=YearMonth.now();val old=Budget(category=category,month=now.minusMonths(1).toString(),amount=1000,rollover=true)
        var saved=false
        compose.runOnIdle {vm.save(old){saved=true}};compose.waitUntil(10000){saved}
        saved=false;val current=Budget(category=category,month=now.toString(),amount=2000,rollover=true)
        compose.runOnIdle {vm.save(current){saved=true}};compose.waitUntil(10000){saved && vm.budgets.value.any {it.id==current.id}}
        assertEquals(3000L,Finance.budgetMonths(vm.budgets.value,emptyList(),now).first {it.category==category}.available)
        compose.runOnIdle {vm.message.value=null;vm.save(current.copy(id=uid()))}
        compose.waitUntil(10000){vm.message.value?.contains("already has an allocation")==true}
        val other=Budget(category="$category destination",month=now.toString(),amount=0);saved=false
        compose.runOnIdle {vm.message.value=null;vm.save(other){saved=true}};compose.waitUntil(10000){saved && vm.budgets.value.any {it.id==other.id}}
        saved=false;compose.runOnIdle {vm.moveBudget(category,other.category,2500){saved=true}};compose.waitUntil(10000){saved && vm.budgets.value.first {it.id==current.id}.adjustment == -2500L}
        val after=Finance.budgetMonths(vm.budgets.value,emptyList(),now)
        assertEquals(500L,after.first {it.category==category}.remaining);assertEquals(2500L,after.first {it.category==other.category}.remaining)
        assertEquals(1000L,vm.budgets.value.first {it.id==old.id}.amount)
        compose.runOnIdle {vm.remove(old);vm.remove(current);vm.remove(other)}
    }
    @Test fun installmentPurchasePaymentAndCancellationPreservePrincipal() {
        val vm=ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(20000){vm.ready.value}
        val suffix=System.currentTimeMillis().toString()
        val cash=Account(id="plan-cash-$suffix",name="Plan cash $suffix",opening=2000000)
        val credit=Account(id="plan-credit-$suffix",name="Plan credit $suffix",type="Credit")
        var saved=false;compose.runOnIdle {vm.save(cash){saved=true}};compose.waitUntil(10000){saved}
        saved=false;compose.runOnIdle {vm.save(credit){saved=true}};compose.waitUntil(10000){saved && vm.accounts.value.any {it.id==credit.id}}
        val purchase=Entry(account=credit.id,amount=900000,merchant="Plan purchase $suffix",category="Shopping")
        saved=false;compose.runOnIdle {vm.save(purchase,installment=InstallmentDraft(3,90000,java.time.LocalDate.now(),cash.id)){saved=true}}
        compose.waitUntil(10000){saved && vm.installments.value.any {it.originEntry==purchase.id}}
        val plan=vm.installments.value.first {it.originEntry==purchase.id}
        compose.waitUntil(10000){vm.bills.value.count {it.installmentId==plan.id}==3}
        val bills=vm.bills.value.filter {it.installmentId==plan.id};assertEquals(990000L,bills.sumOf {it.amount})
        assertFalse(vm.bills.value.any {it.id=="credit-${credit.id}" && it.status=="Active"})
        val first=bills.minBy {it.due};compose.runOnIdle {vm.pay(first)}
        compose.waitUntil(10000){vm.bills.value.any {it.id==first.id && it.status=="Paid"} && vm.entries.value.any {it.id=="installment-interest-${first.id}"}}
        assertEquals(-600000L,Finance.balance(credit,vm.entries.value));assertEquals(1670000L,Finance.balance(cash,vm.entries.value))
        assertEquals(930000L,Finance.total(vm.entries.value.filter {it.account in listOf(cash.id,credit.id)},"Expense"))
        compose.runOnIdle {vm.message.value=null;vm.pay(first)};compose.waitUntil(10000){vm.message.value?.contains("already been processed")==true}
        assertEquals(1,vm.entries.value.count {it.id=="installment-principal-${first.id}"})
        saved=false;compose.runOnIdle {vm.cancelInstallment(plan){saved=true}};compose.waitUntil(10000){saved && vm.bills.value.any {it.id=="credit-${credit.id}" && it.amount==600000L && it.status=="Active"}}
        compose.runOnIdle {vm.message.value=null}
    }
    @Test fun monthlyAutomationCatchesUpExactlyOnce() {
        val vm=ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(20000){vm.ready.value}
        val suffix=System.currentTimeMillis().toString();val previous=YearMonth.now().minusMonths(1).atDay(1)
        val account=Account(id="monthly-$suffix",name="Monthly test $suffix",opening=1000,monthlyInterest=300,interestTaxBps=2000,adminFee=10,cardFee=5,monthlyEnabled=true,nextPosting=previous.toString(),postingDay=1)
        var done=false
        compose.runOnIdle {vm.run {vm.db.ledger().put(account);ScheduledFinance.postDue(vm.db);ScheduledFinance.postDue(vm.db);done=true}}
        compose.waitUntil(10000){done && vm.entries.value.count {it.account==account.id}==8}
        assertEquals(1450L,Finance.balance(account,vm.entries.value))
        assertEquals(YearMonth.now().plusMonths(1).atDay(1).toString(),vm.accounts.value.first {it.id==account.id}.nextPosting)
    }

    @Test fun accountReconciliationDateAndUpdatedMenus() {
        val vm=ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(20000){vm.ready.value && vm.accounts.value.isNotEmpty()}
        compose.runOnIdle {vm.appearance("Dark");vm.message.value=null}
        compose.onAllNodesWithText("More").onLast().performClick()
        compose.onNodeWithText("Accounts").performScrollTo().performClick();shot("accounts")
        compose.onNodeWithText("BCA").performScrollTo().performClick()
        compose.onNodeWithText("More Details").performScrollTo().performClick()
        compose.onNodeWithText("Statement date").performScrollTo().performClick()
        shot("statement-picker")
        compose.onNodeWithText(java.time.LocalDate.now().withDayOfMonth(15).format(java.time.format.DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy",java.util.Locale.US))).performClick()
        compose.onNodeWithText("Choose date").performClick()
        val selected=java.time.LocalDate.now().withDayOfMonth(15).toString()
        compose.waitUntil(10000){vm.prefs.getString("reconcile-date-${vm.accounts.value.first {it.name=="BCA"}.id}","")==selected}
        compose.onNodeWithContentDescription("Close").performClick()
        compose.waitUntil(5000){compose.onAllNodesWithContentDescription("Close").fetchSemanticsNodes().isEmpty()}
        compose.onNode(hasText("BCA") and hasClickAction()).performScrollTo().performClick()
        compose.onNodeWithText("More Details").performScrollTo().performClick()
        compose.onNodeWithText(java.time.LocalDate.parse(selected).format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy"))).assertExists();shot("statement-date")
        compose.onNodeWithText("Edit account details").performScrollTo().performClick()
        compose.onNodeWithText("More Details").performScrollTo().performClick();compose.onNodeWithText("Monthly interest & fees").performScrollTo().assertExists();shot("account-details")
        compose.onNodeWithContentDescription("Close").performClick()
        compose.onAllNodesWithText("More").onLast().performClick();compose.onNodeWithText("Bills").performScrollTo().performClick();shot("bills-summary")
        compose.onAllNodesWithText("More").onLast().performClick();compose.onNodeWithText("Loans").performScrollTo().performClick();shot("loans")
    }

}
