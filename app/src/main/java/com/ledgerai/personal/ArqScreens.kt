package com.ledgerai.personal

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.*
import java.time.*
import java.time.format.DateTimeFormatter

@Composable fun LedgerScreen(vm:LedgerViewModel,edit:(Entry)->Unit,search:()->Unit,settings:()->Unit,add:()->Unit={},ask:()->Unit={}) {
    val index by vm.entryIndex.collectAsState();val accounts by vm.accounts.collectAsState();val hidden by vm.hidden.collectAsState()
    var month by remember {mutableStateOf(YearMonth.now())};var filter by remember {mutableStateOf("All")};var query by androidx.compose.runtime.saveable.rememberSaveable {mutableStateOf("")}
    var visibleCount by remember(month,filter,query){mutableIntStateOf(60)}
    val rows=remember(index,month,filter,query){index.month(month).filter {entry->(filter=="All"||entry.type==filter||(filter=="Savings"&&entry.type=="Savings withdrawal")||(filter=="Loans"&&entry.type in listOf("Borrow","Repay","Lend","Collect","Loan payment")))&&(query.isBlank()||(entry.merchant+" "+entry.category+" "+entry.note).contains(query.trim(),true))}}
    val bottom=v6BottomClearance()
    Box(Modifier.widthIn(max=650.dp).fillMaxSize()){
        LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(start=24.dp,end=24.dp,top=LocalV6ContentInsets.current.calculateTopPadding()+8.dp,bottom=bottom+80.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
            item{PageTitle(UiCopy.text("Transactions"),"")}
            item{Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){MonthPicker(month,index.months){month=it};Spacer(Modifier.weight(1f));Surface(shape=CircleShape,color=MaterialTheme.colorScheme.surface){IconButton(add,Modifier.size(40.dp)){Icon(CoolIcons.Add,UiCopy.key(R.string.ui_add_transaction_86dd29fb),Modifier.size(22.dp))}};Spacer(Modifier.width(8.dp));V6MoneyControls(hidden){vm.setting("hidden",!hidden)}}}
            item{PillTabs(listOf("All","Expense","Income","Refund","Transfer","Savings","Loans"),filter){filter=it}}
            item{ContextInsight(vm,"Transactions",month,ask)}
            if(vm.lastDeleted!=null)item{TextButton({vm.undo()}){Text(UiCopy.key(R.string.ui_undo_last_deletion_9fe4c486))}}
            if(rows.isEmpty())item{Empty(v6Text("Tidak ada transaksi","No transactions"),v6Text("Ubah pencarian, filter, atau bulan.","Change your search, filter or month."))}
            rows.take(visibleCount).groupBy {it.date}.forEach {(date,entries)->
                item(key="date-$date",contentType="date"){Caption(LocalDate.parse(date).format(DateTimeFormatter.ofPattern("d MMMM yyyy").withLocale(UiCopy.locale)))}
                items(entries,key={it.id},contentType={"entry"}){entry->EntryRow(entry,accounts,hidden){edit(entry)}}
            }
            if(rows.size>visibleCount)item{TextButton({visibleCount+=60}){Text(v6Text("Tampilkan lagi","Show more"))}}
        }
        V6EdgeFade(false,Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(bottom+64.dp))
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start=24.dp,end=24.dp,bottom=bottom),contentAlignment=Alignment.Center){V6SearchLauncher(v6Text("Cari transaksi","Search transactions"),Modifier.fillMaxWidth(.86f).widthIn(max=360.dp).testTag("transaction-search-launcher"),search)}

    }
}

