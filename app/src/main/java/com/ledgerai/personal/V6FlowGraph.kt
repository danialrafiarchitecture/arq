package com.ledgerai.personal

import android.graphics.Paint
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.core.content.res.ResourcesCompat
import java.time.format.DateTimeFormatter
import java.math.BigDecimal
import java.text.NumberFormat
import kotlin.math.*

/** Native equivalent of overlayChart/smoothPath from the actual HTML V6 source. */
@Composable fun V6ComparisonGraph(data:V6FlowData.Series,hidden:Boolean) {
    val colors=listOf(Color(0xFFE8BC00),Color(0xFFA59ACD),Color(0xFF879B85))
    val labels=listOf(v6Text("Bulan ini","This month"),v6Text("Bulan lalu","Last month"),v6Text("Rata-rata 3 bulan","3-month average"))
    val all=listOf(data.current,data.previous,data.average)
    var selected by remember(data){mutableIntStateOf((data.cutoff-1).coerceAtLeast(0))}
    var entered by remember(data){mutableStateOf(false)}
    LaunchedEffect(data){entered=true}
    val reveal by animateFloatAsState(if(entered)1f else 0f,tween(if(LocalV6ReduceMotion.current)0 else 700,easing=V6Ease),label="V6 overlay chart")
    val grid=MaterialTheme.colorScheme.outline;val ink=MaterialTheme.colorScheme.onBackground;val muted=MaterialTheme.colorScheme.onSurfaceVariant;val background=MaterialTheme.colorScheme.background
    val context=LocalContext.current
    val typeface=remember(context){ResourcesCompat.getFont(context,R.font.inter_regular)}
    Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(13.dp)){
            labels.forEachIndexed {i,label->Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){Box(Modifier.size(7.dp).background(colors[i],RoundedCornerShape(2.dp)));Text(label,fontSize=9.sp,color=muted,maxLines=1)}}
        }
        val description=if(hidden)v6Text("Grafik perbandingan; nominal disembunyikan.","Comparison chart; amounts hidden.")else if(data.cutoff==0)v6Text("Belum ada aktivitas pada periode ini.","No activity in this period yet.")else labels.mapIndexed {i,label->"$label ${DisplayMoney.format(all[i][selected])}"}.joinToString(". ")
        BoxWithConstraints(Modifier.fillMaxWidth().padding(top=6.dp)){
            val density=LocalDensity.current
            val sx=with(density){maxWidth.toPx()}/364f
            val sy=with(density){206.dp.toPx()}/206f
            val grain=remember(sx,sy){buildList {for(y in 0..41)for(x in 0..73)add(Offset((x*5+1)*sx,(y*5+1)*sy))}}
            fun selectAt(x:Float){if(data.cutoff>0)selected=(((x/sx-34f)/312f)*(data.cutoff-1)).roundToInt().coerceIn(0,data.cutoff-1)}
            val interactions=Modifier.fillMaxWidth().height(206.dp).semantics {
                contentDescription=description
                if(data.cutoff>0){stateDescription=data.month.atDay(selected+1).toString();customActions=listOf(CustomAccessibilityAction(v6Text("Hari sebelumnya","Previous day")){selected=(selected-1).coerceAtLeast(0);true},CustomAccessibilityAction(v6Text("Hari berikutnya","Next day")){selected=(selected+1).coerceAtMost(data.cutoff-1);true})}
                if(data.cutoff>1){progressBarRangeInfo=ProgressBarRangeInfo((selected+1).toFloat(),1f..data.cutoff.toFloat(),data.cutoff-2);setProgress {value->selected=(value.roundToInt()-1).coerceIn(0,data.cutoff-1);true}}
            }.pointerInput(data){detectTapGestures {selectAt(it.x)}}.pointerInput(data){detectDragGestures {change,_->change.consume();selectAt(change.position.x)}}
            Canvas(interactions){
                val visible=all.flatMap {it.take(data.cutoff)}
                // Whole-million grid rounding matches the SVG; paise remain exact in the readout.
                val unit=100_000_000.0
                val minimum=floor((visible.minOrNull()?:0L).coerceAtMost(0)/unit)*unit
                val maximum=(ceil((visible.maxOrNull()?:0L).coerceAtLeast(0)/unit)*unit).coerceAtLeast(minimum+unit)
                val range=maximum-minimum
                fun px(i:Int)= (34f+if(data.cutoff<=1)0f else i*312f/(data.cutoff-1))*sx
                fun py(value:Double)=(174f-(value-minimum)/range*150f).toFloat()*sy
                val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply {color=muted.toArgb();textSize=9*sx;this.typeface=typeface}
                repeat(4){i->val value=minimum+i*range/3;val y=py(value);drawLine(grid,Offset(34*sx,y),Offset(346*sx,y),strokeWidth=sx,pathEffect=PathEffect.dashPathEffect(floatArrayOf(2*sx,5*sx)))
                    paint.textAlign=Paint.Align.RIGHT;drawContext.canvas.nativeCanvas.drawText(if(hidden)"•"else String.format(java.util.Locale.US,"%.0f",value/unit),26*sx,y+3*sy,paint)}
                paint.textAlign=Paint.Align.LEFT;drawContext.canvas.nativeCanvas.drawText(v6Text("Rp jt","Rp M"),0f,12*sy,paint)
                clipRect(left=34*sx,right=(34+312*reveal)*sx){
                    all.indices.reversed().forEach {series->if(data.cutoff>0){
                        val points=all[series].take(data.cutoff).mapIndexed {i,value->Offset(px(i),py(value.toDouble()))}
                        val line=Path().apply {moveTo(points[0].x,points[0].y);points.zipWithNext().forEach {(a,b)->val mid=(a.x+b.x)/2;cubicTo(mid,a.y,mid,b.y,b.x,b.y)}}
                        val area=Path().apply {addPath(line);lineTo(px(data.cutoff-1),py(minimum));lineTo(px(0),py(minimum));close()}
                        drawPath(area,Brush.verticalGradient(listOf(colors[series].copy(alpha=.3f),colors[series].copy(alpha=.02f)),startY=24*sy,endY=174*sy))
                        clipPath(area){drawPoints(grain,PointMode.Points,colors[series].copy(alpha=.7f),strokeWidth=sx)}
                        drawPath(line,colors[series],style=Stroke(2*sx,cap=StrokeCap.Round,join=StrokeJoin.Round))
                    }}
                }
                if(data.cutoff>0){
                    paint.textAlign=Paint.Align.CENTER
                    val step=ceil(data.cutoff/9.0).toInt().coerceAtLeast(1)
                    (0 until data.cutoff).filter {it%step==0||it==data.cutoff-1}.forEach {i->drawContext.canvas.nativeCanvas.drawText((i+1).toString(),px(i),197*sy,paint)}
                    drawLine(ink.copy(alpha=.7f),Offset(px(selected),18*sy),Offset(px(selected),178*sy),strokeWidth=sx,pathEffect=PathEffect.dashPathEffect(floatArrayOf(3*sx,4*sx)))
                    all.forEachIndexed {i,values->val center=Offset(px(selected),py(values[selected].toDouble()));drawCircle(colors[i],4*sx,center);drawCircle(background,4*sx,center,style=Stroke(2*sx))}
                }
            }
        }
        if(data.cutoff>0)Surface(shape=RoundedCornerShape(20.dp),color=MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,grid)){
            Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(data.month.atDay(selected+1).format(DateTimeFormatter.ofPattern("d MMMM yyyy").withLocale(UiCopy.locale)),Modifier.weight(1f),fontSize=10.sp,fontWeight=FontWeight.SemiBold);Text(v6Text("Kumulatif · geser grafik","Cumulative · scrub chart"),fontSize=9.sp,color=muted)}
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){labels.forEachIndexed {i,label->Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(7.dp)){Text(label,fontSize=9.sp,color=muted,maxLines=1);V6MoneyText(visibleMoney(hidden,all[i][selected]),fontSize=12.sp,fontWeight=FontWeight.SemiBold)}}}
            }
        }else Caption(v6Text("Belum ada aktivitas pada periode ini.","No activity in this period yet."))
    }
}

