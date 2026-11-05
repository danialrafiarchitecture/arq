package com.ledgerai.personal

import androidx.compose.runtime.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.delay

@Composable fun AccountActivity(vm:LedgerViewModel,a:Account) {
    val tx by vm.entries.collectAsState();val accounts by vm.accounts.collectAsState();val hidden by vm.hidden.collectAsState()
    var all by remember {mutableStateOf(false)};var edit by remember {mutableStateOf<Entry?>(null)}
    val rows=tx.filter {it.account==a.id || it.destination==a.id}
    Text(UiCopy.text(if(hidden)"••••" else DisplayMoney.format(Finance.balance(a,tx))),fontSize=28.sp,fontWeight=FontWeight.Bold)
    Caption(if(a.type=="Credit")"Statement day ${a.statementDay} · Due day ${a.dueDay}" else "${a.type} · ${rows.size} linked transactions")
    val month=rows.filter {it.date.startsWith(YearMonth.now().toString())}
    Caption("This month · ${month.size} transactions")
    Section(R.string.ui_recent_transactions_d5ce59d3,if(all)"Show recent" else "View all"){all=!all}
    if(rows.isEmpty())Caption(R.string.ui_no_transactions_for_this_account_yet_81d6052f)
    (if(all)rows else rows.take(5)).forEach {EntryRow(it,accounts,hidden){edit=it}}
    edit?.let {TransactionDialog(vm,it,{edit=null})}
}

@Composable fun BillsScreen(vm:LedgerViewModel,add:()->Unit,ask:()->Unit={}) {
    val bills by vm.bills.collectAsState();val accounts by vm.accounts.collectAsState();val hidden by vm.hidden.collectAsState()
    var month by remember {mutableStateOf(YearMonth.now())};var filter by remember {mutableStateOf("All")}
    var selected by remember {mutableStateOf<Bill?>(null)};var group by remember {mutableStateOf<Pair<String,String>?>(null)}
    PageTitle(R.string.ui_bills_bee8a019,"Services, subscriptions & upcoming payments")
    MonthPicker(month,(-6L..1L).map {YearMonth.now().plusMonths(it)}){month=it}
    val summary=BillOccurrences.summary(bills,month)
    GradientSummaryCard(R.string.ui_this_month_s_bills_a19a3bd0,hidden,{vm.setting("hidden",!hidden)}) {
        Text(visibleMoney(hidden,summary.total),fontSize=30.sp,fontWeight=FontWeight.Bold,color=HeroForeground)
        Text(UiCopy.text("Paid ${visibleMoney(hidden,summary.paid)} · Unpaid ${visibleMoney(hidden,summary.unpaid)}"),fontSize=12.sp,color=HeroForeground)
        if(summary.overdue>0)Text(UiCopy.text("Overdue ${visibleMoney(hidden,summary.overdue)}"),fontSize=12.sp,color=HeroForeground)
    }
    ContextInsight(vm,"Bills",month,ask)
    CircleAdd(R.string.ui_create_bill_2d365094,add)
    val rows=bills.filter {it.due.startsWith(month.toString()) && it.status in listOf("Active","Paid","Paused")}
    val categories=rows.filter {it.loanAccount.isEmpty()}.map {Taxonomy.canonical(it.category)}.distinct()
    PillTabs(listOf("All","Credit bills")+categories,filter){filter=it}
    if(filter in listOf("All","Credit bills"))rows.filter {it.loanAccount.isNotEmpty()}.groupBy {it.loanAccount to it.due}.forEach {(key,parts)->
        val unpaid=parts.filter {it.status=="Active"}.sumOf {it.amount};val name=accounts.firstOrNull {it.id==key.first}?.name?:"Credit account"
        BillPill(parts.first().copy(name=name,amount=parts.sumOf {it.amount},plan="${parts.size} payments · unpaid ${visibleMoney(hidden,unpaid)}",status=if(unpaid>0)"Active" else "Paid"),hidden){group=key}
    }
    rows.filter {it.loanAccount.isEmpty() && (filter=="All" || Taxonomy.canonical(it.category)==filter)}.forEach {b->BillPill(b,hidden){selected=b}}
    if(rows.isEmpty())Empty(R.string.ui_nothing_due_this_month_3716c54f,"Choose another month or add a bill.")
    group?.let {key->Form("${accounts.firstOrNull {it.id==key.first}?.name} · ${key.second}",{group=null}){
        val unpaid=bills.filter {it.loanAccount==key.first && it.due==key.second && it.status=="Active"}
        var source by remember(key){mutableStateOf(unpaid.firstOrNull()?.account.orEmpty())}
        var confirm by remember(key){mutableStateOf(false)}
        if(unpaid.isNotEmpty() && unpaid.all {it.installmentId.isNotBlank()}) {
            Choice(R.string.ui_pay_from_8da1cae8,accounts.firstOrNull {it.id==source}?.name.orEmpty(),accounts.filter {it.type!="Credit"}.map {it.name}){name->source=accounts.first {it.name==name}.id}
            SaveButton("Record full payment · ${visibleMoney(hidden,unpaid.sumOf {it.amount})}"){confirm=true}
            if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text(UiCopy.key(R.string.ui_record_statement_payment_10041ccf))},text={Text(UiCopy.text("Record ${visibleMoney(hidden,unpaid.sumOf {it.amount})} from ${accounts.firstOrNull {it.id==source}?.name}. This records your payment; it does not send money."))},confirmButton={TextButton({vm.payCreditStatement(key.first,key.second,source,unpaid.sumOf {it.amount}){group=null};confirm=false}){Text(UiCopy.key(R.string.ui_confirm_payment_bd6ba5d6))}},dismissButton={TextButton({confirm=false}){Text(UiCopy.key(R.string.ui_cancel_f3a0284d))}})
        }
        bills.filter {it.loanAccount==key.first && it.due==key.second && it.status in listOf("Active","Paid")}.forEach {b->BillPill(b,hidden){selected=b}}
        Caption(R.string.ui_pay_the_full_statement_above_or_open_an_individual_payment_bel_92278b8a)
    }}
    selected?.let {BillDialog(vm,{selected=null},it)}
}

