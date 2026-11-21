package com.ledgerai.personal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun visibleMoney(hidden:Boolean,amount:Long)=if(hidden)"••••" else DisplayMoney.format(amount)

@Composable fun MoneyVisibilityButton(hidden:Boolean,toggle:()->Unit) {
    IconButton(toggle,Modifier.size(40.dp)) {Icon(if(hidden)ArqIcons.VisibilityOff else ArqIcons.Visibility,v6Text(if(hidden)"Tampilkan nominal"else"Sembunyikan nominal",if(hidden)"Show amounts"else"Hide amounts"))}
}

@Composable fun GradientSummaryCard(title:String,hidden:Boolean,toggle:()->Unit,tone:V6SummaryTone=V6SummaryTone.Neutral,content:@Composable ColumnScope.()->Unit) {
    val dark=MaterialTheme.colorScheme.background==Color.Black
    val shape=RoundedCornerShape(28.dp)
    val cardModifier=when(tone){
        V6SummaryTone.Neutral->Modifier
            .background(
                if(dark)Brush.verticalGradient(listOf(Color(0xFF181915),Color(0xFF10110F)))
                else Brush.verticalGradient(listOf(Color(0xFFF4F1EA),Color(0xFFECE8DF))),
                shape
            )
            .border(1.dp,if(dark)Color.White.copy(alpha=.08f) else MaterialTheme.colorScheme.outline.copy(alpha=.65f),shape)
        V6SummaryTone.Straw->Modifier.background(v6SummaryBackground(tone),shape)
        V6SummaryTone.Charcoal->Modifier
            .background(Brush.verticalGradient(listOf(Color(0xFF282A22),Color(0xFF1F211A))),shape)
            .border(1.dp,Color.White.copy(alpha=.08f),shape)
    }
    CompositionLocalProvider(LocalV6SummaryTone provides tone,LocalV6InsideSummary provides true,LocalContentColor provides v6SummaryInk(tone)){
        Column(
            Modifier
                .fillMaxWidth()
                .v6BrightSurface(tone==V6SummaryTone.Straw)
                .then(cardModifier)
                .padding(start=24.dp,end=24.dp,top=19.dp,bottom=24.dp),
            verticalArrangement=Arrangement.spacedBy(16.dp)
        ) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Text(UiCopy.text(title),Modifier.weight(1f),fontSize=11.sp,color=v6SummaryMuted(tone))
                CompositionLocalProvider(LocalContentColor provides HeroForeground) {V6MoneyControls(hidden,toggle)}
            }
            content()
        }
    }
}
