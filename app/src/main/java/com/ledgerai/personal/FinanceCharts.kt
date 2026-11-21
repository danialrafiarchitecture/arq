package com.ledgerai.personal

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.*
import java.time.temporal.TemporalAdjusters
import kotlin.math.*

object ChartData {
    data class Comparison(val current:List<Long?>,val previous:List<Long?>,val labels:List<String>)
    fun daily(entries:List<Entry>,date:LocalDate,income:Boolean)=entries.filter {!it.deleted && it.date==date.toString()}.sumOf {if(income){if(it.type=="Income")it.amount else 0L}else when(it.type){"Expense"->it.amount;"Refund"->-it.amount;else->0L}}
    private fun dailyTotals(entries:List<Entry>,income:Boolean,start:LocalDate,end:LocalDate):Map<String,Long> {
        val result=mutableMapOf<String,Long>();val from=start.toString();val until=end.toString()
        for(t in entries) {
            if(t.deleted || t.date<from || t.date>until)continue
            val amount=if(income){if(t.type=="Income")t.amount else 0L}else when(t.type){"Expense"->t.amount;"Refund"->-t.amount;else->0L}
            if(amount!=0L)result[t.date]=(result[t.date]?:0L)+amount
        }
        return result
    }
    fun week(entries:List<Entry>,today:LocalDate=LocalDate.now(),income:Boolean=false):Comparison {
        val start=today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val totals=dailyTotals(entries,income,start.minusWeeks(1),today)
        return Comparison((0..6).map {i->start.plusDays(i.toLong()).let {if(it<=today)totals[it.toString()]?:0L else null}},(0..6).map {totals[start.minusWeeks(1).plusDays(it.toLong()).toString()]?:0L},listOf("Mon","Tue","Wed","Thu","Fri","Sat","Sun"))
    }
    fun month(entries:List<Entry>,month:YearMonth,income:Boolean,today:LocalDate=LocalDate.now()):Comparison {
        val previous=month.minusMonths(1);val count=maxOf(month.lengthOfMonth(),previous.lengthOfMonth())
        val totals=dailyTotals(entries,income,previous.atDay(1),minOf(today,month.atEndOfMonth()))
        fun values(m:YearMonth)=(1..count).map {if(it<=m.lengthOfMonth() && m.atDay(it)<=today)totals[m.atDay(it).toString()]?:0L else null}
        return Comparison(values(month),values(previous),(1..count).map {if(it==1 || it%5==0)it.toString()else ""})
    }
    fun axis(value:Double):String {
        val rupiah=value/100;val magnitude=abs(rupiah)
        return when {magnitude>=1_000_000->String.format(java.util.Locale.US,"%.1fm",rupiah/1_000_000);magnitude>=1000->String.format(java.util.Locale.US,"%.1fk",rupiah/1000);else->java.math.BigDecimal.valueOf(rupiah).setScale(2,java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString().replace('.',',')}
    }
}

@Composable fun ComparisonChart(data:ChartData.Comparison,modifier:Modifier=Modifier,currentLabel:String="This week",previousLabel:String="Last week",hidden:Boolean=false,compact:Boolean=false) {
    var selected by remember(data){mutableIntStateOf(-1)}
    val density=androidx.compose.ui.platform.LocalDensity.current
    val edge=with(density){48.dp.toPx()}
    val foreground=MaterialTheme.colorScheme.onSurfaceVariant;val grid=MaterialTheme.colorScheme.outline.copy(alpha=.5f);val primary=MaterialTheme.colorScheme.primary;val prior=MaterialTheme.colorScheme.secondary
    val totals=data.current.filterNotNull().sum() to data.previous.filterNotNull().sum()
    val description=if(hidden)"Amounts hidden" else data.labels.indices.joinToString {i->"${data.labels[i].ifEmpty {(i+1).toString()}}: $currentLabel ${data.current[i]?.let(Money::format)?:"not yet recorded"}; $previousLabel ${data.previous[i]?.let(Money::format)?:"no date"}"}
    Column(modifier,verticalArrangement=Arrangement.spacedBy(if(compact)4.dp else 10.dp)) {
        Canvas(Modifier.fillMaxWidth().height(if(compact&&selected>=0)100.dp else if(compact)112.dp else 190.dp).pointerInput(data){detectTapGestures {position->selected=((position.x/(size.width-edge))*data.labels.size).toInt().coerceIn(0,data.labels.lastIndex)}}.pointerInput(data){detectDragGestures(onDrag={change,_->selected=((change.position.x/(size.width-edge))*data.labels.size).toInt().coerceIn(0,data.labels.lastIndex);change.consume()})}.semantics {contentDescription=description}) {
            val left=5.dp.toPx();val right=size.width-48.dp.toPx();val top=8.dp.toPx();val bottom=size.height-22.dp.toPx();val height=bottom-top
            val numbers=(data.current+data.previous).filterNotNull();val highest=(numbers.maxOrNull()?:0).coerceAtLeast(1).toDouble();val lowest=(numbers.minOrNull()?:0).coerceAtMost(0).toDouble()
            fun nice(v:Double):Double {if(v==0.0)return 0.0;val scale=10.0.pow(floor(log10(abs(v))));return ceil(abs(v)/scale)*scale}
            val high=nice(highest);val low=-nice(lowest);val range=(high-low).coerceAtLeast(1.0)
            fun y(v:Double)=bottom-((v-low)/range*height).toFloat()
            val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {color=foreground.toArgb();textSize=(if(compact)9.sp else 10.sp).toPx()}
            listOf(high,(high+low)/2,low).forEach {v->val yy=y(v);drawLine(grid,Offset(left,yy),Offset(right,yy),1.dp.toPx(),pathEffect=PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(),4.dp.toPx())));drawContext.canvas.nativeCanvas.drawText(if(hidden)"••"else ChartData.axis(v),right+5.dp.toPx(),yy+3.dp.toPx(),paint)}
            val step=(right-left)/data.labels.size;val baseline=y(0.0)
            if(selected>=0){val x=left+step*(selected+.5f);drawLine(foreground.copy(alpha=.7f),Offset(x,top),Offset(x,bottom),1.dp.toPx())}
            drawLine(foreground.copy(alpha=.5f),Offset(left,baseline),Offset(right,baseline),1.dp.toPx())
            val area=Path();var started=false
            data.previous.forEachIndexed {i,v->if(v!=null){val x=left+step*(i+.5f);if(!started){area.moveTo(x,baseline);started=true};area.lineTo(x,y(v.toDouble()))}}
            val last=data.previous.indexOfLast {it!=null};if(last>=0){area.lineTo(left+step*(last+.5f),baseline);area.close();drawPath(area,prior.copy(alpha=.13f));clipPath(area){var x=left-height;while(x<right){drawLine(prior.copy(alpha=.4f),Offset(x,bottom),Offset(x+height,top),1.dp.toPx());x+=7.dp.toPx()}}}
            data.current.forEachIndexed {i,v->if(v!=null && v!=0L){val yy=y(v.toDouble());val width=step*.35f;drawRoundRect(primary,Offset(left+step*(i+.5f)-width/2,min(yy,baseline)),Size(width,abs(baseline-yy).coerceAtLeast(1f)),CornerRadius(width/2,width/2))}}
            paint.textAlign=android.graphics.Paint.Align.CENTER
            data.labels.forEachIndexed {i,label->if(label.isNotEmpty())drawContext.canvas.nativeCanvas.drawText(label,left+step*(i+.5f),size.height-4.dp.toPx(),paint)}
        }
        if(selected>=0)Text(UiCopy.text(if(hidden)"Amounts hidden"else "${data.labels[selected].ifBlank {(selected+1).toString()}} · ${data.current[selected]?.let(Money::format)?:"—"} / ${data.previous[selected]?.let(Money::format)?:"—"}"),fontSize=if(compact)10.sp else 12.sp,maxLines=1)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){Box(Modifier.size(7.dp).background(primary,CircleShape));Text(currentLabel,fontSize=if(compact)10.sp else 12.sp)}
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){Canvas(Modifier.size(9.dp)){drawLine(prior,Offset(0f,size.height),Offset(size.width,0f),2.dp.toPx());drawLine(prior,Offset(0f,size.height/2),Offset(size.width/2,0f),1.dp.toPx())};Text(previousLabel,fontSize=if(compact)10.sp else 12.sp)}
            Text(UiCopy.key(R.string.ui_idr_afb71d2a),fontSize=10.sp,color=foreground)
        }
        if(!compact)Caption(if(hidden)"Amounts hidden"else "$currentLabel ${DisplayMoney.format(totals.first)} · $previousLabel ${DisplayMoney.format(totals.second)}")
    }
}