@Composable fun TransactionSearch(vm:LedgerViewModel,edit:(Entry)->Unit,back:()->Unit) {
    val tx by vm.entries.collectAsState();val accounts by vm.accounts.collectAsState();val hidden by vm.hidden.collectAsState()
    var query by androidx.compose.runtime.saveable.rememberSaveable {mutableStateOf("")};var account by remember {mutableStateOf("All accounts")};var period by remember {mutableStateOf("This month")};var date by remember {mutableStateOf(LocalDate.now().toString())}
    var recent by remember {mutableStateOf(vm.prefs.getString("recentSearches","").orEmpty().split('\n').filter {it.isNotBlank()})}
    val focus=remember {FocusRequester()};val keyboard=LocalSoftwareKeyboardController.current
    fun record(){if(query.isNotBlank()){recent=(listOf(query.trim())+recent).distinct().take(6);vm.prefs.edit().putString("recentSearches",recent.joinToString("\n")).apply()}}
    LaunchedEffect(Unit){focus.requestFocus();keyboard?.show()}
    val imeOpen=WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current)>0
    BackHandler(enabled=!imeOpen) {back()}
    Column(Modifier.fillMaxSize().padding(top=LocalV6ContentInsets.current.calculateTopPadding()).padding(bottom=v6BottomClearance()).padding(horizontal=24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text(UiCopy.key(R.string.ui_search_transactions_5f98160e),fontSize=24.sp,lineHeight=30.sp,fontWeight=FontWeight.SemiBold)
        Column(Modifier.weight(1f).v6FooterFade().verticalScroll(rememberScrollState()).padding(bottom=48.dp),verticalArrangement=Arrangement.spacedBy(15.dp)) {
            Text(UiCopy.key(R.string.ui_popular_searches_98746cb2),fontWeight=FontWeight.Medium)
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {(listOf("Coffee","Groceries")+accounts.take(2).map {it.name}).forEach {term->OutlinedButton({if(accounts.any {it.name==term})account=term else query=term},shape=CircleShape){Text(term)}}}
            Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Column(Modifier.weight(1f)){Caption(R.string.ui_account_9a4a5c23);Choice("",account,listOf("All accounts")+accounts.map {it.name}){account=it}};Column(Modifier.weight(1f)){Caption(R.string.ui_date_48d609ff);Choice("",period,listOf("This month","Last month","All dates","Pick a date")){period=it}}}
            if(period=="Pick a date")DateField(R.string.ui_transaction_date_75b44081,date){date=it}
            if(query.isBlank()){Text(UiCopy.key(R.string.ui_recent_searches_ea559735),fontWeight=FontWeight.Medium);if(recent.isEmpty())Caption(R.string.ui_your_searches_will_appear_here_a0cbda5c);recent.forEach {term->Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable {query=term}.padding(vertical=8.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)){Icon(ArqIcons.History,null);Text(term,Modifier.weight(1f));Icon(ArqIcons.NorthWest,null)}};if(recent.isNotEmpty())TextButton({recent=emptyList();vm.prefs.edit().remove("recentSearches").apply()}){Text(UiCopy.key(R.string.ui_clear_recent_searches_e9e3b29d))}}
            else {
                val filtered=tx.filter {e->(e.merchant+e.category+e.note+e.amount+DisplayMoney.format(e.amount)).contains(query,true) && (account=="All accounts" || accounts.any {it.name==account&&(it.id==e.account||it.id==e.destination)}) && when(period){"This month"->e.date.startsWith(YearMonth.now().toString());"Last month"->e.date.startsWith(YearMonth.now().minusMonths(1).toString());"Pick a date"->e.date==date;else->true}}
                Text(UiCopy.text("${filtered.size} results"),fontWeight=FontWeight.Medium)
                filtered.take(80).forEach {e->Panel {EntryRow(e,accounts,hidden){record();keyboard?.hide();edit(e)}}}
                if(filtered.size>80)Caption(R.string.ui_showing_the_first_80_matches_refine_your_search_for_more_2d1d5d83)
                if(filtered.isEmpty())Caption(R.string.ui_try_another_word_account_or_date_84ec2d56)
            }
        }
        Box(Modifier.fillMaxWidth().padding(bottom=8.dp),contentAlignment=Alignment.Center){V6SearchField(query,{query=it},UiCopy.key(R.string.ui_search_transactions_5f98160e),Modifier.fillMaxWidth(.86f).widthIn(max=360.dp).testTag("transaction-search-bar"),fieldModifier=Modifier.focusRequester(focus),onSearch={record();keyboard?.hide()})}
    }
}

