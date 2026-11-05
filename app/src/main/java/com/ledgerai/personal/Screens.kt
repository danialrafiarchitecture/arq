package com.ledgerai.personal

import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.*
import java.time.format.DateTimeFormatter

@Composable fun AccountsScreen(vm:LedgerViewModel,add:()->Unit,ask:()->Unit={}) {
    val accounts by vm.accounts.collectAsState();val tx by vm.entries.collectAsState();val hidden by vm.hidden.collectAsState();var accountEdit by remember {mutableStateOf<Account?>(null)};var selected by remember {mutableStateOf<Account?>(null)};var statement by remember {mutableStateOf("")};var statementDate by remember {mutableStateOf(LocalDate.now().toString())}
    PageTitle("Accounts","The whole picture")
    val balanceMap=remember(accounts,tx){Finance.balances(accounts,tx)}
    val values=accounts.map {balanceMap[it.id]?:it.opening}
    val activityCounts=remember(accounts,tx){val counts=mutableMapOf<String,Int>();tx.forEach {e->counts[e.account]=(counts[e.account]?:0)+1;if(e.destination.isNotBlank() && e.destination!=e.account)counts[e.destination]=(counts[e.destination]?:0)+1};counts}
    GradientSummaryCard("NET WORTH",hidden,{vm.setting("hidden",!hidden)}) {
        Text(visibleMoney(hidden,Finance.netWorth(accounts,tx)),fontSize=30.sp,fontWeight=FontWeight.Bold,color=HeroForeground)
        Text(UiCopy.text("Account assets ${visibleMoney(hidden,values.filter {it>0}.sum())} · Account liabilities ${visibleMoney(hidden,-values.filter {it<0}.sum())}"),fontSize=12.sp,color=HeroForeground)
    }
    ContextInsight(vm,"Accounts",ask=ask)
    CircleAdd("Create account",add)
    var accountFilter by remember {mutableStateOf("All")}
    PillTabs(listOf("All")+accounts.map {it.type}.distinct(),accountFilter){accountFilter=it}
    accounts.filter {accountFilter=="All" || it.type==accountFilter}.forEach {a->
        Panel(Modifier.clip(RoundedCornerShape(24.dp)).clickable {selected=a;statement="";statementDate=vm.prefs.getString("reconcile-date-${a.id}",LocalDate.now().toString()).orEmpty()}) {
            Row(verticalAlignment=Alignment.CenterVertically){TileIcon(ArqIcons.AccountBalanceWallet);Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Text(a.name,fontWeight=FontWeight.SemiBold);Caption("${a.type} · ${activityCounts[a.id]?:0} entries")};Text(UiCopy.text(if(hidden) "••••" else DisplayMoney.format(balanceMap[a.id]?:a.opening)),fontWeight=FontWeight.SemiBold)}
        }
    }
    accountEdit?.let {AccountDialog(vm,{accountEdit=null},it)}
    selected?.let {a->Form(a.name,{selected=null}){AccountActivity(vm,a);var details by remember {mutableStateOf(false)};TextButton({details=!details}){Text(UiCopy.text(if(details)"Fewer details" else "More Details"))};if(details){TextButton({accountEdit=a;selected=null}){Text(UiCopy.text("Edit account details"))};Caption("Opening ${visibleMoney(hidden,a.opening)} + money in − money out = ${visibleMoney(hidden,Finance.balance(a,tx))}. Internal transfers are included in account balances, not income or expenses.");Caption("Reconcile a bank statement: choose its closing date and enter the balance shown on that statement. This compares records only; it does not schedule interest or change your money.");Field("Statement date · YYYY-MM-DD",statementDate,{statementDate=it;vm.prefs.edit().putString("reconcile-date-${a.id}",it).apply()});Field("Statement balance · IDR",statement,{statement=it});val result=runCatching {val v=Money.parse(statement.removePrefix("-"))*(if(statement.startsWith('-')) -1 else 1);v-Finance.balance(a,tx,LocalDate.parse(statementDate))}.getOrNull();if(result!=null) Text(UiCopy.text("Difference: ${visibleMoney(hidden,result)}"),fontWeight=FontWeight.Bold);Caption("No balancing entry is created automatically. Review your ledger to resolve any difference.")}}}
}
@Composable fun GoalsScreen(vm:LedgerViewModel,add:()->Unit,ask:()->Unit={}) {
    val tx by vm.entries.collectAsState();val goals by vm.goals.collectAsState();var edit by remember {mutableStateOf<Goal?>(null)}
    PageTitle("Worth saving for","Small steps. Meaningful progress."){IconButton(add){Icon(ArqIcons.Add,"Create goal")}}
    val hidden by vm.hidden.collectAsState()
    val saved=remember(goals,tx){goals.sumOf {Finance.goalSaved(it,tx,goals)}};val target=goals.sumOf {it.target}
    GradientSummaryCard("GOALS",hidden,{vm.setting("hidden",!hidden)}){Text(visibleMoney(hidden,saved),fontSize=30.sp,fontWeight=FontWeight.Bold,color=HeroForeground);Text(UiCopy.text("${goals.size} goals · ${visibleMoney(hidden,(target-saved).coerceAtLeast(0))} remaining"),color=HeroForeground,fontSize=12.sp)}
    ContextInsight(vm,"Goals",ask=ask)
    if(goals.isEmpty()) Empty("What's next for you?","An emergency fund, a holiday, or something just for you. Tap + above to start.")
    goals.forEach {GoalCard(it.copy(saved=Finance.goalSaved(it,tx,goals)),hidden){edit=it}}
    edit?.let {GoalDialog(vm,it,{edit=null})}
}
@Composable fun GoalCard(goal:Goal,hidden:Boolean=false,click:()->Unit) {Panel(Modifier.clip(RoundedCornerShape(24.dp)).clickable(onClick=click)){Row(verticalAlignment=Alignment.CenterVertically){TileIcon(ArqIcons.Flag,Mint);Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Text(goal.name,fontWeight=FontWeight.SemiBold);Caption("Target ${LocalDate.parse(goal.due).format(DateTimeFormatter.ofPattern("MMM yyyy").withLocale(UiCopy.locale))}")};Text(UiCopy.text("${if(goal.target>0)goal.saved*100/goal.target else 0}%"),fontWeight=FontWeight.Bold)};LinearProgressIndicator(progress={if(goal.target>0)(goal.saved.toFloat()/goal.target).coerceIn(0f,1f) else 0f},modifier=Modifier.fillMaxWidth().height(6.dp),color=Mint,trackColor=MaterialTheme.colorScheme.surfaceVariant);Caption("${visibleMoney(hidden,goal.saved)} of ${visibleMoney(hidden,goal.target)}");val months=java.time.temporal.ChronoUnit.MONTHS.between(YearMonth.now(),YearMonth.from(LocalDate.parse(goal.due))).coerceAtLeast(1);Caption("${visibleMoney(hidden,((goal.target-goal.saved).coerceAtLeast(0)+months-1)/months)} / month to reach your target")}}

