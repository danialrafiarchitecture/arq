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
    V6Heading("Wallet",v6Text("${if(LocalTime.now().hour<12)"Selamat pagi"else if(LocalTime.now().hour<18)"Selamat siang"else"Selamat malam"}${if(name.isBlank())"."else", $name."}","${if(LocalTime.now().hour<12)"Good morning"else if(LocalTime.now().hour<18)"Good afternoon"else"Good evening"}${if(name.isBlank())"."else", $name."}"))
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){V6MoneyControls(hidden){vm.setting("hidden",!hidden)}}
    val balances=metrics.balances
    val netWorth=remember(accounts,entries){Finance.netWorth(accounts,entries)}
    val cards=accounts.size+2
    var index by remember {mutableIntStateOf(0)}
    val current=index.coerceIn(0,cards-1)
    val distance=with(LocalDensity.current){45.dp.toPx()}
    var drag by remember {mutableFloatStateOf(0f)}
    val rotation by animateFloatAsState(if(drag==0f)0f else (drag/distance).coerceIn(-1f,1f)*1.5f,tween(if(LocalV6ReduceMotion.current)0 else 350,easing=V6Ease),label="wallet tilt")
    val shift by animateFloatAsState(current.toFloat(),tween(if(LocalV6ReduceMotion.current)0 else 680,easing=V6Ease),label="vertical wallet stack")
    Box(Modifier.fillMaxWidth().height(252.dp).testTag("v6-wallet-stack").pointerInput(cards,distance,current){detectVerticalDragGestures(onVerticalDrag={change,amount->change.consume();drag+=amount},onDragCancel={drag=0f},onDragEnd={if(kotlin.math.abs(drag)>distance)index=(current+if(drag<0)1 else -1+cards).let {((it%cards)+cards)%cards};drag=0f})}) {
        listOf(2,1).forEach {layer->Box(Modifier.fillMaxWidth().height(222.dp).padding(horizontal=(layer*9).dp).graphicsLayer {translationY=(14-layer*8).dp.toPx();rotationZ=if(layer==1)-3f else 2f;scaleX=1f-layer*.015f}.background(if(layer==1)Color(0xFFE9E0A5)else Color(0xFFAAA478),RoundedCornerShape(30.dp)))}
        val selected=accounts.getOrNull(current-1)
        val yellow=current==0
        val savings=selected?.type=="Savings"
        Surface(onClick={when {current==0->navigate("Accounts");selected!=null->account(selected);else->navigate("Insight")}},modifier=Modifier.fillMaxWidth().height(226.dp).align(Alignment.BottomCenter).graphicsLayer {rotationZ=rotation;translationY=kotlin.math.sin(shift*Math.PI).toFloat()*8.dp.toPx()},shape=RoundedCornerShape(30.dp),color=if(yellow)Lavender else if(savings)Color(0xFFE9DFA6)else MaterialTheme.colorScheme.surface) {
            val ink=if(yellow||savings)Color(0xFF1A1C16)else MaterialTheme.colorScheme.onSurface
            Column(Modifier.padding(24.dp),verticalArrangement=Arrangement.SpaceBetween){
                Row(verticalAlignment=Alignment.CenterVertically){Text(if(yellow)"TOTAL NET WORTH"else selected?.name?:v6Text("ARQ. INSIGHT","ARQ. INSIGHT"),Modifier.weight(1f),fontSize=11.sp,color=ink);Icon(if(selected?.type=="Credit")CoolIcons.CreditCard else CoolIcons.Wallet,null,tint=ink)}
                Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
                    Text(if(yellow)v6Text("Kekayaan bersih tercatat","Recorded net worth")else selected?.let {UiCopy.text(it.type)}?:v6Text("Selisih pemasukan & pengeluaran","Income minus spending"),fontSize=12.sp,color=ink)
                    V6MoneyText(visibleMoney(hidden,when {yellow->netWorth;selected!=null->balances[selected.id]?:selected.opening;else->metrics.income-metrics.expense}),fontSize=32.sp,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis,color=ink)
                }
                Row(verticalAlignment=Alignment.CenterVertically){Text(if(yellow)v6Text("Berdasarkan catatan rekening & utang","Based on recorded accounts & debt")else selected?.let {v6Text("Aktivitas rekening","Account activity")}?:v6Text("Bulan berjalan","Current month"),Modifier.weight(1f),fontSize=10.sp,color=ink);Icon(CoolIcons.Outgoing,null,tint=ink,modifier=Modifier.size(18.dp))}
            }
        }
    }
    Row(Modifier.fillMaxWidth().height(5.dp).semantics {contentDescription=v6Text("Kartu ${current+1} dari $cards","Card ${current+1} of $cards");customActions=listOf(CustomAccessibilityAction(v6Text("Kartu sebelumnya","Previous card")){index=(current-1+cards)%cards;true},CustomAccessibilityAction(v6Text("Kartu berikutnya","Next card")){index=(current+1)%cards;true})},horizontalArrangement=Arrangement.Center){
        Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){repeat(cards.coerceAtMost(8)){i->Box(Modifier.size(width=if(i==current)18.dp else 5.dp,height=5.dp).background(if(i==current)MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.outline,CircleShape))}}
    }
    TextButton({navigate("Accounts")},Modifier.alignForWallet()){Text(v6Text("${accounts.size} rekening · Lihat semua →","${accounts.size} accounts · View all →"),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
    Caption(v6Text("Bulan ini","This month"))
    Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
        listOf(v6Text("Pemasukan","Income") to metrics.income,v6Text("Pengeluaran bersih","Net spending") to metrics.expense).forEach {(label,value)->
            Panel(Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).clickable {vm.insightTab.value=if(value==metrics.income&&label==v6Text("Pemasukan","Income"))"Income"else"Spending";navigate("Insight")}){Caption(label);V6MoneyText(visibleMoney(hidden,value),fontSize=18.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)}
        }
    }
    Section(v6Text("Aktivitas terbaru","Recent activity"),v6Text("+ Catat","+ Record"),add)
    if(entries.isEmpty())Empty(v6Text("Belum ada transaksi","No transactions yet"),v6Text("Catat transaksi pertamamu.","Record your first transaction."))
    else entries.take(5).forEach {EntryRow(it,accounts,hidden){edit(it)}}
    V6Link(v6Text("Semua transaksi","All transactions"),ArqIcons.SwapHoriz){navigate("Transactions")}
    ContextInsight(vm,"Home",ask=ask)
    V6Link(v6Text("Semua fitur","All features"),ArqIcons.Category){navigate("Features")}
}

