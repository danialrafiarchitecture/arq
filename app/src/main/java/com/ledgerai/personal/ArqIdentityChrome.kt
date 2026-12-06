package com.ledgerai.personal

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/** Signature top ambient radial glow that shifts smoothly across all app screens without cluttering content. */
@Composable
fun ArqAmbientBackdrop(screen: String, modifier: Modifier = Modifier) {
    val dark = MaterialTheme.colorScheme.background == Color.Black
    val reduce = LocalV6ReduceMotion.current
    val targetGlow = when (screen) {
        "Home", "Accounts", "Account" ->
            if (dark) Color(0xFFFBD102).copy(alpha = 0.11f) else Color(0xFFE8CA4B).copy(alpha = 0.07f)
        "Insight", "Transactions", "Transaction", "Search" ->
            if (dark) Color(0xFF5EC9A1).copy(alpha = 0.11f) else Color(0xFF347454).copy(alpha = 0.06f)
        "Plan", "Monthly Budgets", "Bills", "Goals", "Loans", "Calendar" ->
            if (dark) Color(0xFFE8CA4B).copy(alpha = 0.10f) else Color(0xFFD6B438).copy(alpha = 0.07f)
        "Assistant" ->
            if (dark) Color(0xFFFBD102).copy(alpha = 0.08f) else Color(0xFFE8CA4B).copy(alpha = 0.05f)
        else ->
            if (dark) Color(0xFFFBD102).copy(alpha = 0.07f) else Color(0xFFFBD102).copy(alpha = 0.04f)
    }
    val glowColor by animateColorAsState(
        targetValue = targetGlow,
        animationSpec = if (reduce) snap() else tween(450, easing = V6Ease),
        label = "arq ambient glow"
    )
    Box(modifier.fillMaxWidth().height(290.dp)) {
        Canvas(Modifier.matchParentSize()) {
            val radius = maxOf(size.width * 0.85f, size.height * 1.05f)
            drawRect(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to glowColor,
                        0.45f to glowColor.copy(alpha = glowColor.alpha * 0.42f),
                        1.0f to Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, -size.height * 0.12f),
                    radius = radius
                )
            )
        }
    }
}

fun Modifier.arqPressScale(interactionSource: MutableInteractionSource): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val reduce = LocalV6ReduceMotion.current
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduce) 0.985f else 1f,
        animationSpec = if (reduce) snap() else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 550f),
        label = "arq press scale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