@Composable fun LegacyBillsScreen(vm:LedgerViewModel,add:()->Unit) {
    val bills by vm.bills.collectAsState();val payments by vm.entries.collectAsState();var selected by remember {mutableStateOf<Bill?>(null)}
    PageTitle("Bills","Services, subscriptions & upcoming payments")
    val month=YearMonth.now();val paid=payments.filter {it.billId.isNotEmpty() && it.date.startsWith(month.toString())}.sumOf {it.amount}
    val unpaid=bills.sumOf {b->Finance.occurrences(b,month.atEndOfMonth()).count {YearMonth.from(it)==month}*b.amount}
    Panel {Caption("THIS MONTH'S BILLS");Text(DisplayMoney.format(paid+unpaid),fontSize=30.sp,fontWeight=FontWeight.Bold);Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Caption("Paid ${DisplayMoney.format(paid)}");Caption("Unpaid ${DisplayMoney.format(unpaid)}")}}
    CircleAdd("Create bill",add)
    var categoryFilter by remember {mutableStateOf("All")}
    PillTabs(listOf("All")+bills.map {it.category}.distinct(),categoryFilter){categoryFilter=it}
    if(bills.isEmpty())Empty("Plan what's next","Add a bill or subscription. Tap it any time to edit.")
    bills.filter {categoryFilter=="All" || it.category==categoryFilter}.forEach {bill->BillPill(bill){selected=bill}}
    val history=payments.filter {it.billId.isNotEmpty()}
    if(history.isNotEmpty()){Section("Payment history");Panel {history.take(30).forEach {e->Text(e.merchant,fontWeight=FontWeight.Medium);Caption("${e.date} · ${DisplayMoney.format(e.amount)} · ${e.type}")}}}
    selected?.let {BillDialog(vm,{selected=null},it)}
}

