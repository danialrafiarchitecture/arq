package com.ledgerai.personal

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

/** HTML `.segments`: one continuous track, 4px inset/gap and an inset active capsule. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun V6SegmentedTabs(options:List<String>,selected:String,select:(String)->Unit,labels:(String)->String={UiCopy.text(it)}) {
    BoxWithConstraints(Modifier.fillMaxWidth().height(44.dp)) {
        val scroll=rememberScrollState()
        val width=if(options.size>3)(maxWidth-8.dp)*.29f else (maxWidth-8.dp-4.dp*(options.size-1))/options.size.coerceAtLeast(1)
        val density=androidx.compose.ui.platform.LocalDensity.current
        LaunchedEffect(selected,options,maxWidth){if(options.size>3)scroll.animateScrollTo(with(density){((width+4.dp)*options.indexOf(selected).coerceAtLeast(0)).roundToPx()})}
        Surface(shape=CircleShape,color=MaterialTheme.colorScheme.surface){
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 36.dp){
                Row(Modifier.fillMaxWidth().padding(4.dp).horizontalScroll(scroll),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    options.forEach {option->
                        val active=selected==option
                        Surface(onClick={select(option)},modifier=Modifier.width(width).height(36.dp).semantics {role=Role.Tab;this.selected=active},shape=CircleShape,color=if(active)MaterialTheme.colorScheme.onBackground else androidx.compose.ui.graphics.Color.Transparent,contentColor=if(active)MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurfaceVariant){
                            Box(Modifier.padding(horizontal=8.dp),contentAlignment=Alignment.Center){Text(labels(option),fontSize=12.sp,fontWeight=FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis)}
                        }
                    }
                }
            }
        }
    }
}

/** HTML `.v3-type-tabs` deliberately has separate pills rather than a track. */
@Composable fun V6CaptureTypes(options:List<String>,selected:String,select:(String)->Unit) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(9.dp)){
        options.forEach {option->Surface(onClick={select(option)},modifier=Modifier.weight(1f).height(34.dp),shape=CircleShape,color=if(option==selected)MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.surface,contentColor=if(option==selected)MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurfaceVariant){Box(contentAlignment=Alignment.Center){Text(UiCopy.text(option),fontSize=10.sp,maxLines=1)}}}
    }
}
