package com.ledgerai.personal

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color

enum class V6SummaryTone { Neutral,Straw,Charcoal }
val LocalV6InsideSummary=staticCompositionLocalOf {false}
val LocalV6SummaryTone=staticCompositionLocalOf {V6SummaryTone.Neutral}
@Composable fun v6SummaryBackground(tone:V6SummaryTone)=when(tone){V6SummaryTone.Neutral->MaterialTheme.colorScheme.surface;V6SummaryTone.Straw->Color(0xFFE8DCA9);V6SummaryTone.Charcoal->Color(0xFF24261F)}
@Composable fun v6SummaryInk(tone:V6SummaryTone)=when(tone){V6SummaryTone.Neutral->MaterialTheme.colorScheme.onSurface;V6SummaryTone.Straw->Color(0xFF27291F);V6SummaryTone.Charcoal->Color(0xFFF5F1E5)}
@Composable fun v6SummaryMuted(tone:V6SummaryTone)=when(tone){V6SummaryTone.Neutral->MaterialTheme.colorScheme.onSurfaceVariant;V6SummaryTone.Straw->Color(0xFF696650);V6SummaryTone.Charcoal->Color(0xFFC1C0AB)}
