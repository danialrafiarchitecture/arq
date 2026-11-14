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
    var statusFilter by remember {mutableStateOf("Upcoming")}
    var paymentHistory by remember {mutableStateOf(false)}
    var categoryFilter by remember {mutableStateOf(false)}
    var selected by remember {mutableStateOf<Bill?>(null)};var group by remember {mutableStateOf<Pair<String,String>?>(null)}
    PageTitle(v6Text("Tagihan & recurring","Bills & recurring"),"")
    MonthPicker(month,(-6L..1L).map {YearMonth.now().plusMonths(it)}){month=it}
    val summary=BillOccurrences.summary(bills,month)
    GradientSummaryCard(v6Text("Jatuh tempo bulan ini","Due this month"),hidden,{vm.setting("hidden",!hidden)},tone=V6SummaryTone.Charcoal) {
        Text(visibleMoney(hidden,summary.total),fontSize=30.sp,fontWeight=FontWeight.Bold,color=HeroForeground)
        Text(UiCopy.text("Paid ${visibleMoney(hidden,summary.paid)} · Unpaid ${visibleMoney(hidden,summary.unpaid)}"),fontSize=12.sp,color=HeroForeground)
        if(summary.overdue>0)Text(UiCopy.text("Overdue ${visibleMoney(hidden,summary.overdue)}"),fontSize=12.sp,color=HeroForeground)
    }
    PillTabs(listOf("Upcoming","Paid","Paused"),statusFilter){statusFilter=it}
    val rows=bills.filter {it.due.startsWith(month.toString()) && it.status==when(statusFilter){"Paid"->"Paid";"Paused"->"Paused";else->"Active"}}
    val categories=rows.filter {it.loanAccount.isEmpty()}.map {Taxonomy.canonical(it.category)}.distinct()
    if(filter!="All")TextButton({categoryFilter=true}){Text(UiCopy.text(filter))}
    if(categoryFilter)Form(v6Text("Filter tagihan","Filter bills"),{categoryFilter=false}){Choice("Category",filter,listOf("All","Credit bills")+categories){filter=it;categoryFilter=false}}
    if(filter in listOf("All","Credit bills"))rows.filter {it.loanAccount.isNotEmpty()}.groupBy {it.loanAccount to it.due}.forEach {(key,parts)->
        val unpaid=parts.filter {it.status=="Active"}.sumOf {it.amount};val name=accounts.firstOrNull {it.id==key.first}?.name?:"Credit account"
        V6BillDate(key.second)
        V6BillEvent(parts.first().copy(name=name,amount=parts.sumOf {it.amount},status=if(unpaid>0)"Active"else"Paid"),hidden,v6Text("${parts.size} pembayaran","${parts.size} payments")){group=key}
    }
    rows.filter {it.loanAccount.isEmpty()&&(filter=="All"||Taxonomy.canonical(it.category)==filter)}.groupBy {it.due}.toSortedMap().forEach {(date,parts)->
        V6BillDate(date)
        parts.forEach {b->V6BillEvent(b,hidden,"${accounts.firstOrNull {it.id==b.account}?.name.orEmpty()} · ${UiCopy.text(if(b.status=="Active")b.recurrence else b.status)}"){selected=b}}
    }
    V6MenuGroup {
        V6Link(v6Text("Riwayat pembayaran","Payment history"),CoolIcons.File){paymentHistory=true}
        V6Link(v6Text("Pengingat & kalender","Reminders & calendar"),CoolIcons.Calendar){vm.requestedPage.value="Reminders"}
        V6Link(v6Text("Filter kategori","Category filter"),CoolIcons.Shopping){categoryFilter=true}
    }
    if(paymentHistory)Form(v6Text("Riwayat pembayaran","Payment history"),{paymentHistory=false},fullScreen=true){
        val paid=bills.filter {it.status=="Paid"}.sortedByDescending {it.due}
        if(paid.isEmpty())Empty(v6Text("Belum ada pembayaran","No recorded payments"),v6Text("Pembayaran yang dicatat muncul di sini.","Recorded payments appear here."))
        paid.forEach {b->V6Link(b.name,CoolIcons.Check,b.due,visibleMoney(hidden,b.amount)){selected=b}}
    }
    if(rows.isEmpty())Empty(R.string.ui_nothing_due_this_month_3716c54f,"Choose another month or add a bill.")
    ContextInsight(vm,"Bills",month,ask)
    group?.let {(id,due)->V6CreditStatement(vm,id,due,{group=null}){bill->group=null;selected=bill}}
    selected?.let {V6BillDetail(vm,it){selected=null}}
}