@Composable fun V6PeriodTable(model:V6FlowData.Presentation,mode:String,hidden:Boolean) {
    fun values(series:V6FlowData.Series)=listOf(series.current,series.previous,series.average).map {if(series.cutoff>0)it[series.cutoff-1]else 0L}
    val income=values(model.income);val expense=values(model.spending)
    val rows=when(mode){"Income"->listOf(UiCopy.text("Income") to income);"Spending"->listOf(UiCopy.text("Expense") to expense);else->listOf(UiCopy.text("Income") to income,UiCopy.text("Expense") to expense,v6Text("Selisih","Difference") to income.zip(expense){a,b->a-b})}
    fun compact(value:Long)=if(hidden)"••••"else NumberFormat.getNumberInstance(UiCopy.locale).apply {minimumFractionDigits=if(DisplayMoney.decimals)2 else 1;maximumFractionDigits=minimumFractionDigits}.format(BigDecimal.valueOf(value,8))
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(14.dp)){
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(v6Text("Ringkasan periode","Period summary"),fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant);Text(v6Text("Dalam juta rupiah","IDR millions"),fontSize=9.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
        Row{listOf(v6Text("Metrik","Metric"),model.chart.month.format(DateTimeFormatter.ofPattern("MMM").withLocale(UiCopy.locale)),model.chart.month.minusMonths(1).format(DateTimeFormatter.ofPattern("MMM").withLocale(UiCopy.locale)),v6Text("Rerata\n3 bln","3-month\navg")).forEachIndexed {i,label->Text(label,Modifier.weight(if(i==0)1.25f else 1f),fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,textAlign=if(i==0)TextAlign.Start else TextAlign.End)}}
        HorizontalDivider(color=MaterialTheme.colorScheme.outline)
        rows.forEach {(label,amounts)->Row(Modifier.fillMaxWidth()){Text(label,Modifier.weight(1.25f),fontSize=11.sp);amounts.forEachIndexed {i,value->Text(compact(value),Modifier.weight(1f).semantics {contentDescription=if(hidden)"••••"else DisplayMoney.format(value)},fontSize=11.sp,fontWeight=if(i==0)FontWeight.SemiBold else FontWeight.Normal,textAlign=TextAlign.End)}}}
    }
}
