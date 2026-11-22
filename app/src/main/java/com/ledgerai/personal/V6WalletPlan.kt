package com.ledgerai.personal

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import java.time.*
import java.time.format.DateTimeFormatter

@Composable fun V6Wallet(vm:LedgerViewModel,navigate:(String)->Unit,account:(Account)->Unit,edit:(Entry)->Unit,add:()->Unit,ask:()->Unit) {
    val accounts by vm.accounts.collectAsState();val entries by vm.entries.collectAsState()
    val metrics by vm.homeMetrics.collectAsState();val hidden by vm.hidden.collectAsState();val name by vm.profileName.collectAsState()
    val bills by vm.bills.collectAsState();val plans by vm.installments.collectAsState()
    var selectedBill by remember {mutableStateOf<Bill?>(null)}
    V6Heading("Wallet",v6Text("${if(LocalTime.now().hour<12)"Selamat pagi"else if(LocalTime.now().hour<18)"Selamat siang"else"Selamat malam"}${if(name.isBlank())"."else", $name."}","${if(LocalTime.now().hour<12)"Good morning"else if(LocalTime.now().hour<18)"Good afternoon"else"Good evening"}${if(name.isBlank())"."else", $name."}"))
    val balances=metrics.balances
    val netWorth=remember(accounts,entries){Finance.netWorth(accounts,entries)}
    val cards=accounts.size+2
    var index by remember {mutableIntStateOf(0)}
    val current=index.coerceIn(0,cards-1)
    fun cardColor(card:Int)=when {card==0->Lavender;card==cards-1->Color(0xFFBDAA61);else->when(accounts.getOrNull(card-1)?.type){"Savings"->Color(0xFFCFC8AB);"Credit"->Color(0xFF2B2D24);else->Color(0xFFE8DCA9)}}
    fun cardLabel(card:Int)=when(card){0->"TOTAL NET WORTH";cards-1->"ARQ. INSIGHT";else->accounts.getOrNull(card-1)?.name.orEmpty()}
    V6WalletStack(cards,current,{index=it},::cardColor,::cardLabel){card,modifier,interactive->
        val selected=accounts.getOrNull(card-1)
        val yellow=card==0
        val creditCard=selected?.type=="Credit"
        val cardBrush=when {
            yellow -> Brush.linearGradient(listOf(Color(0xFFF3E283), Color(0xFFE8CA4B)))
            card == cards - 1 -> Brush.linearGradient(listOf(Color(0xFFD0C07E), Color(0xFFBAA860)))
            creditCard -> Brush.linearGradient(listOf(Color(0xFF23251E), Color(0xFF161713)))
            selected?.type == "Savings" -> Brush.linearGradient(listOf(Color(0xFFDAD4BC), Color(0xFFC9C2A4)))
            else -> Brush.linearGradient(listOf(Color(0xFFEDE2BA), Color(0xFFE2D4A0)))
        }
        val cardBorder=if(creditCard)BorderStroke(.5.dp,Color(0xFFE8DCA9).copy(alpha=.18f)) else null
        Surface(onClick={when {yellow->navigate("Accounts");selected!=null->account(selected);else->{vm.insightTab.value="Overview";navigate("Insight")}}},enabled=interactive,modifier=modifier.v6BrightSurface(!creditCard),shape=RoundedCornerShape(28.dp),color=Color.Transparent,border=cardBorder) {
            val ink=if(creditCard)Color(0xFFF4EEDB)else BrightCardInk
            Box(Modifier.fillMaxSize().background(cardBrush)){
            Column(Modifier.fillMaxSize().padding(24.dp),verticalArrangement=Arrangement.SpaceBetween){
                Row(verticalAlignment=Alignment.CenterVertically){Text(if(yellow)"TOTAL NET WORTH"else selected?.name?:v6Text("ARQ. INSIGHT","ARQ. INSIGHT"),Modifier.weight(1f),fontSize=11.sp,letterSpacing=if(yellow).6.sp else 0.sp,fontWeight=FontWeight.Medium,color=ink);Icon(if(card==cards-1)CoolIcons.Sparkles else if(creditCard)CoolIcons.CreditCard else CoolIcons.Wallet,null,tint=ink)}
                Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
                    if(card!=cards-1)Text(if(yellow)v6Text("Kekayaan bersih tercatat","Recorded net worth")else selected?.let {UiCopy.text(it.type)}?:v6Text("Pola dari catatanmu","Patterns in your records"),fontSize=12.sp,color=ink)
                    if(card==cards-1)WalletInsightHeadline(vm,ink)
                    else V6MoneyText(visibleMoney(hidden,if(yellow)netWorth else selected?.let {balances[it.id]?:it.opening}?:0),fontSize=32.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis,color=ink)
                }
                Row(verticalAlignment=Alignment.CenterVertically){Text(if(yellow)v6Text("Berdasarkan catatan rekening & utang","Based on recorded accounts & debt")else selected?.let {v6Text("Aktivitas rekening","Account activity")}?:v6Text("Lihat Flow","View Flow"),Modifier.weight(1f),fontSize=10.sp,color=ink);Icon(CoolIcons.Outgoing,null,tint=ink,modifier=Modifier.size(18.dp))}
            }
            }
        }
    }
    TextButton({navigate("Accounts")},Modifier.alignForWallet()){Text(v6Text("${accounts.size} rekening · Lihat semua →","${accounts.size} accounts · View all →"),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
    Caption(v6Text("Bulan ini","This month"))
    Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
        listOf(v6Text("Pemasukan","Income") to metrics.income,v6Text("Pengeluaran bersih","Net spending") to metrics.expense).forEach {(label,value)->
            Box(Modifier.weight(1f)){V6WalletMetric(label,visibleMoney(hidden,value)){vm.insightTab.value=if(label==v6Text("Pemasukan","Income"))"Income"else"Spending";navigate("Insight")}}
        }
    }
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Text(v6Text("Aktivitas terbaru","Recent activity"),Modifier.weight(1f),fontSize=16.sp,fontWeight=FontWeight.SemiBold)
        Button(add,shape=CircleShape,contentPadding=PaddingValues(horizontal=16.dp,vertical=11.dp),colors=ButtonDefaults.buttonColors(containerColor=Lavender,contentColor=Color(0xFF191A18))){Text(v6Text("+ Catat","+ Record"),fontSize=11.sp,fontWeight=FontWeight.SemiBold)}
    }
    if(entries.isEmpty())Empty(v6Text("Belum ada transaksi","No transactions yet"),v6Text("Catat transaksi pertamamu.","Record your first transaction."))
    else Column {
        val recent=entries.take(2)
        recent.forEachIndexed {i,e->
            val source=accounts.firstOrNull {it.id==e.account}?.name.orEmpty()
            val destination=accounts.firstOrNull {it.id==e.destination}?.name.orEmpty()
            val sign=if(e.type in listOf("Income","Refund"))"+ "else if(e.destination.isNotEmpty())""else"− "
            V6CompactRecord(categoryIcon(if(e.type=="Transfer")"Transfer"else e.category),e.merchant.ifBlank {UiCopy.text(e.type)},if(e.destination.isNotBlank())"$source → $destination · ${UiCopy.text(e.type)}"else"${e.date} · $source · ${UiCopy.text(e.category)}",if(hidden)"••••"else sign+DisplayMoney.format(e.amount),i==recent.lastIndex){edit(e)}
        }
    }
    TextButton({navigate("Transactions")},Modifier.fillMaxWidth().testTag("wallet-all-transactions")){Text(v6Text("Semua transaksi →","All transactions →"),fontSize=11.sp,color=MaterialTheme.colorScheme.onBackground)}
    Row(Modifier.fillMaxWidth().testTag("wallet-attention-heading"),verticalAlignment=Alignment.CenterVertically){
        Text(v6Text("Perlu perhatian","Needs attention"),Modifier.weight(1f),fontSize=16.sp,fontWeight=FontWeight.SemiBold)
        TextButton({navigate("Bills")}){Text(v6Text("Tagihan →","Bills →"),fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
    }
    val today=LocalDate.now()
    val opportunity = remember(bills,metrics.budgets,today) { NativeOpportunities.find(bills,metrics.budgets,YearMonth.from(today),today).firstOrNull { it.kind == OpportunityKind.VARIANCE } }
    opportunity?.let { OpportunityLink(it,hidden,navigate) }
    val attention=remember(bills,today){bills.filter {it.status=="Active"&&runCatching {LocalDate.parse(it.due)<=today.plusDays(7)}.getOrDefault(false)}.sortedBy {it.due}.take(3)}
    if(attention.isEmpty())Caption(v6Text("Tidak ada tagihan jatuh tempo dalam 7 hari ke depan.","No unpaid bills due within the next 7 days."))
    else Column(Modifier.testTag("wallet-attention-records")) {attention.forEachIndexed {i,b->
        val due=LocalDate.parse(b.due);val days=java.time.temporal.ChronoUnit.DAYS.between(today,due)
        val plan=plans.firstOrNull {it.id==b.installmentId}
        val timing=when {days<0->v6Text("Terlambat ${-days} hari","${-days} days overdue");days==0L->v6Text("Jatuh tempo hari ini","Due today");else->v6Text("Jatuh tempo dalam $days hari","Due in $days days")}
        val detail=if(plan!=null&&days>=0)v6Text("Pembayaran ${bills.count {it.installmentId==plan.id&&it.due<=b.due}} dari ${plan.months}","Payment ${bills.count {it.installmentId==plan.id&&it.due<=b.due}} of ${plan.months}")else timing
        V6CompactRecord(if(b.installmentId.isNotBlank()||b.loanAccount.isNotBlank())CoolIcons.CreditCard else CoolIcons.Receipt,b.name,"${due.format(DateTimeFormatter.ofPattern("d MMM").withLocale(UiCopy.locale))} · $detail",visibleMoney(hidden,b.amount),i==attention.lastIndex){selectedBill=b}
    }}
    V6AllToolsCard("wallet-all-tools"){navigate("Features")}
    selectedBill?.let {V6BillDetail(vm,it){selectedBill=null}}
}

@Composable fun V6AllToolsCard(tag:String,open:()->Unit) {
    val dark=MaterialTheme.colorScheme.background==Color.Black
    val stroke=if(dark)Color.White.copy(alpha=.07f) else MaterialTheme.colorScheme.outline.copy(alpha=.75f)
    Surface(Modifier.fillMaxWidth().testTag(tag),shape=RoundedCornerShape(24.dp),color=MaterialTheme.colorScheme.surface,border=BorderStroke(.5.dp,stroke)){
        Row(Modifier.padding(18.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)){
                Text(v6Text("Semua alat keuanganmu","All your financial tools"),fontSize=14.sp,fontWeight=FontWeight.SemiBold)
                Text(v6Text("Akun, cashback, aturan, rekonsiliasi, dan lainnya.","Accounts, cashback, rules, reconciliation, and more."),fontSize=11.sp,lineHeight=16.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(open,shape=CircleShape,contentPadding=PaddingValues(horizontal=16.dp,vertical=9.dp),colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.onBackground,contentColor=MaterialTheme.colorScheme.background)){Text(v6Text("Buka semua","View all"),fontSize=11.sp,fontWeight=FontWeight.SemiBold,maxLines=1)}
        }
    }
}

private fun Modifier.alignForWallet()=fillMaxWidth()

@Composable private fun WalletInsightHeadline(vm:LedgerViewModel,ink:Color) {
    // Same grounded narrative, privacy mask and cache as other pages; only when this card is shown.
    ContextInsightContent(vm,"Home",ask={},compact=true,presentation={text,generated,loading->
        Text(text,fontSize=14.sp,lineHeight=20.sp,fontWeight=FontWeight.Medium,color=ink,maxLines=5)
        if(loading)LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp),color=ink,trackColor=ink.copy(alpha=.15f))
        if(!generated&&!loading)Text(v6Text("Analisis catatan lokal","Local record analysis"),fontSize=9.sp,color=ink.copy(alpha=.7f))
    })
}