@Composable fun CalendarScreen(vm:LedgerViewModel,edit:(Entry)->Unit) {
    val tx by vm.entries.collectAsState();val bills by vm.bills.collectAsState();val accounts by vm.accounts.collectAsState();var month by remember {mutableStateOf(YearMonth.now())};var selected by remember {mutableStateOf(LocalDate.now())}
    var selectedBill by remember {mutableStateOf<Bill?>(null)}
    selectedBill?.let {BillDialog(vm,{selectedBill=null},it)}
    PageTitle("Your money, day by day","Recorded activity & scheduled bills")
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){IconButton({month=month.minusMonths(1)}){Icon(ArqIcons.ChevronLeft,"Previous month")};Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy").withLocale(UiCopy.locale)));IconButton({month=month.plusMonths(1)}){Icon(ArqIcons.ChevronRight,"Next month")}}
    Panel {Row {listOf("M","T","W","T","F","S","S").forEach {Text(it,Modifier.weight(1f),textAlign=TextAlign.Center,color=MaterialTheme.colorScheme.onSurfaceVariant)}};val offset=month.atDay(1).dayOfWeek.value-1;val count=((offset+month.lengthOfMonth()+6)/7)*7;(0 until count step 7).forEach {start->Row {repeat(7){col->val day=start+col-offset+1;Box(Modifier.weight(1f).height(52.dp),contentAlignment=Alignment.Center){if(day in 1..month.lengthOfMonth()){val date=month.atDay(day);val activity=tx.any {it.date==date.toString()};val due=bills.any {Finance.occurrences(it,month.atEndOfMonth()).contains(date)};Column(Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).background(if(selected==date)MaterialTheme.colorScheme.primary.copy(alpha=.2f) else Color.Transparent,RoundedCornerShape(12.dp)).clickable {selected=date},horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){Text(day.toString(),fontWeight=if(selected==date)FontWeight.Bold else FontWeight.Normal);Text(UiCopy.text(if(activity&&due) "••" else if(activity||due) "•" else ""),fontSize=10.sp,color=if(due)Coral else Mint)}}}}}}}
    Section(selected.format(DateTimeFormatter.ofPattern("d MMMM").withLocale(UiCopy.locale)))
    val rows=tx.filter {it.date==selected.toString()};if(rows.isEmpty())Caption("No recorded transactions on this day.") else Panel {rows.forEach {EntryRow(it,accounts){edit(it)}}}
    bills.filter {Finance.occurrences(it,selected).contains(selected)}.forEach {b->BillPill(b){selectedBill=b}}
}

