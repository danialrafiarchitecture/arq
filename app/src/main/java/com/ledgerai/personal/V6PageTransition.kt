package com.ledgerai.personal

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/** Same root transition for all four destinations; one reversible preset for deeper pages. */
@Composable fun V6PageTransition(route:String,depth:Int,content:@Composable (String)->Unit){
    val reduce=LocalV6ReduceMotion.current;val pixels=with(LocalDensity.current){24.dp.roundToPx()}
    AnimatedContent(targetState=route to depth,contentKey={it.first},transitionSpec={
        if(reduce)EnterTransition.None togetherWith ExitTransition.None
        else {
            val roots=initialState.first in V6Navigation.roots&&targetState.first in V6Navigation.roots
            val forward=if(roots)V6Navigation.roots.indexOf(targetState.first)>V6Navigation.roots.indexOf(initialState.first)else targetState.second>=initialState.second
            val distance=(if(roots)pixels*2/3 else pixels)*(if(forward)1 else -1)
            val enter=(fadeIn(tween(200,30)) + slideInHorizontally(tween(if(roots)260 else 240,easing=V6Ease)){distance}).let {
                if(!roots && forward) it + scaleIn(tween(240,easing=V6Ease),initialScale=.985f) else it
            }
            val exit=fadeOut(tween(120)) + slideOutHorizontally(tween(if(roots)240 else 220,easing=V6Ease)){-distance/2}
            (enter togetherWith exit).using(null)
        }
    },label="ARQ page transition"){content(it.first)}
}
