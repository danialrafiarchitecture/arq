package com.ledgerai.personal

import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.compose.ui.text.font.FontWeight
import java.time.LocalDate
import com.google.gson.Gson

@Composable fun InstallmentDialog(vm:LedgerViewModel,initial:InstallmentPlan,dismiss:()->Unit)=InstallmentDialog(vm,initial,dismiss,null)
@Composable fun InstallmentDialog(vm:LedgerViewModel,initial:InstallmentPlan,dismiss:()->Unit,reviewRequestId:String?) {
    val reviewRequest=remember(initial.id,initial.scheduleVersion){reviewRequestId?:uid()}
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
            if(paid) {Choice(R.string.ui_interest_calculation_a78bb1b4,method,CreditEngine.methods){method=it};Field(R.string.ui_monthly_rate_917d207f,rate,{rate=it});Field(R.string.ui_unpaid_total_interest_idr_e7918332,interest,{interest=it});Caption(R.string.ui_paid_history_is_fixed_recalculate_only_the_remaining_principal_45a57447)}
            else InstallmentFields(accounts,term,{term=it},interest,{interest=it},due,{due=it},source,{source=it},principal,method,{method=it},rate,{rate=it})
            SaveButton(R.string.ui_review_adjust_monthly_amounts_0609e435){runCatching {parts=CreditEngine.schedule(principal,if(paid)active.size else term.toInt(),LocalDate.parse(if(paid)active.first().due else due),method,rate,Money.parse(interest));calculated=parts;invalidFields.clear();manual=true}.onFailure {error=it.message}}
            if(existing && active.isNotEmpty())TextButton({parts=active.map {CreditEngine.Part(LocalDate.parse(it.due),it.principalAmount,it.interestAmount,it.feeAmount)};manual=true}){Text(UiCopy.key(R.string.ui_edit_saved_schedule_67fc8d51))}
        } else {
            Caption(R.string.ui_edit_a_payment_total_to_adjust_interest_or_change_its_individu_e3c571bd)
            parts.forEachIndexed {i,part->key(i){Panel {
                Text(UiCopy.text("Payment ${i+1} · ${part.due}"),fontWeight=FontWeight.SemiBold);if(calculated.getOrNull(i)!=null && calculated[i]!=part)Caption(R.string.ui_manually_adjusted_6154b6de)
                DateField(R.string.ui_due_date_316bb368,part.due.toString()){v->parts=parts.toMutableList().also {it[i]=part.copy(due=LocalDate.parse(v))}}
                fun change(p:CreditEngine.Part){parts=parts.toMutableList().also {it[i]=p}}
                EditableAmount("Principal · IDR",part.principal,{invalidFields["$i-principal"]=it}){change(part.copy(principal=it))}
                EditableAmount("Interest · IDR",part.interest,{invalidFields["$i-interest"]=it}){change(part.copy(interest=it))}
                EditableAmount("Fee · IDR",part.fee,{invalidFields["$i-fee"]=it}){change(part.copy(fee=it))}
                EditableAmount("Total · IDR",part.total,{invalidFields["$i-total"]=it}){v->if(v>=part.principal+part.fee){invalidFields["$i-total"]=false;change(part.copy(interest=v-part.principal-part.fee))}else {invalidFields["$i-total"]=true;error="Total is below principal plus fees. Edit principal first."}}
            }}}
            val difference=principal-parts.sumOf {it.principal}
            Caption("Principal difference: ${DisplayMoney.format(difference)} · Total ${DisplayMoney.format(parts.sumOf {it.total})}")
            if(difference!=0L) {
                TextButton({runCatching {parts=CreditEngine.reconcile(principal,parts,false)}.onFailure {error=it.message}}){Text(UiCopy.key(R.string.ui_apply_to_final_payment_00d52220))}
                TextButton({runCatching {parts=CreditEngine.reconcile(principal,parts,true)}.onFailure {error=it.message}}){Text(UiCopy.key(R.string.ui_distribute_across_remaining_payments_6d7ac943))}
            }
            TextButton({invalidFields.clear();manual=false}){Text(UiCopy.key(R.string.ui_change_rate_or_payment_count_72ad09ba))}
            TextButton({runCatching {require(calculated.isNotEmpty()){"Review a calculated schedule first"};parts=calculated;invalidFields.clear()}.onFailure {error=it.message}}){Text(UiCopy.key(R.string.ui_reset_to_calculated_8c140fba))}
            SaveButton(R.string.ui_save_payment_plan_d83ec038){runCatching {
                require(invalidFields.values.none {it}){"Correct invalid amount fields before saving"};CreditEngine.validate(principal,parts)
                val encoded=CreditEngine.encode(calculated.ifEmpty {parts})
                if(paid)vm.correctReviewedUnpaid(initial,active.zip(parts),method,rate,CreditEngine.encode(CreditEngine.decode(initial.calculatedSchedule).dropLast(active.size)+calculated.ifEmpty {parts}),reviewRequest,dismiss)
                else if(existing)vm.reviseReviewedPlan(initial,parts,source,method,rate,encoded,reviewRequest,dismiss)
                else vm.saveReviewedPlan(initial.copy(months=parts.size,firstDue=parts.first().due.toString(),sourceAccount=source,interestMethod=method,monthlyRate=rate,calculatedSchedule=encoded),parts,reviewRequest,dismiss)
            }.onFailure {error=it.message}}
        }
        ErrorText(error)
        if(existing)TextButton({confirmDelete=true}){Text(UiCopy.key(R.string.ui_delete_entire_plan_e485864f),color=MaterialTheme.colorScheme.error)}
    }
    if(confirmDelete)PlanDeleteConfirmation(vm,initial,{confirmDelete=false},{confirmDelete=false;dismiss()})
}

@Composable private fun EditableAmount(label:String,value:Long,onInvalid:(Boolean)->Unit,onValue:(Long)->Unit) {
    var text by remember {mutableStateOf(Money.edit(value))};var invalid by remember {mutableStateOf(false)}
    LaunchedEffect(value) {if(!invalid && runCatching {Money.parse(text)}.getOrNull()!=value)text=Money.edit(value)}
    Field(label,text,{text=it;val n=runCatching {Money.parse(it)}.getOrNull();invalid=n==null;onInvalid(invalid);if(n!=null)onValue(n)})
    if(invalid)Caption(R.string.ui_enter_an_amount_with_up_to_two_decimals_2f37cf6a)
}