@Composable fun LegacyDebtScreen(vm:LedgerViewModel,edit:(Entry)->Unit) {
    val tx by vm.entries.collectAsState();val accounts by vm.accounts.collectAsState();val plans by vm.installments.collectAsState();val bills by vm.bills.collectAsState()
    val rows=tx.filter {it.type in listOf("Borrow","Repay","Lend","Collect")}
    var filter by remember {mutableStateOf("All")};var planning by remember {mutableStateOf<InstallmentPlan?>(null)};var cancelling by remember {mutableStateOf<InstallmentPlan?>(null)};var paying by remember {mutableStateOf<Bill?>(null)}
    PageTitle("Loans","Your repayments, clearly planned")
    PillTabs(listOf("All","Active","Settled"),filter){filter=it}
    fun visible(active:Boolean)=filter=="All" || if(active)filter=="Active" else filter=="Settled"
    accounts.filter {it.type=="Credit"}.forEach {a->
        val outstanding=(-Finance.balance(a,tx)).coerceAtLeast(0)
        val reserved=bills.filter {it.loanAccount==a.id && it.installmentId.isNotEmpty() && it.status=="Active"}.sumOf {it.principalAmount}
        if(visible(outstanding>0))Panel {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(a.name,fontWeight=FontWeight.Bold);TileIcon(ArqIcons.AccountBalance)}
            Caption("${a.provider} · ${a.loanKind}");Text(DisplayMoney.format(outstanding),fontSize=28.sp,fontWeight=FontWeight.Bold)
            Caption("Outstanding principal · ${DisplayMoney.format(reserved)} in installment plans")
            Caption("Limit ${DisplayMoney.format(a.creditLimit)} · available ${DisplayMoney.format((a.creditLimit-outstanding).coerceAtLeast(0))}")
            if(outstanding>reserved) {
                TextButton({planning=InstallmentPlan(name=a.name,loanAccount=a.id,sourceAccount=accounts.firstOrNull {it.type!="Credit"}?.id.orEmpty(),principal=outstanding-reserved)}){Text(UiCopy.text("Plan installments"))}
                TextButton({edit(Entry(type="Loan payment",amount=outstanding-reserved,destination=a.id,account=accounts.firstOrNull {it.type!="Credit"}?.id.orEmpty(),merchant=a.name))}){Text(UiCopy.text("Record repayment"))}
            }
        }
    }
    plans.forEach {plan->
        val parts=bills.filter {it.installmentId==plan.id};val active=parts.filter {it.status=="Active"};val paid=parts.filter {it.status=="Paid"}.sumOf {it.principalAmount}
        if(visible(active.isNotEmpty()))Panel {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(plan.name,fontWeight=FontWeight.Bold);TileIcon(ArqIcons.CalendarMonth)}
            Caption(if(active.isNotEmpty())"Active installment plan" else if(parts.any {it.status=="Cancelled"})"Closed · unpaid schedule cancelled" else "Settled")
            Text(DisplayMoney.format(active.sumOf {it.amount}),fontSize=28.sp,fontWeight=FontWeight.Bold)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Caption("Paid principal ${DisplayMoney.format(paid)}");Caption("Term ${plan.months} months")}
            LinearProgressIndicator(progress={(paid.toFloat()/plan.principal.coerceAtLeast(1)).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth(),color=Lavender)
            Caption("Created ${plan.createdDate} · total interest ${DisplayMoney.format(plan.interest)}")
            val next=active.minByOrNull {it.due}
            if(next!=null){Caption("Next ${next.due} · ${DisplayMoney.format(next.amount)}");TextButton({paying=next}){Text(UiCopy.text("Review next payment"))};TextButton({cancelling=plan}){Text(UiCopy.text("Cancel unpaid plan"))}}
        }
    }
    rows.groupBy {it.merchant.trim().lowercase()}.forEach {(_,items)->
        val owe=items.sumOf {when(it.type){"Borrow"->it.amount;"Repay"->-it.amount;else->0L}};val owed=items.sumOf {when(it.type){"Lend"->it.amount;"Collect"->-it.amount;else->0L}}
        val name=items.first().merchant;val reserved=bills.filter {it.status=="Active" && plans.any {p->p.id==it.installmentId && p.counterparty.equals(name.trim(),true)}}.sumOf {it.principalAmount}
        if(visible(owe>0 || owed>0))Panel {Text(UiCopy.text(name),fontWeight=FontWeight.SemiBold);Caption("You owe ${DisplayMoney.format(owe)} · Owed to you ${DisplayMoney.format(owed)}")
            if(owe>reserved)TextButton({planning=InstallmentPlan(name=name,counterparty=name.trim(),principal=owe-reserved,sourceAccount=accounts.firstOrNull {it.type!="Credit"}?.id.orEmpty())}){Text(UiCopy.text("Plan installments"))}
            items.take(5).forEach {EntryRow(it,accounts){edit(it)}}
        }
    }
    if(rows.isEmpty() && accounts.none {it.type=="Credit"})Empty("Nothing owed, nothing pending","Add a credit account or record a Borrow transaction to get started.")
    planning?.let {InstallmentDialog(vm,it){planning=null}};paying?.let {InstallmentBillDialog(vm,it){paying=null}}
    cancelling?.let {plan->AlertDialog(onDismissRequest={cancelling=null},title={Text(UiCopy.text("Cancel unpaid installments?"))},text={Text(UiCopy.text("Paid history stays. Remaining principal is still owed and can be replanned. No cancellation fee is assumed."))},confirmButton={TextButton({vm.cancelInstallment(plan){cancelling=null}}){Text(UiCopy.text("Cancel unpaid plan"))}},dismissButton={TextButton({cancelling=null}){Text(UiCopy.text("Keep plan"))}})}
}
@Composable fun AssistantScreen(vm:LedgerViewModel,review:(Entry)->Unit) {
    val accounts by vm.accounts.collectAsState();val rules by vm.rules.collectAsState();val text by vm.naturalDraft.collectAsState();var error by remember {mutableStateOf<String?>(null)}
    PageTitle("Just put it into words","Private, on-device quick entry")
    Panel {TileIcon(ArqIcons.AutoAwesome);Text(UiCopy.text("What happened today?"),fontSize=22.sp,fontWeight=FontWeight.SemiBold);Caption("Try “Spent 65k on lunch using BCA” or “Moved 500k from BCA to GoPay”.");Field("Describe a transaction",text,{vm.naturalDraft.value=it},false);ErrorText(error);SaveButton("Review transaction"){runCatching {review(Finance.natural(text,accounts,rules))}.onFailure {error=it.message}}}
    Caption("This version uses a local rule-based parser, not a cloud language model. Review the amount, account, date and category before saving. Nothing is uploaded.")
}

