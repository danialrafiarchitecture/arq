package com.ledgerai.personal



import androidx.compose.runtime.*

import androidx.compose.foundation.*

import androidx.compose.foundation.layout.*

import androidx.compose.foundation.shape.*

import androidx.compose.material3.*

import androidx.compose.material.icons.Icons

import androidx.compose.material.icons.rounded.*

import androidx.compose.ui.*

import androidx.compose.ui.graphics.*

import androidx.compose.ui.graphics.drawscope.Stroke

import androidx.compose.ui.res.painterResource

import androidx.compose.ui.text.font.FontWeight

import androidx.compose.ui.unit.*

import java.time.*

import java.time.format.DateTimeFormatter



val HeroGradient:Brush @Composable get()=if(MaterialTheme.colorScheme.background==Color.Black)Brush.linearGradient(listOf(Color(0xFF27200B),Color(0xFF17150E),Color(0xFF171717)))else Brush.linearGradient(listOf(Color(0xFFFFE7A0),Color(0xFFFFF4D5),Color(0xFFFAFAF5)))

val HeroForeground:Color @Composable get()=if(MaterialTheme.colorScheme.background==Color.Black)Color.White else Color(0xFF242015)

@Composable fun BrandHeader(settings:()->Unit) {

    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {

        Image(painterResource(R.drawable.arq_mark),"arq. logo",Modifier.size(36.dp))

        Column(Modifier.weight(1f)){Text(UiCopy.key(R.string.ui_arq_d9b9171c),fontSize=22.sp,fontWeight=FontWeight.Bold,letterSpacing=(-1).sp);Text(UiCopy.key(R.string.ui_balanced_growth_5b49793f),fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}

        IconButton(settings){Icon(ArqIcons.Settings,UiCopy.key(R.string.ui_settings_6a43beef),Modifier.size(24.dp))}

    }

}

@Composable fun PillTabs(options:List<String>,selected:String,select:(String)->Unit) {

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {

        options.forEach {name->Surface(onClick={select(name)},shape=CircleShape,color=if(name==selected)Lavender else MaterialTheme.colorScheme.surface,contentColor=if(name==selected)Color.Black else MaterialTheme.colorScheme.onSurface,modifier=Modifier.heightIn(min=46.dp)) {Box(Modifier.padding(horizontal=22.dp,vertical=13.dp),contentAlignment=Alignment.Center){Text(UiCopy.text(name),maxLines=1,fontSize=13.sp,fontWeight=if(name==selected)FontWeight.SemiBold else FontWeight.Normal)}}}

    }

}

@Composable fun MonthPicker(month:YearMonth,available:List<YearMonth>,change:(YearMonth)->Unit) {

    var expanded by remember {mutableStateOf(false)}

    Box {TextButton({expanded=true}){Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy").withLocale(UiCopy.locale)),color=MaterialTheme.colorScheme.onSurface,fontWeight=FontWeight.Medium);Icon(ArqIcons.ExpandMore,null)}

        DropdownMenu(expanded,{expanded=false}) {(available+month+YearMonth.now()).distinct().sortedDescending().forEach {m->DropdownMenuItem(text={Text(m.format(DateTimeFormatter.ofPattern("MMMM yyyy").withLocale(UiCopy.locale)))},onClick={change(m);expanded=false})}}

    }

}

@OptIn(ExperimentalMaterial3Api::class)

@Composable fun DateField(label:String,value:String,change:(String)->Unit) {

    var open by remember {mutableStateOf(false)}

    val parsedDate=runCatching {LocalDate.parse(value)}.getOrNull()
    val date=parsedDate?:LocalDate.now()

    Surface(onClick={open=true},shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surfaceVariant.copy(alpha=.45f),modifier=Modifier.fillMaxWidth()) {

        Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){Icon(ArqIcons.CalendarMonth,null);Column(Modifier.weight(1f)){Caption(label);Text(if(parsedDate==null)UiCopy.key(R.string.ui_choose_3d0e4d30)else date.format(DateTimeFormatter.ofPattern("d MMM yyyy").withLocale(UiCopy.locale)),fontWeight=FontWeight.Medium)};Icon(ArqIcons.ChevronRight,null)}

    }

    if(open) LocalizedControls {

        val state=rememberDatePickerState(initialSelectedDateMillis=date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())

        DatePickerDialog(onDismissRequest={open=false},confirmButton={TextButton({state.selectedDateMillis?.let {change(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString())};open=false}){Text(UiCopy.key(R.string.ui_choose_date_342f5f4f))}},dismissButton={TextButton({open=false}){Text(UiCopy.key(R.string.ui_cancel_f3a0284d))}}){DatePicker(state)}

    }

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

