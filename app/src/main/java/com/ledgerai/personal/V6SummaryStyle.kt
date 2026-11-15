package com.ledgerai.personal

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics

enum class V6SummaryTone { Neutral,Straw,Charcoal }
val LocalV6InsideSummary=staticCompositionLocalOf {false}
val LocalV6SummaryTone=staticCompositionLocalOf {V6SummaryTone.Neutral}
val BrightCardInk=Color(0xFF191A18)
val BrightCardMuted=Color(0xFF424439)
internal val V6BrightSurfaceKey=SemanticsPropertyKey<Boolean>("V6 bright surface")
internal fun Modifier.v6BrightSurface(bright:Boolean=true)=if(bright)semantics {this[V6BrightSurfaceKey]=true}else this
/** Bright yellow/straw cards use the same dark ink in Light and OLED. */
@Composable fun V6BrightCardContent(content:@Composable ()->Unit) {
    CompositionLocalProvider(LocalContentColor provides BrightCardInk,LocalTextStyle provides LocalTextStyle.current.copy(color=BrightCardInk),LocalV6InsideSummary provides true,LocalV6SummaryTone provides V6SummaryTone.Straw,content=content)
}
@Composable fun v6SummaryBackground(tone:V6SummaryTone)=when(tone){V6SummaryTone.Neutral->MaterialTheme.colorScheme.surface;V6SummaryTone.Straw->Color(0xFFE8DCA9);V6SummaryTone.Charcoal->Color(0xFF24261F)}
@Composable fun v6SummaryInk(tone:V6SummaryTone)=when(tone){V6SummaryTone.Neutral->MaterialTheme.colorScheme.onSurface;V6SummaryTone.Straw->BrightCardInk;V6SummaryTone.Charcoal->Color(0xFFF5F1E5)}
@Composable fun v6SummaryMuted(tone:V6SummaryTone)=when(tone){V6SummaryTone.Neutral->MaterialTheme.colorScheme.onSurfaceVariant;V6SummaryTone.Straw->BrightCardMuted;V6SummaryTone.Charcoal->Color(0xFFC1C0AB)}
