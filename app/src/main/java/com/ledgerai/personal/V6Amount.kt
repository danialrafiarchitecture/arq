package com.ledgerai.personal

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

/** Fit normal amounts on one line; very large values remain fully readable by scrolling. */
@Composable fun V6MoneyText(text:String,modifier:Modifier=Modifier,fontSize:TextUnit=32.sp,fontWeight:FontWeight=FontWeight.Bold,color:Color=LocalContentColor.current,maxLines:Int=1,overflow:TextOverflow=TextOverflow.Clip) {
    val measurer=rememberTextMeasurer();val density=LocalDensity.current
    val style=LocalTextStyle.current.copy(fontSize=fontSize,fontWeight=fontWeight,fontFeatureSettings="tnum")
    BoxWithConstraints(modifier) {
        val measured=measurer.measure(AnnotatedString(text),style=style,softWrap=false,maxLines=1)
        val available=with(density){maxWidth.toPx()}
        val adjusted=if(measured.size.width>available)(fontSize.value*available/measured.size.width).coerceAtLeast(minOf(12f,fontSize.value)).sp else fontSize
        Text(
            text,
            fontSize=adjusted,
            lineHeight=(adjusted.value*1.2f).sp,
            letterSpacing=if(fontSize.value>=28f)(-1.15).sp else if(fontSize.value>=18f)(-.5).sp else 0.sp,
            fontWeight=fontWeight,
            color=color,
            style=style,
            maxLines=1,
            softWrap=false,
            modifier=Modifier.horizontalScroll(rememberScrollState())
        )
    }
}
