package com.ledgerai.personal

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable fun InstallmentFields(accounts:List<Account>,term:String,setTerm:(String)->Unit,interest:String,setInterest:(String)->Unit,due:String,setDue:(String)->Unit,source:String,setSource:(String)->Unit,principal:Long,method:String="Fixed interest",setMethod:(String)->Unit={},rate:String="0",setRate:(String)->Unit={}) {
    Choice("Months",term,listOf("1","2","3","6","9","12","18","24","36","48","60","120"),setTerm)
    Choice("Interest calculation",method,CreditEngine.methods,setMethod)
    if(method in listOf("Fixed interest","Provider schedule"))Field("Total interest for entire plan · IDR",interest,setInterest)
    else Field(if(method=="Total percentage")"Total plan interest · %" else "Monthly interest · %",rate,setRate)
    DateField("First installment date",due,setDue)
    Choice("Pay installments from",accounts.find {it.id==source}?.name.orEmpty(),accounts.filter {it.type!="Credit"}.map {it.name}){name->setSource(accounts.first {it.name==name}.id)}
    val preview=runCatching {CreditEngine.schedule(principal,term.toInt(),LocalDate.parse(due),method,rate,Money.parse(interest))}.getOrNull()
    if(preview!=null) {
        Panel {Text(UiCopy.text("Repayment preview"),fontWeight=FontWeight.SemiBold);Caption("Principal ${DisplayMoney.format(principal)} + interest ${DisplayMoney.format(preview.sumOf {it.interest})}");Text(UiCopy.text("Total ${DisplayMoney.format(preview.sumOf {it.total})}"),fontWeight=FontWeight.Bold);Caption("${term} monthly payments · first ${DisplayMoney.format(preview.first().total)} · last ${DisplayMoney.format(preview.last().total)}");Caption("${preview.first().due} → ${preview.last().due}")}
        Caption("Monthly flat charges the original principal each month. Monthly reducing uses the remaining principal. Review provider amounts and correct them in Loans.")
    }
}
@Composable fun LegacyInstallmentDialog(vm:LedgerViewModel,initial:InstallmentPlan,dismiss:()->Unit) {
    val accounts by vm.accounts.collectAsState()
    var amount by remember {mutableStateOf(Money.edit(initial.principal))};var term by remember {mutableStateOf("3")};var interest by remember {mutableStateOf("0")};var due by remember {mutableStateOf(initial.firstDue)};var source by remember {mutableStateOf(initial.sourceAccount)};var error by remember {mutableStateOf<String?>(null)}
    Form("Plan installments",dismiss) {
        Text(initial.name,fontWeight=FontWeight.Bold);Field("Principal to convert · IDR",amount,{amount=it})
        InstallmentFields(accounts,term,{term=it},interest,{interest=it},due,{due=it},source,{source=it},runCatching {Money.parse(amount)}.getOrDefault(0))
        ErrorText(error);SaveButton("Create installment plan"){runCatching {vm.saveInstallment(initial.copy(principal=Money.parse(amount),months=term.toInt(),interest=Money.parse(interest),firstDue=LocalDate.parse(due).toString(),sourceAccount=source),dismiss)}.onFailure {error=it.message}}
    }
}
@Composable fun InstallmentBillDialog(vm:LedgerViewModel,bill:Bill,dismiss:()->Unit) {
    val accounts by vm.accounts.collectAsState();val hidden by vm.hidden.collectAsState();var source by remember {mutableStateOf(bill.account)};var confirm by remember {mutableStateOf(false)}
    Form(bill.name,dismiss) {
        Caption("This bill belongs to an installment plan. Deleting that plan also removes its purchase and related payments.")
        TextButton({dismiss();vm.openLoanPlan(bill.installmentId)}){Text(UiCopy.text("Delete this bill from its installment plan"))}
        Text(bill.plan,fontWeight=FontWeight.Bold);Caption("Due ${bill.due} · ${bill.status}")
        Text(visibleMoney(hidden,bill.amount),style=MaterialTheme.typography.headlineMedium)
        Caption("Principal ${visibleMoney(hidden,bill.principalAmount)} · interest ${visibleMoney(hidden,bill.interestAmount)} · fees ${visibleMoney(hidden,bill.feeAmount)}")
        if(bill.status=="Active") {
            Choice("Pay from",accounts.find {it.id==source}?.name.orEmpty(),accounts.filter {it.type!="Credit"}.map {it.name}){n->source=accounts.first {it.name==n}.id}
            if(source!=bill.account)SaveButton("Save payment account"){vm.save(bill.copy(account=source),dismiss)}
            SaveButton("Record installment payment"){confirm=true}
            Caption("Edit unpaid amounts or the monthly rate in the installment plan. Deleting the plan removes all linked bills and transactions.")
        }
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text(UiCopy.text("Record this installment?"))},text={Text("Record ${visibleMoney(hidden,bill.amount)} from ${accounts.find {it.id==bill.account}?.name}. Save a changed payment account first. This records payment; it does not send money to the lender.")},confirmButton={TextButton({vm.pay(bill);confirm=false;dismiss()}){Text(UiCopy.text("Confirm payment"))}},dismissButton={TextButton({confirm=false}){Text(UiCopy.text("Cancel"))}})
}
