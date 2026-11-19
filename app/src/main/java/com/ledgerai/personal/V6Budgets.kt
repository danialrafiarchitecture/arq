package com.ledgerai.personal

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.*
import java.time.format.DateTimeFormatter

/** V6 envelope screens backed by monthly budgets and the existing allocation ledger. */
@Composable fun BudgetScreen(vm:LedgerViewModel,add:()->Unit,ask:()->Unit={}) {
    val budgets by vm.budgets.collectAsState();val entries by vm.entries.collectAsState()
    val moves by vm.allocations.collectAsState();val hidden by vm.hidden.collectAsState()
    val metrics by vm.homeMetrics.collectAsState()
    var month by remember {mutableStateOf(YearMonth.now())}
    LaunchedEffect(month) { vm.aiPeriod("Monthly Budgets",month) }
    var detail by remember {mutableStateOf<String?>(null)};var edit by remember {mutableStateOf<Budget?>(null)}
    var create by remember {mutableStateOf(false)};var moving by remember {mutableStateOf(false)};var history by remember {mutableStateOf(false)}
    val computed by produceState<List<Finance.BudgetMonth>?>(null,budgets,entries,month,metrics.ready){value=null;if(month!=YearMonth.now()||!metrics.ready)value=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default){Finance.budgetMonths(budgets,entries,month)}}
    val active=if(month==YearMonth.now()&&metrics.ready)metrics.budgets else computed.orEmpty()
    val available=active.sumOf {it.available};val spent=active.sumOf {it.spent}
    PageTitle(v6Text("Anggaran bulanan","Monthly budget"),"")
    val next = YearMonth.now().plusMonths(1)
    val months = (-6L..0L).map { YearMonth.now().plusMonths(it) } + listOf(next).filter { budgets.any { row -> row.month == it.toString() } }
    MonthPicker(month,months){month=it}
    GradientSummaryCard(v6Text("Sisa anggaran","Budget remaining"),hidden,{vm.setting("hidden",!hidden)}){
        V6MoneyText(visibleMoney(hidden,available-spent),fontSize=32.sp,fontWeight=FontWeight.SemiBold)
        V6BudgetTrack(spent,available)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
            Text(v6Text("${visibleMoney(hidden,spent)} terpakai","${visibleMoney(hidden,spent)} used"),fontSize=9.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Text(v6Text("dari ${visibleMoney(hidden,available)}","of ${visibleMoney(hidden,available)}"),fontSize=9.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (month <= YearMonth.now()) V6Section(v6Text("Alokasi kategori","Category allocations"),v6Text("+ Alokasi","+ Allocate")){create=true}
    else V6Section(v6Text("Alokasi yang direncanakan","Planned allocations"))
    if(active.isEmpty())Empty(v6Text("Belum ada alokasi","No allocations yet"),v6Text("Alokasikan dana untuk kategori pilihanmu.","Allocate funds to a category."))
    active.firstOrNull()?.let {V6Envelope(it,hidden,true){detail=it.category}}
    active.drop(1).chunked(2).forEach {row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
        row.forEach {b->Box(Modifier.weight(1f)){V6Envelope(b,hidden,false){detail=b.category}}}
    }}
    V6MenuGroup {
        V6Link(v6Text("Pindah alokasi","Move allocation"),CoolIcons.Forward,v6Text("Antar kategori","Between categories")){moving=true}
        V6Link(v6Text("Rollover & metode","Rollover & method"),CoolIcons.Calendar){vm.requestedPage.value="Budget method"}
        V6Link(v6Text("Riwayat alokasi","Allocation history"),CoolIcons.File){history=true}
    }

    NativeOpportunities.find(emptyList(),active,month,LocalDate.now()).firstOrNull()?.let { opportunity ->
        V6Link(v6Text("Melebihi anggaran","Over budget"),CoolIcons.Wallet,UiCopy.text(opportunity.label),visibleMoney(hidden,opportunity.amount)) {
            detail = opportunity.label
        }
    }
    BudgetPlanLinks(vm)
    if(create)BudgetDialog(vm,null,{create=false},month)
    edit?.let {BudgetDialog(vm,it,{edit=null},month)}
    detail?.let {category->active.firstOrNull {it.category==category}?.let {b->
        Form(UiCopy.text(category),{detail=null},fullScreen=true,footer={SaveButton(v6Text("Sesuaikan alokasi","Adjust allocation")){edit=b.allocation?:Budget(category=b.category,month=month.toString(),rollover=b.rollover)}}){
            GradientSummaryCard(v6Text("Tersisa","Remaining"),hidden,{vm.setting("hidden",!hidden)},V6SummaryTone.Straw){V6MoneyText(visibleMoney(hidden,b.remaining),fontSize=32.sp,fontWeight=FontWeight.SemiBold);V6BudgetTrack(b.spent,b.available)}
            V6DetailLine(v6Text("Dialokasikan","Assigned"),visibleMoney(hidden,b.assigned))
            if(b.carried!=0L)V6DetailLine(v6Text("Dibawa dari bulan lalu","Carried forward"),visibleMoney(hidden,b.carried))
            V6DetailLine(v6Text("Pengeluaran bruto","Gross expenses"),visibleMoney(hidden,b.spent))
            V6Section(v6Text("Aktivitas kategori","Category activity"))
            val rows=entries.filter {!it.deleted&&it.type=="Expense"&&it.date.startsWith(month.toString())&&it.date<=LocalDate.now().toString()&&(Taxonomy.canonical(it.category)==category||it.splits.split(';').any {p->Taxonomy.canonical(p.substringBefore('|'))==category})}
            rows.forEach {entry->EntryRow(entry,vm.accounts.value,hidden){vm.openEntry(entry.id);detail=null}}
            if(rows.isEmpty())Caption(v6Text("Belum ada pengeluaran.","No expenses yet."))
        }
    }}
    if(history)Form(v6Text("Riwayat alokasi","Allocation history"),{history=false},fullScreen=true){
        MonthPicker(month,(-12L..0L).map {YearMonth.now().plusMonths(it)}){month=it}
        val rows=moves.filter {it.date.startsWith(month.toString())}.sortedByDescending {it.date}
        rows.forEach {a->Panel {
            Text(LocalDate.parse(a.date).format(DateTimeFormatter.ofPattern("d MMMM").withLocale(UiCopy.locale)),fontSize=9.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${UiCopy.text(a.source)} → ${UiCopy.text(a.destination)}",fontSize=13.sp,fontWeight=FontWeight.SemiBold)
            V6MoneyText(visibleMoney(hidden,a.amount),fontSize=20.sp,fontWeight=FontWeight.SemiBold)
        }}
        if(rows.isEmpty())Empty(v6Text("Belum ada perpindahan","No allocation moves"),v6Text("Perpindahan alokasi yang tercatat muncul di sini.","Recorded allocation moves appear here."))
    }
    if(moving)V6MoveAllocation(vm,active,month){moving=false}
}

@Composable fun V6BudgetTrack(spent:Long,limit:Long) {
    val target=if(limit>0)(spent.toFloat()/limit).coerceIn(0f,1f)else 0f
    val progress by animateFloatAsState(target,tween(if(LocalV6ReduceMotion.current)0 else 700,easing=V6Ease),label="budget usage")
    Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline)){
        if(progress>0f)Box(Modifier.fillMaxHeight().fillMaxWidth(progress).background(if(spent>limit)MaterialTheme.colorScheme.error else Color(0xFFC4A400),CircleShape))
    }
}

