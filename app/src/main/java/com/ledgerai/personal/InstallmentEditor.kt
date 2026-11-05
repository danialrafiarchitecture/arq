package com.ledgerai.personal

import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.compose.ui.text.font.FontWeight
import java.time.LocalDate
import com.google.gson.Gson

@Composable fun InstallmentDialog(vm:LedgerViewModel,initial:InstallmentPlan,dismiss:()->Unit) {
    val accounts by vm.accounts.collectAsState();val bills by vm.bills.collectAsState();val plans by vm.installments.collectAsState()
    val existing=plans.any {it.id==initial.id};val current=bills.filter {it.installmentId==initial.id && it.status in listOf("Active","Paid")}.sortedBy {it.due}
    val paid=current.any {it.status=="Paid"};val active=current.filter {it.status=="Active"}
    var term by remember {mutableStateOf(initial.months.toString())};var interest by remember {mutableStateOf(Money.edit(initial.interest))}
    var rate by remember {mutableStateOf(initial.monthlyRate)};var method by remember {mutableStateOf(if(existing)initial.interestMethod else "Monthly flat")}
    var due by remember {mutableStateOf(initial.firstDue)};var source by remember {mutableStateOf(initial.sourceAccount)};var error by remember {mutableStateOf<String?>(null)}
    val invalidFields=remember {mutableStateMapOf<String,Boolean>()};var manual by remember {mutableStateOf(false)};var parts by remember {mutableStateOf(active.map {CreditEngine.Part(LocalDate.parse(it.due),it.principalAmount,it.interestAmount,it.feeAmount)})}
    var calculated by remember {mutableStateOf(CreditEngine.decode(initial.calculatedSchedule).let {if(paid)it.takeLast(active.size) else it})}
    var confirmDelete by remember {mutableStateOf(false)}
    val principal=if(paid)active.sumOf {it.principalAmount} else initial.principal
    Form(if(existing)"Edit payment plan" else "Plan installments",dismiss) {
        Text(initial.name,fontWeight=FontWeight.Bold);Caption("Principal ${DisplayMoney.format(initial.principal)}")
        if(initial.statementDate.isNotEmpty())Caption("Statement ${initial.statementDate} · First due ${initial.firstDue}")
        if(!manual) {
            if(paid) {Choice("Interest calculation",method,CreditEngine.methods){method=it};Field("Monthly rate · %",rate,{rate=it});Field("Unpaid total interest · IDR",interest,{interest=it});Caption("Paid history is fixed. Recalculate only the remaining principal.")}
            else InstallmentFields(accounts,term,{term=it},interest,{interest=it},due,{due=it},source,{source=it},principal,method,{method=it},rate,{rate=it})
            SaveButton("Review & adjust monthly amounts"){runCatching {parts=CreditEngine.schedule(principal,if(paid)active.size else term.toInt(),LocalDate.parse(if(paid)active.first().due else due),method,rate,Money.parse(interest));calculated=parts;invalidFields.clear();manual=true}.onFailure {error=it.message}}
            if(existing && active.isNotEmpty())TextButton({parts=active.map {CreditEngine.Part(LocalDate.parse(it.due),it.principalAmount,it.interestAmount,it.feeAmount)};manual=true}){Text(UiCopy.text("Edit saved schedule"))}
        } else {
            Caption("Edit a payment total to adjust interest, or change its individual components. Paid history stays fixed.")
            parts.forEachIndexed {i,part->key(i){Panel {
                Text(UiCopy.text("Payment ${i+1} · ${part.due}"),fontWeight=FontWeight.SemiBold);if(calculated.getOrNull(i)!=null && calculated[i]!=part)Caption("Manually adjusted")
                DateField("Due date",part.due.toString()){v->parts=parts.toMutableList().also {it[i]=part.copy(due=LocalDate.parse(v))}}
                fun change(p:CreditEngine.Part){parts=parts.toMutableList().also {it[i]=p}}
                EditableAmount("Principal · IDR",part.principal,{invalidFields["$i-principal"]=it}){change(part.copy(principal=it))}
                EditableAmount("Interest · IDR",part.interest,{invalidFields["$i-interest"]=it}){change(part.copy(interest=it))}
                EditableAmount("Fee · IDR",part.fee,{invalidFields["$i-fee"]=it}){change(part.copy(fee=it))}
                EditableAmount("Total · IDR",part.total,{invalidFields["$i-total"]=it}){v->if(v>=part.principal+part.fee){invalidFields["$i-total"]=false;change(part.copy(interest=v-part.principal-part.fee))}else {invalidFields["$i-total"]=true;error="Total is below principal plus fees. Edit principal first."}}
            }}}
            val difference=principal-parts.sumOf {it.principal}
            Caption("Principal difference: ${DisplayMoney.format(difference)} · Total ${DisplayMoney.format(parts.sumOf {it.total})}")
            if(difference!=0L) {
                TextButton({runCatching {parts=CreditEngine.reconcile(principal,parts,false)}.onFailure {error=it.message}}){Text(UiCopy.text("Apply to final payment"))}
                TextButton({runCatching {parts=CreditEngine.reconcile(principal,parts,true)}.onFailure {error=it.message}}){Text(UiCopy.text("Distribute across remaining payments"))}
            }
            TextButton({invalidFields.clear();manual=false}){Text(UiCopy.text("Change rate or payment count"))}
            TextButton({runCatching {require(calculated.isNotEmpty()){"Review a calculated schedule first"};parts=calculated;invalidFields.clear()}.onFailure {error=it.message}}){Text(UiCopy.text("Reset to calculated"))}
            SaveButton("Save payment plan"){runCatching {
                require(invalidFields.values.none {it}){"Correct invalid amount fields before saving"};CreditEngine.validate(principal,parts)
                val encoded=CreditEngine.encode(calculated.ifEmpty {parts})
                if(paid)vm.correctUnpaid(initial,active.zip(parts),dismiss,method,rate,CreditEngine.encode(CreditEngine.decode(initial.calculatedSchedule).dropLast(active.size)+calculated.ifEmpty {parts}))
                else if(existing)vm.revisePlan(initial,parts,source,method,rate,encoded,dismiss)
                else vm.saveManualPlan(initial.copy(months=parts.size,firstDue=parts.first().due.toString(),sourceAccount=source,interestMethod=method,monthlyRate=rate,calculatedSchedule=encoded),parts,dismiss)
            }.onFailure {error=it.message}}
        }
        ErrorText(error)
        if(existing)TextButton({confirmDelete=true}){Text(UiCopy.text("Delete entire plan"),color=MaterialTheme.colorScheme.error)}
    }
    if(confirmDelete)PlanDeleteConfirmation(vm,initial,{confirmDelete=false},{confirmDelete=false;dismiss()})
}

@Composable private fun EditableAmount(label:String,value:Long,onInvalid:(Boolean)->Unit,onValue:(Long)->Unit) {
    var text by remember {mutableStateOf(Money.edit(value))};var invalid by remember {mutableStateOf(false)}
    LaunchedEffect(value) {if(!invalid && runCatching {Money.parse(text)}.getOrNull()!=value)text=Money.edit(value)}
    Field(label,text,{text=it;val n=runCatching {Money.parse(it)}.getOrNull();invalid=n==null;onInvalid(invalid);if(n!=null)onValue(n)})
    if(invalid)Caption("Enter an amount with up to two decimals")
}
