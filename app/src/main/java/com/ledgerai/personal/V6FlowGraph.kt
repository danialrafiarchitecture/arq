package com.ledgerai.personal

import android.graphics.Paint
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.core.content.res.ResourcesCompat
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.*

internal data class ChartAxisScale(
    val minimum: Double,
    val maximum: Double,
    val unitDivisor: Double,
    val unitLabelId: String,
    val unitLabelEn: String,
    val ticks: List<Double>,
    val labels: List<String>
)

internal object V6ChartScale {
    fun compute(values: List<Long>): ChartAxisScale {
        val rawMin = (values.minOrNull() ?: 0L).coerceAtMost(0L).toDouble()
        val rawMax = (values.maxOrNull() ?: 0L).coerceAtLeast(0L).toDouble()
        val maxAbs = max(abs(rawMin), abs(rawMax))
        val useMillions = maxAbs >= 150_000_000.0 || maxAbs == 0.0
        val unitDivisor = if (useMillions) 100_000_000.0 else 100_000.0
        val unitLabelId = if (useMillions) "Rp jt" else "Rp rb"
        val unitLabelEn = if (useMillions) "Rp M" else "Rp k"
        val scaledMin = rawMin / unitDivisor
        val scaledMax = rawMax / unitDivisor
        val rawSpan = (scaledMax - scaledMin).coerceAtLeast(3.0)
        var step = niceStep(rawSpan / 3.0)
        var finalMin = floor(scaledMin / step) * step
        var finalMax = finalMin + step * 3.0
        while (finalMax < scaledMax - 1e-9) {
            step = niceStep(step * 1.25)
            finalMin = floor(scaledMin / step) * step
            finalMax = finalMin + step * 3.0
        }
        val ticks = (0..3).map { (finalMin + it * step) * unitDivisor }
        val decimals = if (step < 1.0) 1 else 0
        val labels = (0..3).map { idx ->
            val v = finalMin + idx * step
            val clean = if (abs(v) < 1e-9) 0.0 else v
            if (decimals == 0) String.format(Locale.US, "%.0f", clean)
            else String.format(Locale.US, "%.1f", clean).removeSuffix(".0")
        }
        return ChartAxisScale(finalMin * unitDivisor, finalMax * unitDivisor, unitDivisor, unitLabelId, unitLabelEn, ticks, labels)
    }

    private fun niceStep(raw: Double): Double {
        if (raw <= 0.0) return 1.0
        val exp = 10.0.pow(floor(log10(raw)))
        val frac = raw / exp
        val nice = when {
            frac <= 1.0 -> 1.0
            frac <= 2.0 -> 2.0
            frac <= 2.5 -> 2.5
            frac <= 3.0 -> 3.0
            frac <= 4.0 -> 4.0
            frac <= 5.0 -> 5.0
            else -> 10.0
        }
        return nice * exp
    }
}