@Composable private fun V6Envelope(b:Finance.BudgetMonth,hidden:Boolean,featured:Boolean,open:()->Unit) {
    val ink=if(featured)BrightCardInk else MaterialTheme.colorScheme.onSurface
    val muted=if(featured)BrightCardMuted else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(open,Modifier.fillMaxWidth().v6BrightSurface(featured),shape=RoundedCornerShape(25.dp),color=if(featured)Color(0xFFE8DCA9)else MaterialTheme.colorScheme.surface,contentColor=ink){
        Column(Modifier.padding(19.dp)){
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){Icon(categoryIcon(b.category),null,Modifier.size(19.dp));Text(UiCopy.text(b.category),Modifier.weight(1f),fontSize=11.sp);Icon(CoolIcons.ChevronRight,null,Modifier.size(14.dp))}
            Spacer(Modifier.height(25.dp));V6MoneyText(visibleMoney(hidden,b.remaining),fontSize=if(featured)27.sp else 20.sp,fontWeight=FontWeight.SemiBold,color=ink)
            Spacer(Modifier.height(5.dp));Text(v6Text("tersisa","remaining"),fontSize=9.sp,color=muted)
            Spacer(Modifier.height(19.dp));V6BudgetTrack(b.spent,b.available);Spacer(Modifier.height(13.dp))
            V6MoneyText("${visibleMoney(hidden,b.spent)} / ${visibleMoney(hidden,b.available)}",fontSize=9.sp,fontWeight=FontWeight.Normal,color=muted)
        }
    }
}

@Composable private fun V6MoveAllocation(vm:LedgerViewModel,active:List<Finance.BudgetMonth>,month:YearMonth,dismiss:()->Unit) {
    val request=remember {uid()};var source by remember {mutableStateOf(active.firstOrNull()?.category.orEmpty())}
    var destination by remember {mutableStateOf(active.getOrNull(1)?.category.orEmpty())};var amount by remember {mutableStateOf("")};var error by remember {mutableStateOf<String?>(null)}
    Form(v6Text("Pindah alokasi","Move allocation"),dismiss,fullScreen=true,footer={SaveButton(v6Text("Pindah alokasi","Move allocation")){
        runCatching {require(month==YearMonth.now()){v6Text("Pilih bulan berjalan untuk memindahkan alokasi.","Select the current month to move allocations.")};vm.moveBudgetReviewed(source,destination,Money.parse(amount),request,dismiss)}.onFailure {error=it.message}
    }}){
        Choice("From",source,active.map {it.category}){source=it}
        Choice("To",destination,active.filter {it.category!=source}.map {it.category}){destination=it}
        TransactionAmountInput(amount){amount=it}
        InlineValidationMessage(error)
    }
}

@Composable fun V6Section(title:String,action:String?=null,click:()->Unit={}) {
    Row(Modifier.fillMaxWidth().padding(top=13.dp,bottom=0.dp),verticalAlignment=Alignment.CenterVertically){Text(title,Modifier.weight(1f),fontSize=16.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-.4).sp);if(action!=null)TextButton(click){Text(action,fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}}
}
@Composable fun V6MenuGroup(content:@Composable ColumnScope.()->Unit) {CompositionLocalProvider(LocalV6InsideMenu provides true){Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface,RoundedCornerShape(25.dp)).padding(horizontal=17.dp,vertical=4.dp),content=content)}}
@Composable fun V6DetailLine(label:String,value:String) {Row(Modifier.fillMaxWidth().heightIn(min=55.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){Text(label,Modifier.weight(1f),fontSize=11.sp,color=if(LocalV6InsideSummary.current)v6SummaryMuted(LocalV6SummaryTone.current)else MaterialTheme.colorScheme.onSurfaceVariant);Text(value,fontSize=12.sp,fontWeight=FontWeight.Medium)}}
