package com.ledgerai.personal

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import kotlin.math.abs

/** HTML changeHero: 680ms, outgoing 250dp/.91, incoming 35dp/.94; no delayed action. */
@Composable internal fun V6WalletStack(
    count:Int,current:Int,select:(Int)->Unit,color:(Int)->Color,label:(Int)->String,
    card:@Composable (index:Int,modifier:Modifier,interactive:Boolean)->Unit
) {
    val reduced=LocalV6ReduceMotion.current
    val haptic=LocalHapticFeedback.current
    val progress=remember {Animatable(1f)}
    var previous by remember {mutableIntStateOf(current)}
    var outgoing by remember {mutableStateOf<Int?>(null)}
    var direction by remember {mutableIntStateOf(1)}
    LaunchedEffect(current,count,reduced){
        val old=previous;previous=current
        if(old==current||old !in 0 until count||reduced){outgoing=null;progress.snapTo(1f)}
        else {
            direction=if((current-old+count)%count==1)1 else -1
            outgoing=old;progress.snapTo(0f)
            progress.animateTo(1f,tween(680,easing=LinearEasing))
            outgoing=null
        }
    }
    val threshold=with(LocalDensity.current){45.dp.toPx()}
    var drag by remember {mutableFloatStateOf(0f)}
    val tilt by animateFloatAsState(if(reduced)0f else (drag/threshold).coerceIn(-1f,1f)*1.2f,tween(if(reduced)0 else 180,easing=V6Ease),label="wallet touch tilt")
    Box(Modifier.fillMaxWidth().height(263.dp).testTag("v6-wallet-stack")
        .semantics {stateDescription="${current+1}/$count";customActions=listOf(CustomAccessibilityAction(v6Text("Kartu sebelumnya","Previous card")){select((current-1+count)%count);true},CustomAccessibilityAction(v6Text("Kartu berikutnya","Next card")){select((current+1)%count);true})}
        .pointerInput(count,current,threshold){detectVerticalDragGestures(
            onVerticalDrag={change,amount->change.consume();drag+=amount},onDragCancel={drag=0f},
            onDragEnd={if(abs(drag)>threshold){haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove);select((current+(if(drag<0)1 else -1)+count)%count)};drag=0f})}) {
        for(distance in listOf(2,1)){
            val index=(current+distance)%count
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom=3.dp).fillMaxWidth().height(226.dp)
                .graphicsLayer {
                    transformOrigin=TransformOrigin(.5f,1f)
                    translationX=(if(distance==1)4 else -3).dp.toPx()
                    translationY=(if(distance==1)-14 else -26).dp.toPx()
                    rotationZ=if(distance==1)-2.8f else 2.2f
                    scaleX=if(distance==1).96f else .91f;scaleY=scaleX
                }.background(color(index),RoundedCornerShape(28.dp)).clearAndSetSemantics {}){
                Text(label(index),Modifier.padding(horizontal=24.dp,vertical=17.dp),fontSize=11.sp,color=(if(color(index).luminance()>.35f)BrightCardInk else Color(0xFFF4F4EF)).copy(alpha=.75f),maxLines=1)
            }
        }
        card(current,Modifier.align(Alignment.BottomCenter).padding(bottom=3.dp).fillMaxWidth().height(226.dp)
            .testTag("v6-wallet-current").graphicsLayer {
                transformOrigin=TransformOrigin(.5f,1f)
                val p=V6Ease.transform(progress.value)
                translationY=direction*35.dp.toPx()*(1-p)
                rotationZ=tilt+direction*3f*(1-p)
                scaleX=.94f+.06f*p;scaleY=scaleX;alpha=.8f+.2f*p
            },true)
        outgoing?.let {old->card(old,Modifier.align(Alignment.BottomCenter).padding(bottom=3.dp).fillMaxWidth().height(226.dp)
            .clearAndSetSemantics {}.graphicsLayer {
                transformOrigin=TransformOrigin(.5f,1f)
                val p=FastOutSlowInEasing.transform(progress.value)
                translationY=-direction*250.dp.toPx()*p;rotationZ=-direction*6f*p
                scaleX=1f-.09f*p;scaleY=scaleX;alpha=1-p
            },false)}
    }
}