@Composable fun DebtScreen(vm:LedgerViewModel,edit:(Entry)->Unit,ask:()->Unit={}) {
    val tx by vm.entries.collectAsState();val accounts by vm.accounts.collectAsState();val plans by vm.installments.collectAsState();val bills by vm.bills.collectAsState();val hidden by vm.hidden.collectAsState()
    val requestedPlan by vm.requestedPlan.collectAsState()
    var filter by remember {mutableStateOf("Active")};var planning by remember {mutableStateOf<InstallmentPlan?>(null)};var paying by remember {mutableStateOf<Bill?>(null)}
    var selectedPlan by remember {mutableStateOf<InstallmentPlan?>(null)}
    var closing by remember {mutableStateOf<InstallmentPlan?>(null)}
    var closingReminder by remember {mutableStateOf<Account?>(null)}
    LaunchedEffect(requestedPlan,plans) {requestedPlan?.let {id->plans.firstOrNull {it.id==id}?.let {planning=it;vm.requestedPlan.value=null}}}
    PageTitle(R.string.ui_loans_0efc95ec,"Your repayments, clearly planned")
    val creditOwed=accounts.filter {it.type=="Credit"}.sumOf {(-Finance.balance(it,tx)).coerceAtLeast(0)}
    val personalOwed=tx.sumOf {when(it.type){"Borrow"->it.amount;"Repay"->-it.amount;else->0L}}.coerceAtLeast(0)
    val scheduled=bills.filter {it.installmentId.isNotEmpty() && it.status=="Active"}.sumOf {it.amount}
    GradientSummaryCard(R.string.ui_loan_overview_3e4051ca,hidden,{vm.setting("hidden",!hidden)}) {
        Text(visibleMoney(hidden,creditOwed+personalOwed),fontSize=30.sp,fontWeight=FontWeight.Bold,color=HeroForeground)
        Text(UiCopy.text("Outstanding principal · ${plans.count { LoanPresentation.active(it,bills) }} active plans"),fontSize=12.sp,color=HeroForeground)
        Text(UiCopy.text("Upcoming scheduled payments ${visibleMoney(hidden,scheduled)}"),fontSize=12.sp,color=HeroForeground)
    }
    ContextInsight(vm,"Loans",ask=ask)
    PillTabs(listOf("Active","Settled"),filter){filter=it}
    fun show(plan:InstallmentPlan):Boolean {
        return if(filter=="Active") LoanPresentation.active(plan,bills) else LoanPresentation.settledRecently(plan,bills,tx)
    }
    if(filter=="Settled" && plans.none {show(it)})Empty(R.string.ui_no_settled_loans_recently_6ab8b321,"Fully paid plans from the past six months appear here.")
    accounts.filter {it.type=="Credit"}.forEach {a->
        val owed=(-Finance.balance(a,tx)).coerceAtLeast(0)
        val accountPlans=plans.filter {it.loanAccount==a.id && show(it)}
        val reserved=bills.filter {it.loanAccount==a.id && it.installmentId.isNotEmpty() && it.status=="Active"}.sumOf {it.principalAmount}
        if(accountPlans.isNotEmpty() || (filter=="Active" && owed>reserved)) {
            Section(a.name)
            if(filter=="Active" && owed>reserved)Panel {Caption("Unplanned balance · ${visibleMoney(hidden,owed-reserved)}")
                TextButton({planning=InstallmentPlan(name=a.name,loanAccount=a.id,principal=owed-reserved,sourceAccount=accounts.firstOrNull {it.type!="Credit"}?.id.orEmpty(),firstDue=runCatching {CreditEngine.cycle(LocalDate.now(),a.statementDay,a.dueDay).due.toString()}.getOrDefault(LocalDate.now().plusMonths(1).toString()))}){Text(UiCopy.key(R.string.ui_plan_remaining_principal_d0ff51bd))}
                if(bills.any {it.id=="credit-${a.id}" && it.status in listOf("Active","Paused")})TextButton({closingReminder=a}){Text(UiCopy.key(R.string.ui_delete_bill_reminder_fa9b791b))}}
            accountPlans.forEach {plan->PlanCard(plan,bills,hidden){selectedPlan=plan}}
        }
    }
    plans.filter {it.loanAccount.isEmpty() && show(it)}.forEach {plan->PlanCard(plan,bills,hidden){selectedPlan=plan}}
    tx.filter {it.type in listOf("Borrow","Repay","Lend","Collect")}.groupBy {it.merchant.trim().lowercase()}.forEach {(_,rows)->
        val owed=rows.sumOf {when(it.type){"Borrow"->it.amount;"Repay"->-it.amount;else->0L}};val receivable=rows.sumOf {when(it.type){"Lend"->it.amount;"Collect"->-it.amount;else->0L}}
        val name=rows.first().merchant;val reserved=bills.filter {it.status=="Active" && plans.any {p->p.id==it.installmentId && p.counterparty.equals(name,true)}}.sumOf {it.principalAmount}
        if(filter=="Active" && (owed>0 || receivable>0))Panel {Text(UiCopy.text(name),fontWeight=FontWeight.Bold);Caption("You owe ${visibleMoney(hidden,owed)} · Owed to you ${visibleMoney(hidden,receivable)}")
            if(owed>reserved)TextButton({planning=InstallmentPlan(name=name,counterparty=name,principal=owed-reserved,sourceAccount=accounts.firstOrNull {it.type!="Credit"}?.id.orEmpty())}){Text(UiCopy.key(R.string.ui_plan_installments_e19a28ae))}
            rows.take(3).forEach {EntryRow(it,accounts,hidden){edit(it)}}}
    }
    closing?.let {p->PlanDeleteConfirmation(vm,p,{closing=null},{closing=null})}
    selectedPlan?.let {p->
        val parts=bills.filter {it.installmentId==p.id && it.status in listOf("Active","Paid")}.sortedBy {it.due}
        Form(R.string.ui_payment_plan_92d8abc3,{selectedPlan=null}) {
            Text(p.name,fontSize=20.sp,fontWeight=FontWeight.SemiBold)
            Caption("${p.interestMethod} · ${p.months} ${if(p.months==1)"payment" else "payments"}")
            if(p.statementDate.isNotBlank())Caption("Statement ${p.statementDate} · First due ${p.firstDue}")
            Caption("Interest ${visibleMoney(hidden,parts.sumOf {it.interestAmount})} · Fees ${visibleMoney(hidden,parts.sumOf {it.feeAmount})}")
            Caption("Paid ${visibleMoney(hidden,parts.filter {it.status=="Paid"}.sumOf {it.amount})} · Remaining ${visibleMoney(hidden,parts.filter {it.status=="Active"}.sumOf {it.amount})}")
            Section(R.string.ui_payment_schedule_b0faa771)
            parts.forEach {bill->BillPill(bill,hidden){selectedPlan=null;paying=bill}}
            if(parts.isEmpty())Caption(R.string.ui_no_active_or_paid_schedule_rows_remain_for_this_plan_fce517bb)
            OutlinedButton(onClick={selectedPlan=null;planning=p},modifier=Modifier.fillMaxWidth()){Text(UiCopy.key(R.string.ui_edit_payment_plan_85248246))}
            TextButton(onClick={selectedPlan=null;closing=p}){Text(UiCopy.key(R.string.ui_delete_entire_plan_e485864f),color=MaterialTheme.colorScheme.error)}
        }
    }
    closingReminder?.let {a->AlertDialog(onDismissRequest={closingReminder=null},title={Text(UiCopy.key(R.string.ui_delete_bill_reminder_68945207))},text={Text(UiCopy.key(R.string.ui_remove_this_account_s_unassigned_debt_bill_its_outstanding_bal_37ad7ec5))},confirmButton={TextButton({vm.closeOpeningReminder(a){closingReminder=null}}){Text(UiCopy.key(R.string.ui_delete_reminder_eceecae7))}},dismissButton={TextButton({closingReminder=null}){Text(UiCopy.key(R.string.ui_cancel_f3a0284d))}})}
    planning?.let {InstallmentDialog(vm,it){planning=null}};paying?.let {InstallmentBillDialog(vm,it){paying=null}}
}