@Composable fun ShareDonut(values:List<Long>,colors:List<Color>,modifier:Modifier=Modifier,select:(Int)->Unit={}) {
    val empty=MaterialTheme.colorScheme.outline
    val reduce=LocalV6ReduceMotion.current
    var entered by remember(values,reduce){mutableStateOf(reduce)}
    LaunchedEffect(values,reduce){if(!reduce)entered=true}
    val sweepProgress=if(reduce)1f else animateFloatAsState(if(entered)1f else 0f,tween(650,easing=V6Ease),label="donut sweep").value
    Canvas(modifier.pointerInput(values){detectTapGestures {point->val dx=point.x-size.width/2;val dy=point.y-size.height/2;val radius=sqrt(dx*dx+dy*dy);val outer=min(size.width,size.height)/2f;val total=values.sumOf {it.coerceAtLeast(0)};if(total>0&&radius in outer*.62f..outer){val angle=((atan2(dy,dx)*180/PI+450)%360).toFloat();var end=0f;for(i in values.indices){end+=values[i].coerceAtLeast(0).toFloat()/total*360;if(angle<end){select(i);break}}}}}) {
        val stroke=size.minDimension*.18f;val origin=Offset(stroke/2,stroke/2);val bounds=Size(size.width-stroke,size.height-stroke);val total=values.sumOf {it.coerceAtLeast(0)}
        val nonZero=values.count {it>0}
        val gap=if(nonZero>1)1.8f else 0f
        if(total==0L)drawArc(empty,-90f,360f,false,origin,bounds,style=Stroke(stroke))
        else {
            var angle=-90f
            values.forEachIndexed {i,v->
                val rawSweep=v.coerceAtLeast(0).toFloat()/total*360f*sweepProgress
                val drawSweep=(rawSweep-gap).coerceAtLeast(if(rawSweep>0f)1f else 0f)
                if(rawSweep>0f)drawArc(colors[i%colors.size],angle,drawSweep,false,origin,bounds,style=Stroke(stroke,cap=StrokeCap.Butt))
                angle+=rawSweep
            }
        }
    }
}

