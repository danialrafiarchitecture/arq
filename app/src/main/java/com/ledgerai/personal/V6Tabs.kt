package com.ledgerai.personal

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlin.math.roundToInt

/** HTML `.segments`: one continuous track, 4px inset/gap and a sliding inset active capsule. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun V6SegmentedTabs(options:List<String>,selected:String,select:(String)->Unit,labels:(String)->String={UiCopy.text(it)}) {
    val reduce=LocalV6ReduceMotion.current
    val haptic=LocalHapticFeedback.current
    val dark=MaterialTheme.colorScheme.background==Color.Black
    val borderColor=if(dark)Color.White.copy(alpha=.08f)else MaterialTheme.colorScheme.outline.copy(alpha=.7f)
    BoxWithConstraints(Modifier.fillMaxWidth().height(44.dp)) {
        val density=LocalDensity.current
        if(options.size<=3&&options.isNotEmpty()){
            val slotWidth=(maxWidth-8.dp-4.dp*(options.size-1))/options.size
            val selectedIndex=options.indexOf(selected).coerceAtLeast(0)
            val stepPx=with(density){(slotWidth+4.dp).toPx()}
            val capsulePx by animateFloatAsState(
                stepPx*selectedIndex,
                if(reduce)snap() else spring(dampingRatio=Spring.DampingRatioNoBouncy,stiffness=480f),
                label="v6 segmented capsule"
            )
            Surface(
                shape=CircleShape,
                color=MaterialTheme.colorScheme.surface,
                border=BorderStroke(1.dp,borderColor)
            ){
                Box(Modifier.fillMaxWidth().padding(4.dp)){
                    Box(
                        Modifier
                            .offset { IntOffset(capsulePx.roundToInt(),0) }
                            .width(slotWidth)
                            .height(36.dp)
                            .background(MaterialTheme.colorScheme.onBackground,CircleShape)
                    )
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                        options.forEach {option->
                            val active=selected==option
                            val ink by animateColorAsState(
                                if(active)MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurfaceVariant,
                                if(reduce)snap() else tween(160,easing=V6Ease),
                                label="v6 segmented ink"
                            )
                            Box(
                                Modifier
                                    .width(slotWidth)
                                    .height(36.dp)
                                    .clip(CircleShape)
                                    .semantics {role=Role.Tab;this.selected=active}
                                    .clickable {
                                        if(!active){
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            select(option)
                                        }
                                    }
                                    .padding(horizontal=8.dp),
                                contentAlignment=Alignment.Center
                            ){
                                Text(labels(option),fontSize=12.sp,fontWeight=if(active)FontWeight.SemiBold else FontWeight.Medium,color=ink,maxLines=1,overflow=TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }else {
            val scroll=rememberScrollState()
            val width=(maxWidth-8.dp)*.29f
            LaunchedEffect(selected,options,maxWidth){scroll.animateScrollTo(with(density){((width+4.dp)*options.indexOf(selected).coerceAtLeast(0)).roundToPx()})}
            Surface(shape=CircleShape,color=MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,borderColor)){
                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 36.dp){
                    Row(Modifier.fillMaxWidth().padding(4.dp).horizontalScroll(scroll),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                        options.forEach {option->
                            val active=selected==option
                            val bg by animateColorAsState(if(active)MaterialTheme.colorScheme.onBackground else Color.Transparent,if(reduce)snap() else tween(160,easing=V6Ease),label="v6 tab bg")
                            val fg by animateColorAsState(if(active)MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurfaceVariant,if(reduce)snap() else tween(160,easing=V6Ease),label="v6 tab fg")
                            Surface(onClick={if(!active){haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove);select(option)}},modifier=Modifier.width(width).height(36.dp).semantics {role=Role.Tab;this.selected=active},shape=CircleShape,color=bg,contentColor=fg){
                                Box(Modifier.padding(horizontal=8.dp),contentAlignment=Alignment.Center){Text(labels(option),fontSize=12.sp,fontWeight=if(active)FontWeight.SemiBold else FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis)}
                            }
                        }
                    }
                }
            }
        }
    }
}

/** HTML `.v3-type-tabs` deliberately has separate pills rather than a track. */
@Composable fun V6CaptureTypes(options:List<String>,selected:String,select:(String)->Unit,labels:(String)->String={when(it){"Receivables"->v6Text("Piutang","Receivables");else->UiCopy.text(it)}}) {
    val reduce=LocalV6ReduceMotion.current
    val haptic=LocalHapticFeedback.current
    BoxWithConstraints(Modifier.fillMaxWidth()){
        val scroll=rememberScrollState();val density=LocalDensity.current
        val width=(maxWidth-9.dp*(options.size.coerceAtMost(3)-1))/options.size.coerceIn(1,3)
        LaunchedEffect(selected,options,maxWidth){if(options.size>3){val i=options.indexOf(selected).coerceAtLeast(0);val start=with(density){((width+9.dp)*i).roundToPx()};val end=start+with(density){width.roundToPx()};if(start<scroll.value)scroll.animateScrollTo(start)else if(end>scroll.value+with(density){maxWidth.roundToPx()})scroll.animateScrollTo(end-with(density){maxWidth.roundToPx()})}}
        Row(Modifier.fillMaxWidth().horizontalScroll(scroll).testTag("capture-types"),horizontalArrangement=Arrangement.spacedBy(9.dp)){
            options.forEach {option->
                val active=option==selected
                val bg by animateColorAsState(if(active)MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.surface,if(reduce)snap() else tween(160,easing=V6Ease),label="capture type bg")
                val fg by animateColorAsState(if(active)MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurfaceVariant,if(reduce)snap() else tween(160,easing=V6Ease),label="capture type fg")
                Surface(onClick={if(!active){haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove);select(option)}},modifier=Modifier.width(width).height(34.dp).testTag("capture-type-$option").semantics {role=Role.Tab;this.selected=active},shape=CircleShape,color=bg,contentColor=fg){Box(Modifier.padding(horizontal=7.dp),contentAlignment=Alignment.Center){Text(labels(option),fontSize=10.sp,fontWeight=if(active)FontWeight.SemiBold else FontWeight.Normal,maxLines=1,overflow=TextOverflow.Ellipsis)}}
            }
        }
    }
}
