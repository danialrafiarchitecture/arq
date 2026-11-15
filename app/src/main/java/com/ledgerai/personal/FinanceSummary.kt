package com.ledgerai.personal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun visibleMoney(hidden:Boolean,amount:Long)=if(hidden)"••••" else DisplayMoney.format(amount)

@Composable fun MoneyVisibilityButton(hidden:Boolean,toggle:()->Unit) {
    IconButton(toggle,Modifier.size(40.dp)) {Icon(if(hidden)ArqIcons.VisibilityOff else ArqIcons.Visibility,v6Text(if(hidden)"Tampilkan nominal"else"Sembunyikan nominal",if(hidden)"Show amounts"else"Hide amounts"))}
}

@Composable fun GradientSummaryCard(title:String,hidden:Boolean,toggle:()->Unit,tone:V6SummaryTone=V6SummaryTone.Neutral,content:@Composable ColumnScope.()->Unit) {
    CompositionLocalProvider(LocalV6SummaryTone provides tone,LocalV6InsideSummary provides true,LocalContentColor provides v6SummaryInk(tone)){
    Column(Modifier.fillMaxWidth().v6BrightSurface(tone==V6SummaryTone.Straw).background(v6SummaryBackground(tone),RoundedCornerShape(28.dp)).padding(start=24.dp,end=24.dp,top=19.dp,bottom=24.dp),verticalArrangement=Arrangement.spacedBy(17.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Text(UiCopy.text(title),Modifier.weight(1f),fontSize=11.sp,color=v6SummaryMuted(tone))
            CompositionLocalProvider(LocalContentColor provides HeroForeground) {V6MoneyControls(hidden,toggle)}
        }
        content()
    }
    }
}