@Composable fun CategorySummary(total:Long,groups:List<Pair<String,Long>>,income:Boolean,hidden:Boolean=false,select:(Int)->Unit={}) {
    val palette=ChartColors+Color(0xFF7B7D75)
    val sum=groups.sumOf {it.second}.coerceAtLeast(1)
    val donutValues=remember(groups){
        if(groups.size<=6)groups.map {it.second}
        else groups.take(6).map {it.second}+groups.drop(6).sumOf {it.second}
    }
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
            Caption(if(income)v6Text("TOTAL PEMASUKAN","TOTAL INCOME")else v6Text("TOTAL PENGELUARAN","TOTAL SPENDING"))
            V6MoneyText(visibleMoney(hidden,total),fontSize=24.sp,fontWeight=FontWeight.Bold)
        }
        ShareDonut(donutValues,palette,Modifier.size(110.dp)){idx->if(idx<groups.size)select(idx)}
    }
    groups.forEachIndexed {i,g->
        val dotColor=palette[if(i<6)i else 6]
        val share=(g.second.toFloat()/sum).coerceIn(0f,1f)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable {select(i)}
                .padding(horizontal=4.dp,vertical=8.dp),
            verticalArrangement=Arrangement.spacedBy(6.dp)
        ) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(9.dp).background(dotColor,CircleShape))
                Text(UiCopy.text(g.first),Modifier.weight(1f),fontSize=13.sp,fontWeight=FontWeight.Medium)
                Column(horizontalAlignment=Alignment.End){
                    Text(visibleMoney(hidden,g.second),fontSize=13.sp,fontWeight=FontWeight.SemiBold,style=LocalTextStyle.current.copy(fontFeatureSettings="tnum"))
                    Text(String.format(java.util.Locale.US,"%.1f%%",g.second.toDouble()/sum*100),fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,style=LocalTextStyle.current.copy(fontFeatureSettings="tnum"))
                }
                Icon(CoolIcons.ChevronRight,null,Modifier.size(15.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline.copy(alpha=.3f))){
                Box(Modifier.fillMaxHeight().fillMaxWidth(share).background(dotColor,CircleShape))
            }
        }
    }
}