@Composable fun LegacyRulesScreen(vm:LedgerViewModel) {
    val rules by vm.rules.collectAsState();val cats by vm.categories.collectAsState();var match by remember {mutableStateOf("")};var category by remember {mutableStateOf("Other")};var newCategory by remember {mutableStateOf("")};var allowSimilar by remember {mutableStateOf(false)}
    PageTitle("Rules","Automatically suggest the right category")
    Panel {Text(UiCopy.text("How a rule works"),fontWeight=FontWeight.Bold);Text(UiCopy.text("If a receipt or Type It description contains your word, arq. suggests the category you choose."));Caption("Example: contains ‘spotify’ → Subscriptions. ‘Monthly Spotify payment’ will then suggest Subscriptions.");Caption("Use a specific merchant name, not broad words such as ‘shop’. Matching ignores capital letters. The first matching rule wins; rules below it are only tried if it does not match.");Caption("Rules apply to new receipt and Type It suggestions. They do not rewrite existing transactions, move money, or override the category you select manually.")}

    Panel {Text("Create a merchant rule",fontWeight=FontWeight.SemiBold);Field("If description contains",match,{match=it});Choice("Use category",category,cats.map {it.name}){category=it};SaveButton("Add rule"){vm.save(Rule(contains=match,category=category)){match=""}};Caption("First matching user rule wins, then built-in keywords. Rules apply to natural-language and scan suggestions; your manual choices always win.")}
    rules.forEach {r->Panel {Text(UiCopy.text("“${r.contains}” → ${r.category}"));TextButton({vm.remove(r)}){Text(UiCopy.text("Remove rule"))}}}
    Section("Categories");Panel {Field("New category",newCategory,{newCategory=it});TextButton({vm.category(newCategory,allowSimilar)}){Text(UiCopy.text("Add category"))};Toggle("Allow a similar name","Exact duplicates remain blocked",allowSimilar){allowSimilar=it};Caption(cats.joinToString(" · "){it.name})}
}
