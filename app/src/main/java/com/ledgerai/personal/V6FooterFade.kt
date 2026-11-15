package com.ledgerai.personal

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Fade the actual scrolling viewport BEFORE its clipping boundary, including above IME.
 * A footer gradient outside a reserved viewport cannot soften that viewport's hard cut.
 * Leave at least 48dp end content padding so the final row can scroll fully above the fade. */
fun Modifier.v6FooterFade(height:Dp=40.dp):Modifier=graphicsLayer {
    compositingStrategy=CompositingStrategy.Offscreen
}.drawWithContent {
    drawContent()
    if(size.height>0f)drawRect(
        Brush.verticalGradient(listOf(Color.Black,Color.Transparent),
            startY=(size.height-height.toPx()).coerceAtLeast(0f),endY=size.height),
        blendMode=BlendMode.DstIn)
}