private fun Modifier.alignForWallet()=fillMaxWidth()

@Composable fun V6Plan(vm:LedgerViewModel,navigate:(String)->Unit,ask:()->Unit) {
    val metrics by vm.homeMetrics.collectAsState();val hidden by vm.hidden.collectAsState();val bills by vm.bills.collectAsState();val goals by vm.goals.collectAsState();val entries by vm.entries.collectAsState()
    var selectedBill by remember {mutableStateOf<Bill?>(null)}
    V6Heading("Plan",v6Text("Ruang untuk rencanamu.","Room for your plans."))
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(v6Text("Anggaran ","Budget ")+YearMonth.now().format(DateTimeFormatter.ofPattern("MMMM").withLocale(UiCopy.locale)),Modifier.weight(1f),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant);V6MoneyControls(hidden){vm.setting("hidden",!hidden)}}
    val assigned=metrics.budgets.sumOf {it.available};val used=metrics.budgets.sumOf {it.spent}
    Surface(onClick={navigate("Monthly Budgets")},modifier=Modifier.fillMaxWidth().height(165.dp),shape=RoundedCornerShape(28.dp),color=Lavender,contentColor=Color(0xFF1A1C16)) {
        Column(Modifier.padding(24.dp),verticalArrangement=Arrangement.SpaceBetween){
            Text(v6Text("Sisa anggaran · Pengeluaran bruto","Budget left · Gross expenses"),fontSize=12.sp)
            V6MoneyText(visibleMoney(hidden,assigned-used),fontSize=32.sp,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
            Text(v6Text("${visibleMoney(hidden,used)} dari ${visibleMoney(hidden,assigned)} terpakai  ↗","${visibleMoney(hidden,used)} of ${visibleMoney(hidden,assigned)} used  ↗"),fontSize=11.sp)
        }
    }
    Row(Modifier.padding(vertical=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        listOf(Triple("Bills",CoolIcons.Receipt,v6Text("Tagihan","Bills")),Triple("Goals",CoolIcons.Target,v6Text("Tujuan","Goals")),Triple("Loans",CoolIcons.CreditCard,v6Text("Pinjaman","Loans")),Triple("Calendar",CoolIcons.Calendar,v6Text("Kalender","Calendar"))).forEach {(route,icon,title)->
            Surface(onClick={navigate(route)},modifier=Modifier.weight(1f),shape=RoundedCornerShape(19.dp),color=MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outline.copy(alpha=.55f))){Column(Modifier.padding(vertical=16.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)){Icon(icon,null,Modifier.size(22.dp));Text(title,fontSize=11.sp,maxLines=1)}}
        }
    }
    Section(v6Text("Tagihan mendatang","Upcoming bills"),v6Text("Semua","All"),{navigate("Bills")})
    val upcoming=remember(bills){bills.filter {it.status=="Active"}.sortedBy {it.due}.take(4)}
    if(upcoming.isEmpty())Caption(v6Text("Tidak ada tagihan aktif.","No active bills."))
    upcoming.forEach {b->V6Link(b.name,CoolIcons.Receipt,"${LocalDate.parse(b.due).format(DateTimeFormatter.ofPattern("d MMM").withLocale(UiCopy.locale))} · ${UiCopy.text("Unpaid")}",visibleMoney(hidden,b.amount)){selectedBill=b}}
    Section(v6Text("Tujuan finansial","Financial goals"),v6Text("Kelola","Manage"),{navigate("Goals")})
    if(goals.isEmpty())Caption(v6Text("Beri tujuan untuk tabunganmu.","Give your savings a goal."))
    goals.take(3).forEach {g->val saved=Finance.goalSaved(g,entries,goals);Panel {
        Text(g.name,fontSize=14.sp,fontWeight=FontWeight.SemiBold)
        Text(v6Text("${visibleMoney(hidden,saved)} dari ${visibleMoney(hidden,g.target)}","${visibleMoney(hidden,saved)} of ${visibleMoney(hidden,g.target)}"),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        V6BudgetTrack(saved,g.target)
        TextButton({navigate("Goals")},Modifier.fillMaxWidth()){Text(v6Text("Lihat progres →","View progress →"),fontSize=11.sp)}
    }}
    selectedBill?.let {V6BillDetail(vm,it){selectedBill=null}}
    ContextInsight(vm,"Monthly Budgets",ask=ask)
    V6Link(v6Text("Semua fitur","All features"),ArqIcons.Category){navigate("Features")}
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
            row.forEach {(route,icon,label)->Surface(onClick={navigate(route)},modifier=Modifier.weight(1f).height(96.dp),shape=RoundedCornerShape(20.dp),color=MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outline.copy(alpha=.3f))){Column(Modifier.padding(10.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){Icon(icon,null,Modifier.size(24.dp));Spacer(Modifier.height(12.dp));Text(label,fontSize=10.sp,maxLines=2,textAlign=androidx.compose.ui.text.style.TextAlign.Center)}}}
            repeat(3-row.size){Spacer(Modifier.weight(1f))}
        }}
    }
}
