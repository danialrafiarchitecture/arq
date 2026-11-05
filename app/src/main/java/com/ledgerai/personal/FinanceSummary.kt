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
    IconButton(toggle) {Icon(if(hidden)ArqIcons.VisibilityOff else ArqIcons.Visibility,if(hidden)"Show amounts" else "Hide amounts")}
}

@Composable fun GradientSummaryCard(title:String,hidden:Boolean,toggle:()->Unit,content:@Composable ColumnScope.()->Unit) {
    Column(Modifier.fillMaxWidth().background(HeroGradient,RoundedCornerShape(28.dp)).padding(22.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Text(UiCopy.text(title),Modifier.weight(1f),fontSize=11.sp,letterSpacing=1.5.sp,color=HeroForeground)
            CompositionLocalProvider(LocalContentColor provides HeroForeground) {MoneyVisibilityButton(hidden,toggle)}
        }
        content()
    }
}
