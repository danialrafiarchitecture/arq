package com.ledgerai.personal

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*

/** Full-width connected lateral slide between root tabs matching V6Dock; spatial push/pop for deeper pages. */
@Composable fun V6PageTransition(route: String, depth: Int, content: @Composable (String) -> Unit) {
    val reduce = LocalV6ReduceMotion.current
    AnimatedContent(
        targetState = route to depth,
        contentKey = { it.first },
        transitionSpec = {
            if (reduce) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                val roots = initialState.first in V6Navigation.roots && targetState.first in V6Navigation.roots
                if (roots) {
                    val direction = if (
                        V6Navigation.roots.indexOf(targetState.first) > V6Navigation.roots.indexOf(initialState.first)
                    ) 1 else -1
                    val enter = slideInHorizontally(tween(340, easing = V6Ease)) { fullWidth ->
                        direction * fullWidth
                    } + fadeIn(tween(240, delayMillis = 20))
                    val exit = slideOutHorizontally(tween(340, easing = V6Ease)) { fullWidth ->
                        -direction * fullWidth
                    } + fadeOut(tween(180))
                    (enter togetherWith exit).using(SizeTransform(clip = false))
                } else {
                    val forward = targetState.second >= initialState.second
                    val enter = slideInHorizontally(tween(280, easing = V6Ease)) { w ->
                        if (forward) w / 3 else -w / 5
                    } + fadeIn(tween(210, delayMillis = 20)) +
                        if (forward) scaleIn(tween(280, easing = V6Ease), initialScale = .985f) else EnterTransition.None
                    val exit = slideOutHorizontally(tween(260, easing = V6Ease)) { w ->
                        if (forward) -w / 5 else w / 3
                    } + fadeOut(tween(170))
                    (enter togetherWith exit).using(SizeTransform(clip = false))
                }
            }
        },
        label = "ARQ page transition"
    ) {
        content(it.first)
    }
}