@Composable fun ReportsScreen(vm:LedgerViewModel,ask:()->Unit={}) {
    val index by vm.entryIndex.collectAsState();val tab by vm.insightTab.collectAsState();val month by vm.insightMonth.collectAsState()
    val hidden by vm.hidden.collectAsState();val accounts by vm.accounts.collectAsState()
    PageTitle(R.string.ui_insight_c347f0cd,"Make sense of your money.")
    val months=remember(index){index.months}
    MonthPicker(month,months){vm.insightMonth.value=it}
    PillTabs(listOf("Overview","Spending","Income"),tab){vm.insightTab.value=it}
    val rows=remember(index,month){index.month(month).filter {it.date<=LocalDate.now().toString()}}
    val income=remember(rows,month){Finance.total(rows,"Income",month)};val expense=remember(rows,month){Finance.total(rows,"Expense",month)}
    if(tab=="Overview") {
        GradientSummaryCard("CASH FLOW",hidden,{vm.setting("hidden",!hidden)}) {
            Text(visibleMoney(hidden,income-expense),color=HeroForeground,fontSize=32.sp,fontWeight=FontWeight.Bold);Caption("Income minus spending · ${month.format(DateTimeFormatter.ofPattern("MMMM").withLocale(UiCopy.locale))}")
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Column{Caption(R.string.ui_income_521c21a9);Text(visibleMoney(hidden,income),color=HeroForeground,fontWeight=FontWeight.Bold)};Column{Caption(R.string.ui_spending_75c24b89);Text(visibleMoney(hidden,expense),fontWeight=FontWeight.Bold)}}
        }
        ContextInsight(vm,"Overview",month,ask)
        Panel {
            Text(UiCopy.key(R.string.ui_income_spending_0df6185d),fontWeight=FontWeight.SemiBold)
            val max=maxOf(income,expense,1)
            listOf(Triple("Income",income,Mint),Triple("Spending",expense,Lavender)).forEach {(label,value,color)->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(UiCopy.text(label));Text(visibleMoney(hidden,value))};LinearProgressIndicator(progress={(value.toFloat()/max).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth().height(10.dp),color=color)}
            Caption(if(income>0)"${String.format(java.util.Locale.US,"%.1f",expense.toDouble()/income*100)}% of income spent" else "Record income to compare your spending with earnings.")
        }
        val prior=month.minusMonths(1);val previous=remember(index,prior){val past=index.month(prior);Finance.total(past,"Income",prior) to Finance.total(past,"Expense",prior)}
        Panel {Text(UiCopy.key(R.string.ui_compared_with_last_month_5252357c),fontWeight=FontWeight.SemiBold);Caption("Income: ${visibleMoney(hidden,income-previous.first)}");Caption("Spending: ${visibleMoney(hidden,expense-previous.second)}");Caption(R.string.ui_net_cash_flow_excludes_transfers_savings_movements_and_loan_pr_51468f88)}
    } else {
        val isIncome=tab=="Income";val total=if(isIncome)income else expense
        val categoryTotals=remember(rows,month,isIncome){Finance.categoryTotals(rows,month,isIncome).toList().sortedByDescending {it.second}}
        val groups=categoryTotals.filter {it.second>0};val chartTotal=groups.sumOf {it.second}.coerceAtLeast(1)
        var selectedCategory by remember(month,tab){mutableStateOf<String?>(null)}
        selectedCategory?.let {name->Form(name,{selectedCategory=null}){Text(visibleMoney(hidden,categoryTotals.firstOrNull {it.first==name}?.second?:0),fontSize=25.sp,fontWeight=FontWeight.Bold);Caption("${month.format(DateTimeFormatter.ofPattern("MMMM yyyy").withLocale(UiCopy.locale))} · ${String.format(java.util.Locale.US,"%.1f%%",(categoryTotals.firstOrNull {it.first==name}?.second?:0).toDouble()/chartTotal*100)}");rows.filter {if(isIncome)Taxonomy.canonical(it.category)==name&&it.type=="Income"else Finance.spent(listOf(it),name,month)!=0L}.take(60).forEach {e->EntryRow(if(isIncome)e else e.copy(amount=kotlin.math.abs(Finance.spent(listOf(e),name,month)),category=name),accounts,hidden){vm.openEntry(e.id);selectedCategory=null}}}}
        val colors=listOf(Lavender,Color(0xFF819247),Color(0xFF606466),Color(0xFFFFE7A9),Color(0xFFB6B7B4))
        Panel {
            CategorySummary(total,groups,isIncome,hidden){selectedCategory=groups.getOrNull(it)?.first}
            categoryTotals.filter {it.second<0}.forEach {Caption("${it.first}: ${visibleMoney(hidden,it.second)} net refund")}
            if(categoryTotals.any {it.second<0})Caption(R.string.ui_donut_shares_show_positive_net_amounts_refunds_are_listed_sepa_55f31c26)
            if(groups.isEmpty())Caption("No ${if(isIncome)"income"else"expenses"} recorded in this month.")
        }
        ContextInsight(vm,if(isIncome)"Income"else"Spending",month,ask)
        Panel {
            Text(UiCopy.text(if(isIncome)"Income trend"else"Spending trend"),fontWeight=FontWeight.SemiBold)
            Caption("Daily ${if(isIncome)"income"else"net spending"} · ${month.format(DateTimeFormatter.ofPattern("MMMM yyyy").withLocale(UiCopy.locale))}")
            val chart=remember(index,month,isIncome){ChartData.month(index.month(month)+index.month(month.minusMonths(1)),month,isIncome)}
            ComparisonChart(chart,currentLabel=month.format(DateTimeFormatter.ofPattern("MMM").withLocale(UiCopy.locale)),previousLabel=month.minusMonths(1).format(DateTimeFormatter.ofPattern("MMM").withLocale(UiCopy.locale)),hidden=hidden)
            
        }
    }
}