@Composable fun V6Plan(vm:LedgerViewModel,navigate:(String)->Unit,ask:()->Unit) {
    val metrics by vm.homeMetrics.collectAsState();val hidden by vm.hidden.collectAsState();val bills by vm.bills.collectAsState();val goals by vm.goals.collectAsState();val entries by vm.entries.collectAsState()
    var selectedBill by remember {mutableStateOf<Bill?>(null)}
    V6Heading("Plan",v6Text("Ruang untuk rencanamu.","Room for your plans."))
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(v6Text("Anggaran ","Budget ")+YearMonth.now().format(DateTimeFormatter.ofPattern("MMMM").withLocale(UiCopy.locale)),Modifier.weight(1f),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant);V6MoneyControls(hidden){vm.setting("hidden",!hidden)}}
    val assigned=metrics.budgets.sumOf {it.available};val used=metrics.budgets.sumOf {it.spent}
    val planRatio=if(assigned>0)(used.toFloat()/assigned.toFloat()).coerceIn(0f,1f) else 0f
    Surface(onClick={navigate("Monthly Budgets")},modifier=Modifier.fillMaxWidth().height(165.dp).v6BrightSurface(),shape=RoundedCornerShape(28.dp),color=Color.Transparent,contentColor=BrightCardInk) {
        V6BrightCardContent {
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFFF3E283),Color(0xFFE8CA4B))))){
        Column(Modifier.fillMaxSize().padding(24.dp),verticalArrangement=Arrangement.SpaceBetween){
            Text(v6Text("Sisa anggaran · Pengeluaran bruto","Budget left · Gross expenses"),fontSize=12.sp,fontWeight=FontWeight.Medium)
            V6MoneyText(visibleMoney(hidden,assigned-used),fontSize=32.sp,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(BrightCardInk.copy(alpha=.16f))){
                    Box(Modifier.fillMaxHeight().fillMaxWidth(planRatio).background(BrightCardInk,CircleShape))
                }
                Text(v6Text("${visibleMoney(hidden,used)} dari ${visibleMoney(hidden,assigned)} terpakai  ↗","${visibleMoney(hidden,used)} of ${visibleMoney(hidden,assigned)} used  ↗"),fontSize=11.sp)
            }
        }
        }
        }
    }
    Row(Modifier.padding(vertical=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        val dark=MaterialTheme.colorScheme.background==Color.Black
        val tileBorder=if(dark)Color.White.copy(alpha=.07f) else MaterialTheme.colorScheme.outline.copy(alpha=.75f)
        listOf(Triple("Bills",CoolIcons.Receipt,v6Text("Tagihan","Bills")),Triple("Goals",CoolIcons.Target,v6Text("Tujuan","Goals")),Triple("Loans",CoolIcons.CreditCard,v6Text("Pinjaman","Loans")),Triple("Calendar",CoolIcons.Calendar,v6Text("Kalender","Calendar"))).forEach {(route,icon,title)->
            Surface(onClick={navigate(route)},modifier=Modifier.weight(1f).heightIn(min=79.dp),shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surface,border=BorderStroke(.5.dp,tileBorder)){Column(Modifier.padding(vertical=16.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)){Icon(icon,null,Modifier.size(22.dp));Text(title,fontSize=11.sp,fontWeight=FontWeight.Medium,maxLines=1)}}
        }
    }
    Section(v6Text("Tagihan mendatang","Upcoming bills"),v6Text("Semua","All"),{navigate("Bills")})
    val upcoming=remember(bills){bills.filter {it.status=="Active"}.sortedBy {it.due}.take(4)}
    if(upcoming.isEmpty())Caption(v6Text("Tidak ada tagihan aktif.","No active bills."))
    Column {upcoming.forEachIndexed {i,b->V6CompactRecord(if(b.installmentId.isNotBlank()||b.loanAccount.isNotBlank())CoolIcons.CreditCard else CoolIcons.Receipt,b.name,"${LocalDate.parse(b.due).format(DateTimeFormatter.ofPattern("d MMM").withLocale(UiCopy.locale))} · ${UiCopy.text("Unpaid")}",visibleMoney(hidden,b.amount),i==upcoming.lastIndex){selectedBill=b}}}
    Section(v6Text("Tujuan finansial","Financial goals"),v6Text("Kelola","Manage"),{navigate("Goals")})
    if(goals.isEmpty())Caption(v6Text("Beri tujuan untuk tabunganmu.","Give your savings a goal."))
    goals.take(3).forEach {g->val saved=Finance.goalSaved(g,entries,goals);Panel {
        Text(g.name,fontSize=14.sp,fontWeight=FontWeight.SemiBold)
        Text(v6Text("${visibleMoney(hidden,saved)} dari ${visibleMoney(hidden,g.target)}","${visibleMoney(hidden,saved)} of ${visibleMoney(hidden,g.target)}"),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        V6BudgetTrack(saved,g.target)
        TextButton({navigate("Goals")},Modifier.fillMaxWidth()){Text(v6Text("Lihat progres →","View progress →"),fontSize=11.sp)}
    }}
    selectedBill?.let {V6BillDetail(vm,it){selectedBill=null}}

    V6AllToolsCard("plan-all-tools"){navigate("Features")}
}

@Composable fun V6Features(navigate:(String)->Unit) {
    PageTitle(v6Text("Semua fitur","All features"),"")
    val groups=listOf(
        v6Text("Catat & kelola","Record & manage") to listOf(Triple("Add",CoolIcons.Add,v6Text("Catat transaksi","Record")),Triple("Transactions",ArqIcons.SwapHoriz,UiCopy.text("Transactions")),Triple("Rules",ArqIcons.Category,UiCopy.text("Categories")),Triple("Cashback",ArqIcons.TrendingUp,v6Text("Cashback pending","Pending cashback")),Triple("Import",CoolIcons.File,UiCopy.text("Import"))),
        v6Text("Posisi keuangan","Financial position") to listOf(Triple("Accounts",CoolIcons.Wallet,UiCopy.text("Accounts")),Triple("Monthly Budgets",ArqIcons.PieChart,UiCopy.text("Monthly Budgets")),Triple("Bills",CoolIcons.Receipt,UiCopy.text("Bills")),Triple("Goals",CoolIcons.Target,UiCopy.text("Goals")),Triple("Loans",CoolIcons.CreditCard,UiCopy.text("Loans"))),
        v6Text("Preferensi","Preferences") to listOf(Triple("Settings",CoolIcons.Settings,UiCopy.text("Settings")))
    )
    groups.forEach {(title,items)->
        Caption(title)
        items.chunked(3).forEach {row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
            row.forEach {(route,icon,label)->Surface(onClick={navigate(route)},modifier=Modifier.weight(1f).height(96.dp),shape=RoundedCornerShape(20.dp),color=MaterialTheme.colorScheme.surface,border=BorderStroke(.5.dp,MaterialTheme.colorScheme.outline.copy(alpha=.6f))){Column(Modifier.padding(10.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){Icon(icon,null,Modifier.size(24.dp));Spacer(Modifier.height(10.dp));Text(label,fontSize=11.sp,fontWeight=FontWeight.Medium,maxLines=2,textAlign=androidx.compose.ui.text.style.TextAlign.Center)}}}
            repeat(3-row.size){Spacer(Modifier.weight(1f))}
        }}
    }
}
