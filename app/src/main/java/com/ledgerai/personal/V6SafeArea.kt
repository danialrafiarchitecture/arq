package com.ledgerai.personal

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Rect
import android.view.View
import android.view.ViewTreeObserver
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

private fun Context.hostActivity():Activity?=when(this){is Activity->this;is ContextWrapper->if(baseContext===this)null else baseContext.hostActivity();else->null}

/** Some OEM dialogs start below the status bar yet receive full-display height.
 * Their root bottom can extend beyond the visible display. Insets alone miss this. */
private fun visibleBottomOverlap(view:View,ime:Int):Int? {
    val root=view.rootView
    if(!root.isLaidOut||root.height<=0)return null
    val frame=Rect();root.getWindowVisibleDisplayFrame(frame)
    if(frame.height()<=0)return null
    val origin=IntArray(2);root.getLocationOnScreen(origin)
    val host=view.context.hostActivity()
    val windowBottom=if(android.os.Build.VERSION.SDK_INT>=30)host?.windowManager?.currentWindowMetrics?.bounds?.bottom
        else android.graphics.Point().also {view.display?.getRealSize(it)}.y.takeIf {it>0}
    val visibleBottom=if(ime>0&&windowBottom!=null)minOf(frame.bottom,windowBottom-ime)else frame.bottom
    return (origin[1]+root.height-visibleBottom).coerceAtLeast(0)
}

/** Raw, unconsumed safe area + ergonomic gap, relative to THIS window's real position.
 * Visible-frame measurement handles dialog offsets, navigation and resized keyboards
 * without adding an IME inset twice. No caller should stack navigationBars/imePadding. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun v6BottomClearance(gap:Dp=24.dp):Dp {
    val view=LocalView.current;val density=LocalDensity.current
    val system=WindowInsets.systemBarsIgnoringVisibility.getBottom(density)
    val gesture=WindowInsets.mandatorySystemGestures.getBottom(density)
    val composeIme=WindowInsets.ime.getBottom(density)
    val host= view.context.hostActivity()?.window?.decorView?.let {ViewCompat.getRootWindowInsets(it)}
    val bars=host?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.systemBars())
    val ime=maxOf(composeIme,ViewCompat.getRootWindowInsets(view)?.getInsets(WindowInsetsCompat.Type.ime())?.bottom?:0,host?.getInsets(WindowInsetsCompat.Type.ime())?.bottom?:0)
    val latestIme by rememberUpdatedState(ime)
    val dialogOffset=if(view.parent is DialogWindowProvider)bars?.top?:0 else 0
    val fallback=maxOf(system,gesture,ime,(bars?.bottom?:0)+dialogOffset)
    var observed by remember(view){mutableStateOf(visibleBottomOverlap(view,ime))}
    DisposableEffect(view){
        val listener=ViewTreeObserver.OnGlobalLayoutListener {observed=visibleBottomOverlap(view,latestIme)}
        view.viewTreeObserver.addOnGlobalLayoutListener(listener)
        onDispose {if(view.viewTreeObserver.isAlive)view.viewTreeObserver.removeOnGlobalLayoutListener(listener)}
    }
    val covered=visibleBottomOverlap(view,ime)?:observed?:fallback
    return with(density){covered.toDp()}.coerceAtLeast(24.dp)+gap
}


/** BasicTextField keeps its caret visible as the layout changes. Ask enclosing scroll
 * containers to reveal the field on focus as well, without refocusing after IME changes. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun Modifier.v6RevealOnFocus():Modifier {
    val requester=remember {BringIntoViewRequester()}
    var focused by remember {mutableStateOf(false)}
    LaunchedEffect(focused){
        if(focused){
            withFrameNanos {}
            requester.bringIntoView()
        }
    }
    return bringIntoViewRequester(requester).onFocusChanged {focused=it.isFocused}
}
