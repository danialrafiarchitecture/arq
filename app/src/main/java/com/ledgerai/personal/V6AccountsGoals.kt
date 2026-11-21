package com.ledgerai.personal

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import java.time.*
import java.time.format.DateTimeFormatter

@Composable fun V6Accounts(vm:LedgerViewModel,add:()->Unit,open:(Account)->Unit,ask:()->Unit) {
    val accounts by vm.accounts.collectAsState();val entries by vm.entries.collectAsState();val hidden by vm.hidden.collectAsState()
    val balances=remember(accounts,entries){Finance.balances(accounts,entries)}
    val worth=remember(accounts,entries){Finance.netWorth(accounts,entries)}
    PageTitle(v6Text("Semua akun","All accounts"),"")
    GradientSummaryCard(v6Text("Kekayaan bersih tercatat","Recorded net worth"),hidden,{vm.setting("hidden",!hidden)}){
        V6MoneyText(visibleMoney(hidden,worth),fontSize=32.sp,fontWeight=FontWeight.Bold,color=HeroForeground)
        val included=accounts.filter {it.included};val assets=included.sumOf {(balances[it.id]?:0).coerceAtLeast(0)};val liabilities=included.sumOf {(-(balances[it.id]?:0)).coerceAtLeast(0)}
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Column{Caption(v6Text("Aset rekening","Account assets"));Text(visibleMoney(hidden,assets))};Column{Caption(v6Text("Kewajiban rekening","Account liabilities"));Text(visibleMoney(hidden,liabilities))}}
        val principal=worth-(assets-liabilities)
        if(principal!=0L)Caption(v6Text("Pokok piutang/utang personal bersih: ","Net personal principal: ")+visibleMoney(hidden,principal))
    }
    var filter by remember {mutableStateOf("All")}
    PillTabs(listOf("All")+accounts.map {it.type}.distinct(),filter){filter=it}
    accounts.filter {filter=="All"||it.type==filter}.forEach {a->
        val accent=a.type=="Savings";val credit=a.type=="Credit";val surface=if(accent)Color(0xFFE8DCA9)else if(credit)Color(0xFF2B2D24)else MaterialTheme.colorScheme.surface;val ink=if(accent)BrightCardInk else if(credit)Color(0xFFF5F0DF)else MaterialTheme.colorScheme.onSurface
        Surface(onClick={open(a)},modifier=Modifier.fillMaxWidth().v6BrightSurface(accent),shape=RoundedCornerShape(26.dp),color=surface,contentColor=ink){Column(Modifier.padding(22.dp),verticalArrangement=Arrangement.spacedBy(24.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){Text(a.name,Modifier.weight(1f),fontSize=20.sp,fontWeight=FontWeight.SemiBold);Icon(if(a.type=="Credit")CoolIcons.CreditCard else CoolIcons.Wallet,null)}
            Row(verticalAlignment=Alignment.CenterVertically){Text(UiCopy.text(a.type),Modifier.weight(1f),fontSize=11.sp);V6MoneyText(visibleMoney(hidden,balances[a.id]?:a.opening),fontSize=17.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)}
        }}
    }

}

