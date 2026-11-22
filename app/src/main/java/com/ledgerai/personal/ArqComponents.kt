package com.ledgerai.personal



import androidx.compose.runtime.*

import androidx.compose.foundation.*

import androidx.compose.foundation.layout.*

import androidx.compose.foundation.shape.*

import androidx.compose.material3.*

import androidx.compose.material.icons.Icons

import androidx.compose.material.icons.rounded.*

import androidx.compose.ui.*

import androidx.compose.ui.draw.clip

import androidx.compose.ui.graphics.*

import androidx.compose.ui.graphics.drawscope.Stroke

import androidx.compose.ui.res.painterResource

import androidx.compose.ui.text.font.FontWeight

import androidx.compose.ui.unit.*

import java.time.*

import java.time.format.DateTimeFormatter



val HeroGradient:Brush @Composable get()=Brush.linearGradient(listOf(Lavender,Color(0xFFFFDA33)))

val HeroForeground:Color @Composable get()=v6SummaryInk(LocalV6SummaryTone.current)

@Composable fun BrandHeader(settings:()->Unit) {

    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {

        Image(painterResource(R.drawable.arq_mark),"arq. logo",Modifier.size(36.dp))

        Column(Modifier.weight(1f)){Text(UiCopy.key(R.string.ui_arq_d9b9171c),fontSize=22.sp,fontWeight=FontWeight.Bold,letterSpacing=(-1).sp);Text(UiCopy.key(R.string.ui_balanced_growth_5b49793f),fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}

        IconButton(settings){Icon(ArqIcons.Settings,UiCopy.key(R.string.ui_settings_6a43beef),Modifier.size(24.dp))}

    }

}

@Composable fun PillTabs(options:List<String>,selected:String,select:(String)->Unit)=V6SegmentedTabs(options,selected,select)

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun MonthPicker(month:YearMonth,available:List<YearMonth>,change:(YearMonth)->Unit) {
    var expanded by remember {mutableStateOf(false)};var year by remember(month){mutableIntStateOf(month.year)}
    val dark=MaterialTheme.colorScheme.background==Color.Black
    val stroke=if(dark)Color.White.copy(alpha=.08f) else MaterialTheme.colorScheme.outline.copy(alpha=.7f)
    Surface(shape=CircleShape,color=MaterialTheme.colorScheme.surface,border=BorderStroke(.5.dp,stroke)){
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 36.dp){
            Row(Modifier.height(40.dp).padding(horizontal=4.dp),verticalAlignment=Alignment.CenterVertically){
                IconButton({change(month.minusMonths(1))},Modifier.size(34.dp)){
                    Icon(CoolIcons.ChevronLeft,v6Text("Bulan sebelumnya","Previous month"),Modifier.size(18.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(
                    Modifier
                        .height(34.dp)
                        .clip(CircleShape)
                        .clickable {expanded=true}
                        .padding(horizontal=12.dp),
                    verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(5.dp)
                ){
                    Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy").withLocale(UiCopy.locale)),color=MaterialTheme.colorScheme.onSurface,fontSize=12.sp,fontWeight=FontWeight.Medium)
                    Icon(CoolIcons.ChevronDown,null,Modifier.size(15.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton({change(month.plusMonths(1))},Modifier.size(34.dp)){
                    Icon(CoolIcons.ChevronRight,v6Text("Bulan berikutnya","Next month"),Modifier.size(18.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    if(expanded)Form(v6Text("Pilih bulan","Choose month"),{expanded=false}){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
            IconButton({if(year>1900)year--}){Icon(CoolIcons.Back,v6Text("Tahun sebelumnya","Previous year"))}
            Text(year.toString(),fontWeight=FontWeight.SemiBold,fontSize=16.sp,style=LocalTextStyle.current.copy(fontFeatureSettings="tnum"))
            IconButton({if(year<2200)year++}){Icon(CoolIcons.Forward,v6Text("Tahun berikutnya","Next year"))}
        }
        (1..12).chunked(3).forEach {months->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(9.dp)){months.forEach {m->val value=YearMonth.of(year,m);val active=value==month;Surface(onClick={change(value);expanded=false},modifier=Modifier.weight(1f).height(48.dp),shape=RoundedCornerShape(16.dp),color=if(active)MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.surface,contentColor=if(active)MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface,border=if(active)null else BorderStroke(1.dp,stroke)){Box(contentAlignment=Alignment.Center){Text(value.format(DateTimeFormatter.ofPattern("MMM").withLocale(UiCopy.locale)),fontSize=12.sp,fontWeight=if(active)FontWeight.SemiBold else FontWeight.Normal)}}}}}
    }
}

@Composable fun DateField(label:String,value:String,change:(String)->Unit) {
    var open by remember {mutableStateOf(false)}
    val date=runCatching {LocalDate.parse(value)}.getOrNull()
    Surface(onClick={open=true},modifier=Modifier.fillMaxWidth().heightIn(min=61.dp),shape=RoundedCornerShape(22.dp),color=MaterialTheme.colorScheme.surface){
        Row(Modifier.padding(start=17.dp,end=19.dp,top=11.dp,bottom=12.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){
            Text(UiCopy.text(label),fontSize=10.sp,lineHeight=14.sp,color=MaterialTheme.colorScheme.onSurfaceVariant);Spacer(Modifier.height(5.dp))
            Text(date?.format(DateTimeFormatter.ofPattern("d MMMM yyyy").withLocale(UiCopy.locale))?:UiCopy.key(R.string.ui_choose_3d0e4d30),fontSize=13.sp,lineHeight=19.sp)
        };Icon(ArqIcons.ExpandMore,null,Modifier.size(16.dp))}
    }
    if(open)Form(v6Text("Pilih tanggal","Choose date"),{open=false}){V6DatePicker(date?:LocalDate.now()){change(it.toString());open=false}}
}

@Composable fun TrendLine(values:List<Long>,modifier:Modifier=Modifier,color:Color=Lavender) {

    Canvas(modifier.fillMaxWidth().height(65.dp)) {

        if(values.size<2)return@Canvas

        val maximum=(values.maxOrNull()?:0L).coerceAtLeast(0);val minimum=(values.minOrNull()?:0L).coerceAtMost(0);val range=(maximum-minimum).coerceAtLeast(1)

        val path=Path();values.forEachIndexed {i,value->val x=i*size.width/(values.size-1);val y=size.height-5.dp.toPx()-((value-minimum).toFloat()/range)*(size.height-10.dp.toPx());if(i==0)path.moveTo(x,y)else path.lineTo(x,y)}

        drawPath(path,color,style=Stroke(2.5.dp.toPx(),cap=StrokeCap.Round,join=StrokeJoin.Round))

    }

}

@Composable fun BudgetPie(used:Long,assigned:Long,modifier:Modifier=Modifier) {

    val remaining=(assigned-used).coerceAtLeast(0)

    val usedPart=used.coerceAtLeast(0).coerceAtMost(assigned.coerceAtLeast(0))

    ShareDonut(listOf(usedPart,remaining),listOf(Lavender,MaterialTheme.colorScheme.outline),modifier.size(44.dp))

}

@Composable fun BillPill(b:Bill,hidden:Boolean=false,onClick:()->Unit) {

    val days=java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(),LocalDate.parse(b.due))

    Surface(onClick=onClick,shape=RoundedCornerShape(28.dp),color=MaterialTheme.colorScheme.surface,modifier=Modifier.fillMaxWidth()) {

        Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {

            Box(Modifier.size(42.dp).background(MaterialTheme.colorScheme.surfaceVariant,CircleShape),contentAlignment=Alignment.Center){Text(b.name.take(1).uppercase(),fontWeight=FontWeight.Bold,fontSize=19.sp)}

            Column(Modifier.weight(1f)){Text(b.name,fontWeight=FontWeight.Medium,fontSize=14.sp);Caption(b.plan.ifBlank {b.category})}

            Column(horizontalAlignment=Alignment.End){Text(UiCopy.text(if(hidden)"••••" else DisplayMoney.format(b.amount)),fontWeight=FontWeight.SemiBold,fontSize=14.sp);Caption(if(b.status!="Active")b.status else when{days<0->"${-days} days overdue";days==0L->"Due today";else->"In $days days"})}

        }

    }

}

@Composable fun ArqMore(vm:LedgerViewModel,navigate:(String)->Unit) {

    PageTitle(R.string.ui_more_a18c8e99,"Your money toolkit.")

    val items=listOf(Triple("Accounts","All your accounts in one place",ArqIcons.AccountBalanceWallet),Triple("Monthly Budgets","Plan, track, stay on target",ArqIcons.PieChart),Triple("Bills","Never miss a payment",ArqIcons.Description),Triple("Goals","Turn plans into progress",ArqIcons.TrackChanges),Triple("Loans","Track and pay down debt",ArqIcons.AccountBalance),Triple("Assistant","Put your transaction into words",ArqIcons.AutoAwesome),Triple("Settings","Customize your experience",ArqIcons.Settings))

    var all by remember {mutableStateOf(false)}

    (items+if(all)listOf(Triple("Cashback","Pending rewards",ArqIcons.TrendingUp),Triple("Calendar","Activity and upcoming bills",ArqIcons.CalendarMonth),Triple("Import","Review a receipt or statement",ArqIcons.DocumentScanner),Triple("Rules","Teach arq. your categories",ArqIcons.Rule))else emptyList()).forEach {(title,sub,icon)->

        Surface(onClick={navigate(title)},shape=CircleShape,color=MaterialTheme.colorScheme.surface,modifier=Modifier.fillMaxWidth()) {Row(Modifier.padding(horizontal=16.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){Box(Modifier.size(42.dp).background(MaterialTheme.colorScheme.surfaceVariant,CircleShape),contentAlignment=Alignment.Center){Icon(icon,null)};Column(Modifier.weight(1f)){Text(UiCopy.text(title),fontSize=15.sp,fontWeight=FontWeight.Medium);Caption(sub)};Icon(ArqIcons.ChevronRight,null)}}

    }

    TextButton({all=!all},Modifier.fillMaxWidth()){Text(UiCopy.text(if(all)"Fewer tools" else "View all tools →"))}

    val appearance by vm.appearance.collectAsState();PillTabs(listOf("Light","Dark","System"),appearance){vm.appearance(it)}

}



@Composable fun CircleAdd(label:String,action:()->Unit) {

    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End) {Surface(shape=CircleShape,color=MaterialTheme.colorScheme.surface){IconButton(action){Icon(ArqIcons.Add,label)}}}

}

