package com.ledgerai.personal

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable fun InstallmentFields(accounts:List<Account>,term:String,setTerm:(String)->Unit,interest:String,setInterest:(String)->Unit,due:String,setDue:(String)->Unit,source:String,setSource:(String)->Unit,principal:Long,method:String="Fixed interest",setMethod:(String)->Unit={},rate:String="0",setRate:(String)->Unit={}) {
    Choice(R.string.ui_months_2903e695,term,listOf("1","2","3","6","9","12","18","24","36","48","60","120"),setTerm)
    Choice(R.string.ui_interest_calculation_a78bb1b4,method,CreditEngine.methods,setMethod)
    if(method in listOf("Fixed interest","Provider schedule"))Field(R.string.ui_total_interest_for_entire_plan_idr_e7be051b,interest,setInterest)
    else Field(if(method=="Total percentage")"Total plan interest · %" else "Monthly interest · %",rate,setRate)
    DateField(R.string.ui_first_installment_date_220a6b0f,due,setDue)
    Choice(R.string.ui_pay_installments_from_227cba28,accounts.find {it.id==source}?.name.orEmpty(),accounts.filter {it.type!="Credit"}.map {it.name}){name->setSource(accounts.first {it.name==name}.id)}
    val preview=runCatching {CreditEngine.schedule(principal,term.toInt(),LocalDate.parse(due),method,rate,Money.parse(interest))}.getOrNull()
    if(preview!=null) {
        Panel {Text(UiCopy.key(R.string.ui_repayment_preview_9b537636),fontWeight=FontWeight.SemiBold);Caption("Principal ${DisplayMoney.format(principal)} + interest ${DisplayMoney.format(preview.sumOf {it.interest})}");Text(UiCopy.text("Total ${DisplayMoney.format(preview.sumOf {it.total})}"),fontWeight=FontWeight.Bold);Caption("${term} monthly payments · first ${DisplayMoney.format(preview.first().total)} · last ${DisplayMoney.format(preview.last().total)}");Caption("${preview.first().due} → ${preview.last().due}")}
        Caption(R.string.ui_monthly_flat_charges_the_original_principal_each_month_monthly_0c9d5535)
    }
}
@Composable fun LegacyInstallmentDialog(vm:LedgerViewModel,initial:InstallmentPlan,dismiss:()->Unit) {
    val accounts by vm.accounts.collectAsState()
    var amount by remember {mutableStateOf(Money.edit(initial.principal))};var term by remember {mutableStateOf("3")};var interest by remember {mutableStateOf("0")};var due by remember {mutableStateOf(initial.firstDue)};var source by remember {mutableStateOf(initial.sourceAccount)};var error by remember {mutableStateOf<String?>(null)}
    Form(R.string.ui_plan_installments_e19a28ae,dismiss) {
        Text(initial.name,fontWeight=FontWeight.Bold);Field(R.string.ui_principal_to_convert_idr_26688161,amount,{amount=it})
        InstallmentFields(accounts,term,{term=it},interest,{interest=it},due,{due=it},source,{source=it},runCatching {Money.parse(amount)}.getOrDefault(0))
        ErrorText(error);SaveButton(R.string.ui_create_installment_plan_f0ae4296){runCatching {vm.saveInstallment(initial.copy(principal=Money.parse(amount),months=term.toInt(),interest=Money.parse(interest),firstDue=LocalDate.parse(due).toString(),sourceAccount=source),dismiss)}.onFailure {error=it.message}}
    }
}
@Composable fun InstallmentBillDialog(vm:LedgerViewModel,bill:Bill,dismiss:()->Unit) {
    val accounts by vm.accounts.collectAsState();val hidden by vm.hidden.collectAsState();var source by remember {mutableStateOf(bill.account)};var confirm by remember {mutableStateOf(false)}
    Form(bill.name,dismiss) {
        Caption(R.string.ui_this_bill_belongs_to_an_installment_plan_deleting_that_plan_al_3939d240)
        TextButton({dismiss();vm.openLoanPlan(bill.installmentId)}){Text(UiCopy.key(R.string.ui_delete_this_bill_from_its_installment_plan_d2f4d177))}
        Text(UiCopy.text(bill.plan),fontWeight=FontWeight.Bold);Caption("Due ${bill.due} · ${bill.status}")
        Text(visibleMoney(hidden,bill.amount),style=MaterialTheme.typography.headlineMedium)
        Caption("Principal ${visibleMoney(hidden,bill.principalAmount)} · interest ${visibleMoney(hidden,bill.interestAmount)} · fees ${visibleMoney(hidden,bill.feeAmount)}")
        if(bill.status=="Active") {
            Choice(R.string.ui_pay_from_8da1cae8,accounts.find {it.id==source}?.name.orEmpty(),accounts.filter {it.type!="Credit"}.map {it.name}){n->source=accounts.first {it.name==n}.id}
            if(source!=bill.account)SaveButton(R.string.ui_save_payment_account_63f022ad){vm.save(bill.copy(account=source),dismiss)}
            SaveButton(R.string.ui_record_installment_payment_451fc94d){confirm=true}
            Caption(R.string.ui_edit_unpaid_amounts_or_the_monthly_rate_in_the_installment_pla_4ebd39d4)
        }
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text(UiCopy.key(R.string.ui_record_this_installment_92517604))},text={Text(UiCopy.text("Record ${visibleMoney(hidden,bill.amount)} from ${accounts.find {it.id==bill.account}?.name}. Save a changed payment account first. This records payment; it does not send money to the lender."))},confirmButton={TextButton({vm.pay(bill);confirm=false;dismiss()}){Text(UiCopy.key(R.string.ui_confirm_payment_bd6ba5d6))}},dismissButton={TextButton({confirm=false}){Text(UiCopy.key(R.string.ui_cancel_f3a0284d))}})
}