@Composable fun V6Goals(vm:LedgerViewModel,add:()->Unit,ask:()->Unit) {
    val goals by vm.goals.collectAsState();val entries by vm.entries.collectAsState();val accounts by vm.accounts.collectAsState();val hidden by vm.hidden.collectAsState()
    var selected by remember {mutableStateOf<Goal?>(null)};var editing by remember {mutableStateOf<Goal?>(null)};var draft by remember {mutableStateOf<Entry?>(null)}
    PageTitle(v6Text("Tujuan & tabungan","Goals & savings"),"")
    GradientSummaryCard(v6Text("Dana terkumpul","Saved toward goals"),hidden,{vm.setting("hidden",!hidden)}){V6MoneyText(visibleMoney(hidden,goals.sumOf {Finance.goalSaved(it,entries,goals)}),fontSize=32.sp,fontWeight=FontWeight.Bold,color=HeroForeground);Caption(v6Text("${goals.size} tujuan tercatat","${goals.size} recorded goals"))}
    if(goals.isEmpty())Empty(v6Text("Beri tujuan untuk tabunganmu.","Give your savings a goal."),v6Text("Buat tujuan dan hubungkan ke rekening tabungan.","Create a goal and link a savings account."))
    fun movement(goal:Goal,withdraw:Boolean){val saving=accounts.firstOrNull {it.id==goal.account};if(saving==null){editing=goal;return};val other=accounts.firstOrNull {it.id!=saving.id&&it.type!="Credit"};draft=Entry(type=if(withdraw)"Savings withdrawal"else"Savings",account=if(withdraw)saving.id else other?.id.orEmpty(),destination=if(withdraw)other?.id.orEmpty()else saving.id,goalId=goal.id,merchant=goal.name,category="Transfer")}
    goals.forEach {goal->
        val saved=Finance.goalSaved(goal,entries,goals);val ratio=if(goal.target>0)(saved.toDouble()/goal.target).coerceIn(0.0,1.0).toFloat()else 0f
        val reduce=LocalV6ReduceMotion.current
        val animatedRatio by animateFloatAsState(ratio,if(reduce)snap() else tween(650,easing=V6Ease),label="goal progress")
        Surface(onClick={selected=goal},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(29.dp),color=MaterialTheme.colorScheme.surface){Column(Modifier.padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(20.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(goal.name,fontSize=21.sp,fontWeight=FontWeight.SemiBold);Caption(LocalDate.parse(goal.due).format(DateTimeFormatter.ofPattern("MMMM yyyy").withLocale(UiCopy.locale)))};Icon(CoolIcons.Target,null)}
            Box(Modifier.padding(vertical=14.dp),contentAlignment=Alignment.Center){CircularProgressIndicator(progress={animatedRatio},Modifier.size(180.dp),color=Lavender,trackColor=MaterialTheme.colorScheme.outline.copy(alpha=.5f),strokeWidth=8.dp,strokeCap=StrokeCap.Round);Text("${(ratio*100).toInt()}%",fontSize=45.sp,fontWeight=FontWeight.SemiBold,style=LocalTextStyle.current.copy(fontFeatureSettings="tnum"))}
            Column(horizontalAlignment=Alignment.CenterHorizontally){Caption(v6Text("Target","Target"));V6MoneyText(visibleMoney(hidden,goal.target),fontSize=20.sp,fontWeight=FontWeight.Medium)}
            Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Button({movement(goal,false)},Modifier.weight(1f),shape=CircleShape,colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.onBackground,contentColor=MaterialTheme.colorScheme.background)){Text(v6Text("+ Setor","+ Save"),maxLines=1)};OutlinedButton({selected=goal},Modifier.weight(1f),shape=CircleShape){Text(v6Text("Lihat detail ↗","View details ↗"),maxLines=1)}}
        }}
    }

    selected?.let {goal->Form(goal.name,{selected=null},fullScreen=true){
        val saved=Finance.goalSaved(goal,entries,goals)
        GradientSummaryCard(v6Text("Progres tujuan","Goal progress"),hidden,{vm.setting("hidden",!hidden)}){V6MoneyText(visibleMoney(hidden,saved),fontSize=30.sp,fontWeight=FontWeight.Bold,color=HeroForeground)}
        V6Link(v6Text("Rekening tabungan","Savings account"),CoolIcons.Wallet,accounts.firstOrNull {it.id==goal.account}?.name?:v6Text("Belum dihubungkan","Not linked")){editing=goal}
        Caption(v6Text("Target: ","Target: ")+visibleMoney(hidden,goal.target));Caption(LocalDate.parse(goal.due).format(DateTimeFormatter.ofPattern("d MMMM yyyy").withLocale(UiCopy.locale)))
        SaveButton(v6Text("Catat setoran","Record savings")){selected=null;movement(goal,false)}
        OutlinedButton({selected=null;movement(goal,true)},Modifier.fillMaxWidth(),shape=CircleShape){Text(v6Text("Catat penarikan","Record withdrawal"))}
        TextButton({selected=null;editing=goal}){Text(v6Text("Edit tujuan","Edit goal"))}
    }}
    editing?.let {GoalDialog(vm,it,{editing=null})}
    draft?.let {TransactionDialog(vm,it,{draft=null},expectedOriginal=null)}
}
