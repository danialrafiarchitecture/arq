package com.ledgerai.personal

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import java.time.*
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun V6DatePicker(initial:LocalDate,choose:(LocalDate)->Unit) {
    var month by remember(initial){mutableStateOf(YearMonth.from(initial))}
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
        IconButton({month=month.minusMonths(1)}){Icon(CoolIcons.Back,v6Text("Bulan sebelumnya","Previous month"))}
        MonthPicker(month,emptyList()){month=it}
        IconButton({month=month.plusMonths(1)}){Icon(CoolIcons.Forward,v6Text("Bulan berikutnya","Next month"))}
    }
    val weekdays=if(UiCopy.language=="en")listOf("M","T","W","T","F","S","S")else listOf("S","S","R","K","J","S","M")
    Row{weekdays.forEach {Text(it,Modifier.weight(1f),fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,textAlign=TextAlign.Center)}}
    val offset=month.atDay(1).dayOfWeek.value-1
    val cells=((offset+month.lengthOfMonth()+6)/7)*7
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 36.dp){
        (0 until cells step 7).forEach {start->Row(Modifier.fillMaxWidth()){
            repeat(7){column->val day=start+column-offset+1
                Box(Modifier.weight(1f).height(44.dp),contentAlignment=Alignment.Center){if(day in 1..month.lengthOfMonth()){
                    val date=month.atDay(day);val active=date==initial
                    Surface(onClick={choose(date)},modifier=Modifier.size(38.dp).semantics {selected=active;contentDescription=date.format(DateTimeFormatter.ofPattern("d MMMM yyyy").withLocale(UiCopy.locale))},shape=CircleShape,color=if(active)MaterialTheme.colorScheme.onBackground else androidx.compose.ui.graphics.Color.Transparent,contentColor=if(active)MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface){Box(contentAlignment=Alignment.Center){Text(day.toString(),fontSize=12.sp,fontWeight=if(active)FontWeight.Medium else FontWeight.Normal)}}
                }}
            }
        }}
    }
}
