package com.ledgerai.personal

import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner



@Composable fun heroWavePhase():Float {
    val context=LocalContext.current
    val owner=LocalLifecycleOwner.current
    var resumed by remember {mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))}
    DisposableEffect(owner) {
        val observer=LifecycleEventObserver {_,_->resumed=owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)}
        owner.lifecycle.addObserver(observer)
        onDispose {owner.lifecycle.removeObserver(observer)}
    }
    val reduced=android.provider.Settings.Global.getFloat(context.contentResolver,android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,1f)==0f
    if(!resumed||reduced)return .5f
    return rememberInfiniteTransition(label="hero wave").animateFloat(.15f,.85f,infiniteRepeatable(tween(ArqMotion.Aura,easing=LinearEasing),RepeatMode.Reverse),label="warm wave phase").value
}