@Composable fun DebtScreen(vm:LedgerViewModel,edit:(Entry)->Unit,requestNew:Boolean=false,onRequestConsumed:()->Unit={},ask:()->Unit={}) {
    val tx by vm.entries.collectAsState();val accounts by vm.accounts.collectAsState();val plans by vm.installments.collectAsState();val bills by vm.bills.collectAsState();val hidden by vm.hidden.collectAsState()
    val requestedPlan by vm.requestedPlan.collectAsState()
    var filter by remember {mutableStateOf("Active")};var planning by remember {mutableStateOf<InstallmentPlan?>(null)};var paying by remember {mutableStateOf<Bill?>(null)}
    var selectedPlan by remember {mutableStateOf<InstallmentPlan?>(null)}
    var createPlan by remember {mutableStateOf(false)};var filterOpen by remember {mutableStateOf(false)}
    var statement by remember {mutableStateOf<Pair<String,String>?>(null)}
    var creditSettings by remember {mutableStateOf<Account?>(null)};var pickCredit by remember {mutableStateOf(false)}
    LaunchedEffect(requestNew){if(requestNew){createPlan=true;onRequestConsumed()}}
    var personalOpen by remember {mutableStateOf(false)}
    var closing by remember {mutableStateOf<InstallmentPlan?>(null)}
    var closingReminder by remember {mutableStateOf<Account?>(null)}
    LaunchedEffect(requestedPlan,plans) {requestedPlan?.let {id->plans.firstOrNull {it.id==id}?.let {selectedPlan=it;vm.requestedPlan.value=null}}}
    PageTitle(v6Text("Kredit & cicilan","Credit & installments"),"")
    val creditOwed=accounts.filter {it.type=="Credit"}.sumOf {(-Finance.balance(it,tx)).coerceAtLeast(0)}
    val personalOwed=tx.sumOf {when(it.type){"Borrow"->it.amount;"Repay"->-it.amount;else->0L}}.coerceAtLeast(0)
    val scheduled=bills.filter {it.installmentId.isNotEmpty() && it.status=="Active"}.sumOf {it.amount}
    val next=bills.filter {it.loanAccount.isNotBlank()&&it.status=="Active"}.minByOrNull {it.due}
    GradientSummaryCard(v6Text("Utang rekening tercatat","Recorded account debt"),hidden,{vm.setting("hidden",!hidden)},tone=V6SummaryTone.Charcoal) {
        V6MoneyText(visibleMoney(hidden,creditOwed),fontSize=32.sp,fontWeight=FontWeight.SemiBold,color=HeroForeground)
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){Icon(CoolIcons.CreditCard,null,Modifier.size(25.dp),tint=HeroForeground);Text(accounts.filter {it.type=="Credit"}.joinToString {it.name}.ifBlank {v6Text("Belum ada rekening kredit","No credit accounts")},fontSize=12.sp,color=HeroForeground)}
        next?.let {Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(v6Text("Jatuh tempo terdekat","Next due date"),fontSize=10.sp,color=Color(0xFFC1C0AB));Text(it.due,fontSize=10.sp,color=HeroForeground)}}
    }
    if(next!=null){
        V6Section(v6Text("Pembayaran berikutnya","Next payment"),"Statement ↗"){statement=next.loanAccount to next.due}
        V6BillEvent(next.copy(amount=bills.filter {it.loanAccount==next.loanAccount&&it.due==next.due&&it.status=="Active"}.sumOf {it.amount}),hidden,"${next.due} · ${accounts.firstOrNull {it.id==next.loanAccount}?.name.orEmpty()}"){statement=next.loanAccount to next.due}
    }
    V6Section(v6Text("Rencana cicilan","Installment plans"),UiCopy.text(filter)+" ⌄"){filterOpen=true}
    if(filterOpen)Form(v6Text("Rencana cicilan","Installment plans"),{filterOpen=false}){V6Link(UiCopy.text("Active"),CoolIcons.Calendar){filter="Active";filterOpen=false};V6Link(UiCopy.text("Settled"),CoolIcons.Check,v6Text("Enam bulan terakhir","Last six months")){filter="Settled";filterOpen=false}}
    fun show(plan:InstallmentPlan):Boolean {
        return if(filter=="Active") LoanPresentation.active(plan,bills) else LoanPresentation.settledRecently(plan,bills,tx)
    }
    if(filter=="Settled" && plans.none {show(it)})Empty(R.string.ui_no_settled_loans_recently_6ab8b321,"Fully paid plans from the past six months appear here.")
    accounts.filter {it.type=="Credit"}.forEach {a->
        val owed=(-Finance.balance(a,tx)).coerceAtLeast(0)
        val accountPlans=plans.filter {it.loanAccount==a.id && show(it)}
        val reserved=bills.filter {it.loanAccount==a.id && it.installmentId.isNotEmpty() && it.status=="Active"}.sumOf {it.principalAmount}
        if(accountPlans.isNotEmpty() || (filter=="Active" && owed>reserved)) {
            if(accounts.count {it.type=="Credit"}>1)Caption(a.name)
            if(filter=="Active" && owed>reserved)Panel {Caption("Unplanned balance · ${visibleMoney(hidden,owed-reserved)}")
                TextButton({planning=InstallmentPlan(name=a.name,loanAccount=a.id,principal=owed-reserved,sourceAccount=accounts.firstOrNull {it.type!="Credit"}?.id.orEmpty(),firstDue=runCatching {CreditEngine.cycle(LocalDate.now(),a.statementDay,a.dueDay).due.toString()}.getOrDefault(LocalDate.now().plusMonths(1).toString()))}){Text(UiCopy.key(R.string.ui_plan_remaining_principal_d0ff51bd))}
                if(bills.any {it.id=="credit-${a.id}" && it.status in listOf("Active","Paused")})TextButton({closingReminder=a}){Text(UiCopy.key(R.string.ui_delete_bill_reminder_fa9b791b))}}
            accountPlans.forEach {plan->V6LoanCard(plan,bills,hidden){selectedPlan=plan}}
        }
    }
    plans.filter {it.loanAccount.isEmpty() && show(it)}.forEach {plan->V6LoanCard(plan,bills,hidden){selectedPlan=plan}}
    V6MenuGroup {
        V6Link(v6Text("Utang & piutang personal","Personal debts & receivables"),CoolIcons.Wallet,value=visibleMoney(hidden,personalOwed)){personalOpen=true}
        V6Link(v6Text("Pengaturan kredit","Credit settings"),CoolIcons.Settings){val choices=accounts.filter {it.type=="Credit"};if(choices.size==1)creditSettings=choices.first()else pickCredit=true}
    }
    ContextInsight(vm,"Loans",ask=ask)
    if(personalOpen)Form(v6Text("Utang & piutang personal","Personal debts & receivables"),{personalOpen=false},fullScreen=true){
        tx.filter {it.type in listOf("Borrow","Repay","Lend","Collect")}.groupBy {it.merchant.trim().lowercase()}.forEach {(_,rows)->
        val owed=rows.sumOf {when(it.type){"Borrow"->it.amount;"Repay"->-it.amount;else->0L}};val receivable=rows.sumOf {when(it.type){"Lend"->it.amount;"Collect"->-it.amount;else->0L}}
        val name=rows.first().merchant;val reserved=bills.filter {it.status=="Active" && plans.any {p->p.id==it.installmentId && p.counterparty.equals(name,true)}}.sumOf {it.principalAmount}
        if(owed>0 || receivable>0)Panel {Text(UiCopy.text(name),fontWeight=FontWeight.Bold);Caption("You owe ${visibleMoney(hidden,owed)} · Owed to you ${visibleMoney(hidden,receivable)}")
            if(owed>reserved)TextButton({planning=InstallmentPlan(name=name,counterparty=name,principal=owed-reserved,sourceAccount=accounts.firstOrNull {it.type!="Credit"}?.id.orEmpty())}){Text(UiCopy.key(R.string.ui_plan_installments_e19a28ae))}
            rows.take(3).forEach {EntryRow(it,accounts,hidden){edit(it)}}}
    }
    }
    if(pickCredit)Form(v6Text("Pilih rekening kredit","Choose credit account"),{pickCredit=false}){accounts.filter {it.type=="Credit"}.forEach {a->V6Link(a.name,CoolIcons.CreditCard){pickCredit=false;creditSettings=a}};if(accounts.none {it.type=="Credit"})V6Link(v6Text("Tambah rekening kredit","Add credit account"),CoolIcons.Add){pickCredit=false;vm.requestedPage.value="Accounts"}}
    creditSettings?.let {V6AccountSettings(vm,it,true){creditSettings=null}}
    statement?.let {(id,due)->V6CreditStatement(vm,id,due,{statement=null}){bill->statement=null;paying=bill}}
    if(createPlan)Form(v6Text("Buat rencana cicilan","Create installment plan"),{createPlan=false}){
        V6Link(v6Text("Pembelian kredit baru","New credit purchase"),CoolIcons.Shopping){createPlan=false;edit(Entry(type="Expense",account=accounts.firstOrNull {it.type=="Credit"}?.id.orEmpty()))}
        V6Link(v6Text("Pinjaman personal baru","New personal loan"),CoolIcons.Wallet){createPlan=false;edit(Entry(type="Borrow",account=accounts.firstOrNull {it.type!="Credit"}?.id.orEmpty()))}
        accounts.filter {it.type=="Credit"}.forEach {a->val reserved=bills.filter {it.loanAccount==a.id&&it.installmentId.isNotBlank()&&it.status=="Active"}.sumOf {it.principalAmount};val free=(-Finance.balance(a,tx)-reserved).coerceAtLeast(0)
            if(free>0)V6Link(a.name,CoolIcons.CreditCard,v6Text("Jadwalkan sisa pokok","Plan remaining principal"),visibleMoney(hidden,free)){createPlan=false;planning=InstallmentPlan(name=a.name,loanAccount=a.id,principal=free,sourceAccount=accounts.firstOrNull {it.type!="Credit"}?.id.orEmpty())}
        }
    }
    closing?.let {p->PlanDeleteConfirmation(vm,p,{closing=null},{closing=null})}
    selectedPlan?.let {p->V6LoanDetail(vm,p,{selectedPlan=null},{selectedPlan=null;planning=p},{selectedPlan=null;closing=p}){bill->selectedPlan=null;paying=bill}}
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