@Composable private fun PlanCard(plan:InstallmentPlan,bills:List<Bill>,hidden:Boolean,open:()->Unit) {
    val parts=remember(plan,bills){bills.filter {it.installmentId==plan.id && it.status in listOf("Active","Paid")}.sortedBy {it.due}}
    val active=parts.filter {it.status=="Active"};val paid=parts.filter {it.status=="Paid"}
    val total=parts.size.coerceAtLeast(plan.months.coerceAtLeast(1))
    val progress=paid.size.toFloat()/total
    val information=listOf(
        "${plan.interestMethod} · ${plan.months} ${if(plan.months==1)"payment" else "payments"}",
        "Statement ${plan.statementDate.ifBlank {"—"}} · Due ${active.firstOrNull()?.due?:plan.firstDue}",
        if(active.isNotEmpty())"Next ${active.first().due} · ${visibleMoney(hidden,active.first().amount)}" else "All scheduled payments recorded",
        "Interest ${visibleMoney(hidden,parts.sumOf {it.interestAmount})}",
        "Paid ${visibleMoney(hidden,paid.sumOf {it.amount})} · Remaining ${visibleMoney(hidden,active.sumOf {it.amount})}"
    )
    var detail by remember(plan.id){mutableIntStateOf(0)}
    LaunchedEffect(plan.id){while(true){delay(3000);detail=(detail+1)%information.size}}
    Surface(onClick=open,shape=RoundedCornerShape(26.dp),color=MaterialTheme.colorScheme.surface,modifier=Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(68.dp),contentAlignment=Alignment.Center) {
                    CircularProgressIndicator(progress={progress.coerceIn(0f,1f)},modifier=Modifier.fillMaxSize(),strokeWidth=6.dp,color=MaterialTheme.colorScheme.primary,trackColor=MaterialTheme.colorScheme.surfaceVariant)
                    Text(UiCopy.text("${paid.size}/$total"),fontSize=15.sp,fontWeight=FontWeight.Bold)
                }
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                    Text(plan.name,fontSize=17.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(information[detail],fontSize=12.sp,maxLines=2,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(UiCopy.text("${(progress*100).toInt()}% complete"),fontSize=12.sp,fontWeight=FontWeight.Medium)
                }
            }
        }
    }
}