/** Native equivalent of overlayChart/smoothPath from the actual HTML V6 source, refined for crisp V6 cards. */
@Composable fun V6ComparisonGraph(data:V6FlowData.Series,hidden:Boolean) {
    val colors=listOf(Color(0xFFE8BC00),Color(0xFFA59ACD),Color(0xFF879B85))
    val labels=listOf(v6Text("Bulan ini","This month"),v6Text("Bulan lalu","Last month"),v6Text("Rata-rata 3 bln","3-month avg"))
    val all=listOf(data.current,data.previous,data.average)
    var selected by remember(data){mutableIntStateOf((data.cutoff-1).coerceAtLeast(0))}
    val reduce=LocalV6ReduceMotion.current
    var entered by remember(data,reduce){mutableStateOf(reduce)}
    LaunchedEffect(data,reduce){if(!reduce)entered=true}
    val haptic=LocalHapticFeedback.current
    val reveal=if(reduce)1f else animateFloatAsState(if(entered)1f else 0f,tween(700,easing=V6Ease),label="V6 overlay chart").value
    val grid=MaterialTheme.colorScheme.outline
    val ink=MaterialTheme.colorScheme.onBackground
    val muted=MaterialTheme.colorScheme.onSurfaceVariant
    val dark=MaterialTheme.colorScheme.background==Color.Black
    val positiveInk=if(dark)Mint else MaterialTheme.colorScheme.secondary
    val negativeInk=if(dark)Coral else MaterialTheme.colorScheme.error
    val innerBg=if(dark)Color.Black.copy(alpha=.45f) else MaterialTheme.colorScheme.background.copy(alpha=.8f)
    val innerStroke=if(dark)Color.White.copy(alpha=.07f) else MaterialTheme.colorScheme.outline.copy(alpha=.6f)
    val surfaceBg=MaterialTheme.colorScheme.surface
    val context=LocalContext.current
    val typeface=remember(context){ResourcesCompat.getFont(context,R.font.inter_regular)}
    val scale=remember(data){V6ChartScale.compute(all.flatMap {it.take(data.cutoff)})}
    val unitLabel=v6Text(scale.unitLabelId,scale.unitLabelEn)
    val description=if(hidden)v6Text("Grafik perbandingan; nominal disembunyikan.","Comparison chart; amounts hidden.")
    else if(data.cutoff==0)v6Text("Belum ada aktivitas pada periode ini.","No activity in this period yet.")
    else labels.mapIndexed {i,label->"$label ${DisplayMoney.format(all[i][selected])}"}.joinToString(". ")

    Panel {
        Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text(v6Text("Laju kumulatif","Cumulative pace"),Modifier.weight(1f),fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                if(data.cutoff>0)Text(v6Text("Geser grafik","Scrub chart"),fontSize=10.sp,color=muted)
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(14.dp)){
                labels.forEachIndexed {i,label->
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
                        Box(Modifier.size(7.dp).background(colors[i],RoundedCornerShape(2.dp)))
                        Text(label,fontSize=10.sp,color=muted,maxLines=1)
                    }
                }
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()){
            val density=LocalDensity.current
            val sx=with(density){maxWidth.toPx()}/364f
            val sy=with(density){196.dp.toPx()}/206f
            val range=(scale.maximum-scale.minimum).coerceAtLeast(1.0)
            fun px(i:Int)=(34f+if(data.cutoff<=1)0f else i*312f/(data.cutoff-1))*sx
            fun py(value:Double)=(174f-(value-scale.minimum)/range*150f).toFloat()*sy
            val grain=remember(sx,sy){buildList {for(y in 0..41)for(x in 0..73)add(Offset((x*5+1)*sx,(y*5+1)*sy))}}
            val gridDash=remember(sx){PathEffect.dashPathEffect(floatArrayOf(2*sx,5*sx))}
            val cursorDash=remember(sx){PathEffect.dashPathEffect(floatArrayOf(3*sx,4*sx))}
            val paint=remember(muted,sx,typeface){Paint(Paint.ANTI_ALIAS_FLAG).apply {color=muted.toArgb();textSize=9*sx;this.typeface=typeface}}
            val seriesPaths=remember(data,scale,sx,sy){
                if(data.cutoff>0)all.mapIndexed {series,values->
                    val points=values.take(data.cutoff).mapIndexed {i,value->Offset(px(i),py(value.toDouble()))}
                    val line=Path().apply {
                        moveTo(points[0].x,points[0].y)
                        points.zipWithNext().forEach {(a,b)->val mid=(a.x+b.x)/2;cubicTo(mid,a.y,mid,b.y,b.x,b.y)}
                    }
                    val area=Path().apply {
                        addPath(line)
                        lineTo(px(data.cutoff-1),py(scale.minimum))
                        lineTo(px(0),py(scale.minimum))
                        close()
                    }
                    val areaBrush=Brush.verticalGradient(listOf(colors[series].copy(alpha=.28f),colors[series].copy(alpha=.02f)),startY=24*sy,endY=174*sy)
                    Triple(line,area,areaBrush)
                } else emptyList()
            }
            val step=if(data.cutoff>0)ceil(data.cutoff/9.0).toInt().coerceAtLeast(1) else 1
            val dayLabels=remember(data.cutoff,step){if(data.cutoff>0)(0 until data.cutoff).filter {it%step==0||it==data.cutoff-1} else emptyList()}
            fun selectAt(x:Float){
                if(data.cutoff>0){
                    val next=(((x/sx-34f)/312f)*(data.cutoff-1)).roundToInt().coerceIn(0,data.cutoff-1)
                    if(next!=selected){
                        selected=next
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
            }
            val interactions=Modifier
                .fillMaxWidth()
                .height(196.dp)
                .semantics {
                    contentDescription=description
                    if(data.cutoff>0){
                        stateDescription=data.month.atDay(selected+1).toString()
                        customActions=listOf(
                            CustomAccessibilityAction(v6Text("Hari sebelumnya","Previous day")){selected=(selected-1).coerceAtLeast(0);true},
                            CustomAccessibilityAction(v6Text("Hari berikutnya","Next day")){selected=(selected+1).coerceAtMost(data.cutoff-1);true}
                        )
                    }
                    if(data.cutoff>1){
                        progressBarRangeInfo=ProgressBarRangeInfo((selected+1).toFloat(),1f..data.cutoff.toFloat(),data.cutoff-2)
                        setProgress {value->selected=(value.roundToInt()-1).coerceIn(0,data.cutoff-1);true}
                    }
                }
                .pointerInput(data){detectTapGestures {selectAt(it.x)}}
                .pointerInput(data){detectHorizontalDragGestures {change,_->change.consume();selectAt(change.position.x)}}
            Canvas(interactions){
                scale.ticks.forEachIndexed {i,value->
                    val y=py(value)
                    drawLine(grid.copy(alpha=.6f),Offset(34*sx,y),Offset(346*sx,y),strokeWidth=sx,pathEffect=gridDash)
                    paint.textAlign=Paint.Align.RIGHT
                    drawContext.canvas.nativeCanvas.drawText(if(hidden)"•"else scale.labels[i],28*sx,y+3*sy,paint)
                }
                paint.textAlign=Paint.Align.LEFT
                drawContext.canvas.nativeCanvas.drawText(unitLabel,0f,12*sy,paint)
                if(data.cutoff>0){
                    clipRect(left=34*sx,right=(34+312*reveal)*sx){
                        seriesPaths.indices.reversed().forEach {series->
                            val (line,area,areaBrush)=seriesPaths[series]
                            drawPath(area,areaBrush)
                            clipPath(area){drawPoints(grain,PointMode.Points,colors[series].copy(alpha=.65f),strokeWidth=sx)}
                            drawPath(line,colors[series],style=Stroke(2*sx,cap=StrokeCap.Round,join=StrokeJoin.Round))
                        }
                    }
                    paint.textAlign=Paint.Align.CENTER
                    dayLabels.forEach {i->drawContext.canvas.nativeCanvas.drawText((i+1).toString(),px(i),197*sy,paint)}
                    drawLine(ink.copy(alpha=.65f),Offset(px(selected),18*sy),Offset(px(selected),178*sy),strokeWidth=sx,pathEffect=cursorDash)
                    all.forEachIndexed {i,values->
                        val center=Offset(px(selected),py(values[selected].toDouble()))
                        drawCircle(colors[i].copy(alpha=.24f),8*sx,center)
                        drawCircle(colors[i],4*sx,center)
                        drawCircle(surfaceBg,4*sx,center,style=Stroke(2*sx))
                    }
                }
            }
        }
        if(data.cutoff>0){
            Surface(shape=RoundedCornerShape(16.dp),color=innerBg,border=BorderStroke(.5.dp,innerStroke)){
                Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        Text(data.month.atDay(selected+1).format(DateTimeFormatter.ofPattern("d MMMM yyyy").withLocale(UiCopy.locale)),Modifier.weight(1f),fontSize=11.sp,fontWeight=FontWeight.SemiBold)
                        val cur=all[0][selected];val prev=all[1][selected]
                        if(!hidden && prev!=0L){
                            val delta=((cur-prev).toDouble()/abs(prev.toDouble())*100.0)
                            val pos=delta>=0.0
                            val badgeColor=if(pos)positiveInk else negativeInk
                            Surface(shape=CircleShape,color=badgeColor.copy(alpha=.14f)){
                                Text(String.format(Locale.US,"%+.1f%% vs prev",delta),Modifier.padding(horizontal=8.dp,vertical=3.dp),fontSize=9.sp,fontWeight=FontWeight.SemiBold,color=badgeColor,style=LocalTextStyle.current.copy(fontFeatureSettings="tnum"))
                            }
                        }
                    }
                    Column(verticalArrangement=Arrangement.spacedBy(7.dp)){
                        labels.forEachIndexed {i,label->
                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                Row(Modifier.weight(1f),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                    Box(Modifier.size(6.dp).background(colors[i],CircleShape))
                                    Text(label,fontSize=11.sp,color=muted,maxLines=1,overflow=TextOverflow.Ellipsis)
                                }
                                V6MoneyText(visibleMoney(hidden,all[i][selected]),fontSize=12.sp,fontWeight=if(i==0)FontWeight.SemiBold else FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }else Caption(v6Text("Belum ada aktivitas pada periode ini.","No activity in this period yet."))
    }
}

@Composable fun V6PeriodTable(model:V6FlowData.Presentation,mode:String,hidden:Boolean) {
    fun values(series:V6FlowData.Series)=listOf(series.current,series.previous,series.average).map {if(series.cutoff>0)it[series.cutoff-1]else 0L}
    val income=values(model.income);val expense=values(model.spending)
    val dark=MaterialTheme.colorScheme.background==Color.Black
    val positiveInk=if(dark)Mint else MaterialTheme.colorScheme.secondary
    val negativeInk=if(dark)Coral else MaterialTheme.colorScheme.error
    val rows=when(mode){
        "Income"->listOf(Triple(UiCopy.text("Income"),income,positiveInk))
        "Spending"->listOf(Triple(UiCopy.text("Expense"),expense,Lavender))
        else->listOf(Triple(UiCopy.text("Income"),income,positiveInk),Triple(UiCopy.text("Expense"),expense,Lavender),Triple(v6Text("Selisih","Difference"),income.zip(expense){a,b->a-b},null))
    }
    fun compact(value:Long)=if(hidden)"••••" else NumberFormat.getNumberInstance(UiCopy.locale).apply {minimumFractionDigits=if(DisplayMoney.decimals)2 else 1;maximumFractionDigits=minimumFractionDigits}.format(BigDecimal.valueOf(value,8))
    val badgeBg=if(dark)Color.Black.copy(alpha=.45f) else MaterialTheme.colorScheme.background.copy(alpha=.8f)
    val badgeStroke=if(dark)Color.White.copy(alpha=.07f) else MaterialTheme.colorScheme.outline.copy(alpha=.6f)
    Panel {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
            Text(v6Text("Ringkasan periode","Period summary"),fontSize=13.sp,fontWeight=FontWeight.SemiBold)
            Surface(shape=CircleShape,color=badgeBg,border=BorderStroke(1.dp,badgeStroke)){
                Text(v6Text("Juta IDR","IDR millions"),Modifier.padding(horizontal=9.dp,vertical=4.dp),fontSize=9.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top=2.dp),verticalAlignment=Alignment.CenterVertically){
            listOf(
                v6Text("Metrik","Metric"),
                model.chart.month.format(DateTimeFormatter.ofPattern("MMM").withLocale(UiCopy.locale)),
                model.chart.month.minusMonths(1).format(DateTimeFormatter.ofPattern("MMM").withLocale(UiCopy.locale)),
                v6Text("Rerata 3b","3M avg")
            ).forEachIndexed {i,label->
                Text(label,Modifier.weight(if(i==0)1.25f else 1f),fontSize=10.sp,fontWeight=FontWeight.Medium,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis,textAlign=if(i==0)TextAlign.Start else TextAlign.End)
            }
        }
        HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha=.4f))
        rows.forEachIndexed {rowIdx,(label,amounts,dotColor)->
            Row(Modifier.fillMaxWidth().padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
                Row(Modifier.weight(1.25f),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
                    val resolvedDot=dotColor?:if(amounts[0]>=0)positiveInk else negativeInk
                    Box(Modifier.size(6.dp).background(resolvedDot,CircleShape))
                    Text(label,fontSize=12.sp,fontWeight=FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                amounts.forEachIndexed {i,value->
                    val tint=when {
                        hidden -> MaterialTheme.colorScheme.onSurface
                        i==0 && dotColor==null -> if(value>=0)positiveInk else negativeInk
                        i==0 -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Text(
                        compact(value),
                        Modifier.weight(1f).semantics {contentDescription=if(hidden)"••••"else DisplayMoney.format(value)},
                        fontSize=12.sp,
                        fontWeight=if(i==0)FontWeight.SemiBold else FontWeight.Normal,
                        color=tint,
                        style=LocalTextStyle.current.copy(fontFeatureSettings="tnum"),
                        maxLines=1,
                        textAlign=TextAlign.End
                    )
                }
            }
            if(rowIdx<rows.lastIndex)HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha=.25f))
        }
    }
}