@Composable fun LegacyBudgetScreen(vm:LedgerViewModel,add:()->Unit,ask:()->Unit={}) {
    val budgets by vm.budgets.collectAsState();val tx by vm.entries.collectAsState();val bills by vm.bills.collectAsState();val envelope by vm.envelope.collectAsState();val hidden by vm.hidden.collectAsState();val metrics by vm.homeMetrics.collectAsState()
    var month by remember {mutableStateOf(YearMonth.now())};var editing by remember {mutableStateOf<Budget?>(null)};var move by remember {mutableStateOf(false)};var creating by remember {mutableStateOf(false)}
    PageTitle(R.string.ui_monthly_budgets_9067ca93,"Give every category room.")
    MonthPicker(month,(-6L..0L).map {YearMonth.now().plusMonths(it)}){month=it}
    val active=if(month==YearMonth.now() && metrics.ready)metrics.budgets else remember(budgets,tx,month){Finance.budgetMonths(budgets,tx,month)}
    val assigned=active.sumOf {it.available};val spent=active.sumOf {it.spent}
    GradientSummaryCard(R.string.ui_budget_overview_d4c9f95a,hidden,{vm.setting("hidden",!hidden)}) {
        Text(UiCopy.text("${visibleMoney(hidden,assigned-spent)} left"),fontSize=29.sp,fontWeight=FontWeight.Bold,color=HeroForeground)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(UiCopy.text("${visibleMoney(hidden,spent)} of ${visibleMoney(hidden,assigned)} used"),fontSize=12.sp,color=HeroForeground);Text(UiCopy.text(if(assigned>0)"${spent*100/assigned}%"else"—"),color=HeroForeground)}
        LinearProgressIndicator(progress={if(assigned>0)(spent.toFloat()/assigned).coerceIn(0f,1f)else 0f},modifier=Modifier.fillMaxWidth().height(8.dp),color=Lavender)
        Text(UiCopy.text(Finance.budgetStatus(spent,assigned,active.isNotEmpty())),fontSize=12.sp,color=HeroForeground)
    }

    if(envelope)Caption("Available to assign now: ${visibleMoney(hidden,vm.availableToAssign())} · excludes savings and investments. Future allocations are plans, not cash reservations.")
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(UiCopy.key(R.string.ui_categories_6ba95bb5),Modifier.weight(1f),fontSize=19.sp,fontWeight=FontWeight.SemiBold);Surface(shape=CircleShape,color=MaterialTheme.colorScheme.surface){IconButton({creating=true}){Icon(ArqIcons.Add,UiCopy.key(R.string.ui_create_budget_5b9509db))}}}
    if(active.isEmpty())Empty(R.string.ui_no_budget_for_this_month_a9821209,"Tap + to assign a category budget.")
    active.forEach {b->val used=b.spent;Surface(onClick={if(b.allocation!=null)editing=b.allocation else editing=Budget(category=b.category,month=month.toString(),rollover=b.rollover)},shape=RoundedCornerShape(28.dp),color=MaterialTheme.colorScheme.surface,modifier=Modifier.fillMaxWidth()){Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){TileIcon(categoryIcon(b.category),MaterialTheme.colorScheme.onSurfaceVariant);Column(Modifier.weight(1f)){Text(UiCopy.text(b.category),fontSize=14.sp,fontWeight=FontWeight.Medium);Caption("${visibleMoney(hidden,b.remaining)} available");Caption("${visibleMoney(hidden,b.assigned)} assigned · ${visibleMoney(hidden,b.carried)} carried")};Column(Modifier.width(55.dp),horizontalAlignment=Alignment.End,verticalArrangement=Arrangement.spacedBy(8.dp)){Text(UiCopy.text(if(b.available>0)"${used*100/b.available}%"else"—"),fontSize=12.sp);LinearProgressIndicator(progress={if(b.available>0)(used.toFloat()/b.available).coerceIn(0f,1f)else 0f},color=if(used>=b.available)Coral else Lavender,modifier=Modifier.fillMaxWidth())};Icon(ArqIcons.ChevronRight,null)}}}
    val commitment=remember(bills,month){bills.filter {it.status=="Active"}.sumOf {Finance.occurrences(it,month.atEndOfMonth()).count {d->YearMonth.from(d)==month}*it.amount}}
    Caption("${visibleMoney(hidden,commitment)} in scheduled bills this month · unpaid bills are not recorded spending.")
    if(active.size>=2 && month==YearMonth.now())OutlinedButton({move=true},Modifier.fillMaxWidth().height(54.dp),shape=CircleShape){Icon(ArqIcons.Tune,null);Spacer(Modifier.width(12.dp));Text(UiCopy.key(R.string.ui_move_allocation_f37a08c0))}
    if(creating)BudgetDialog(vm,null,{creating=false},month)
    editing?.let {BudgetDialog(vm,it,{editing=null})}
    if(move){val reviewRequest=remember {uid()};var source by remember {mutableStateOf(active.first().category)};var destination by remember {mutableStateOf(active[1].category)};var amount by remember {mutableStateOf("")};var error by remember {mutableStateOf<String?>(null)};Form(R.string.ui_move_allocation_f37a08c0,{move=false}){Choice(R.string.ui_from_264642b6,source,active.map {it.category}){source=it};Choice(R.string.ui_to_c484f65b,destination,active.map {it.category}){destination=it};Field(R.string.ui_amount_idr_a68fbf3c,amount,{amount=it});Caption(R.string.ui_moves_assigned_funds_between_categories_not_between_bank_accou_ee6ca795);ErrorText(error);SaveButton(R.string.ui_move_allocation_f37a08c0){runCatching {vm.moveBudgetReviewed(source,destination,Money.parse(amount),reviewRequest){move=false}}.onFailure {error=it.message}}}}
}
