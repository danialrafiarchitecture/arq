package com.ledgerai.personal

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** One quiet state layer for every ARQ touch family; no expanding coloured splash. */
private data class V6PressIndication(val ink:Color,val reduced:Boolean):IndicationNodeFactory {
    override fun create(interactionSource:InteractionSource):Modifier.Node=PressNode(interactionSource,ink,reduced)
    private class PressNode(val source:InteractionSource,val ink:Color,val reduced:Boolean):Modifier.Node(),DrawModifierNode {
        val opacity=Animatable(0f);var animation:Job?=null
        override fun onAttach(){coroutineScope.launch {
            val presses=mutableSetOf<PressInteraction.Press>();var focused=false
            source.interactions.collect {event->
                when(event){is PressInteraction.Press->presses.add(event);is PressInteraction.Release->presses.remove(event.press);is PressInteraction.Cancel->presses.remove(event.press);is FocusInteraction.Focus->focused=true;is FocusInteraction.Unfocus->focused=false}
                val active=presses.isNotEmpty()||focused
                animation?.cancel();animation=launch {opacity.animateTo(if(active).075f else 0f,tween(if(reduced)0 else if(active)80 else 160,easing=V6Ease))}
            }
        }}
        override fun ContentDrawScope.draw(){drawContent();drawRect(ink,alpha=opacity.value)}
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun V6TouchTheme(content:@Composable ()->Unit){
    val ink=MaterialTheme.colorScheme.onSurface;val reduce=LocalV6ReduceMotion.current
    val indication=remember(ink,reduce){V6PressIndication(ink,reduce)}
    CompositionLocalProvider(LocalIndication provides indication,LocalRippleConfiguration provides null,content=content)
}
@Composable private fun source(given:MutableInteractionSource?)=given?:remember {MutableInteractionSource()}
@Composable private fun Modifier.touch(s:MutableInteractionSource,shape:Shape)=clip(shape).indication(s,LocalIndication.current)
@Composable internal fun Modifier.v6PressScale(s:InteractionSource,targetScale:Float=0.96f,enabled:Boolean=true):Modifier {
    val reduce=LocalV6ReduceMotion.current
    val pressed by s.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if(pressed && enabled && !reduce) targetScale else 1f,
        if(reduce) snap() else spring(dampingRatio=Spring.DampingRatioNoBouncy,stiffness=Spring.StiffnessMediumLow),
        label="v6 press scale"
    )
    return graphicsLayer { scaleX=scale; scaleY=scale }
}

// Package-level adapters preserve the existing native callbacks, semantics, keyboard
// activation and enabled states. Material draws the control; ARQ draws its state layer.
@Composable fun Button(onClick:()->Unit,modifier:Modifier=Modifier,enabled:Boolean=true,shape:Shape=CircleShape,colors:ButtonColors=ButtonDefaults.buttonColors(containerColor=Lavender,contentColor=BrightCardInk),elevation:ButtonElevation?=null,border:BorderStroke?=null,contentPadding:PaddingValues=ButtonDefaults.ContentPadding,interactionSource:MutableInteractionSource?=null,content:@Composable RowScope.()->Unit){
    val s=source(interactionSource);androidx.compose.material3.Button(onClick,modifier.v6PressScale(s,0.96f,enabled).touch(s,shape),enabled,shape,colors,elevation,border,contentPadding,s,content)
}
@Composable fun TextButton(onClick:()->Unit,modifier:Modifier=Modifier,enabled:Boolean=true,shape:Shape=CircleShape,colors:ButtonColors=ButtonDefaults.textButtonColors(),elevation:ButtonElevation?=null,border:BorderStroke?=null,contentPadding:PaddingValues=ButtonDefaults.TextButtonContentPadding,interactionSource:MutableInteractionSource?=null,content:@Composable RowScope.()->Unit){
    val s=source(interactionSource);androidx.compose.material3.TextButton(onClick,modifier.touch(s,shape),enabled,shape,colors,elevation,border,contentPadding,s,content)
}
@Composable fun OutlinedButton(onClick:()->Unit,modifier:Modifier=Modifier,enabled:Boolean=true,shape:Shape=CircleShape,colors:ButtonColors=ButtonDefaults.outlinedButtonColors(),elevation:ButtonElevation?=null,border:BorderStroke?=ButtonDefaults.outlinedButtonBorder,contentPadding:PaddingValues=ButtonDefaults.ContentPadding,interactionSource:MutableInteractionSource?=null,content:@Composable RowScope.()->Unit){
    val s=source(interactionSource);androidx.compose.material3.OutlinedButton(onClick,modifier.v6PressScale(s,0.96f,enabled).touch(s,shape),enabled,shape,colors,elevation,border,contentPadding,s,content)
}
@Composable fun IconButton(onClick:()->Unit,modifier:Modifier=Modifier,enabled:Boolean=true,colors:IconButtonColors=IconButtonDefaults.iconButtonColors(),interactionSource:MutableInteractionSource?=null,content:@Composable ()->Unit){
    val s=source(interactionSource);androidx.compose.material3.IconButton(onClick,modifier.v6PressScale(s,0.96f,enabled).touch(s,CircleShape),enabled,colors,s,content)
}
@Composable fun FilledIconButton(onClick:()->Unit,modifier:Modifier=Modifier,enabled:Boolean=true,shape:Shape=CircleShape,colors:IconButtonColors=IconButtonDefaults.filledIconButtonColors(),interactionSource:MutableInteractionSource?=null,content:@Composable ()->Unit){
    val s=source(interactionSource);androidx.compose.material3.FilledIconButton(onClick,modifier.v6PressScale(s,0.96f,enabled).touch(s,shape),enabled,shape,colors,s,content)
}
@Composable fun IconToggleButton(checked:Boolean,onCheckedChange:(Boolean)->Unit,modifier:Modifier=Modifier,enabled:Boolean=true,colors:IconToggleButtonColors=IconButtonDefaults.iconToggleButtonColors(),interactionSource:MutableInteractionSource?=null,content:@Composable ()->Unit){
    val s=source(interactionSource);androidx.compose.material3.IconToggleButton(checked,onCheckedChange,modifier.v6PressScale(s,0.96f,enabled).touch(s,CircleShape),enabled,colors,s,content)
}
@Composable fun Surface(modifier:Modifier=Modifier,shape:Shape=RectangleShape,color:Color=MaterialTheme.colorScheme.surface,contentColor:Color=contentColorFor(color),tonalElevation:androidx.compose.ui.unit.Dp=0.dp,shadowElevation:androidx.compose.ui.unit.Dp=0.dp,border:BorderStroke?=null,content:@Composable ()->Unit){
    androidx.compose.material3.Surface(modifier,shape,color,contentColor,tonalElevation,shadowElevation,border,content)
}
@Composable fun Surface(onClick:()->Unit,modifier:Modifier=Modifier,enabled:Boolean=true,shape:Shape=RectangleShape,color:Color=MaterialTheme.colorScheme.surface,contentColor:Color=contentColorFor(color),tonalElevation:androidx.compose.ui.unit.Dp=0.dp,shadowElevation:androidx.compose.ui.unit.Dp=0.dp,border:BorderStroke?=null,interactionSource:MutableInteractionSource?=null,content:@Composable ()->Unit){
    val s=source(interactionSource);androidx.compose.material3.Surface(onClick,modifier.v6PressScale(s,0.985f,enabled).touch(s,shape),enabled,shape,color,contentColor,tonalElevation,shadowElevation,border,s,content)
}
@Composable fun Switch(checked:Boolean,onCheckedChange:((Boolean)->Unit)?,modifier:Modifier=Modifier,thumbContent:(@Composable ()->Unit)?=null,enabled:Boolean=true,colors:SwitchColors=SwitchDefaults.colors(checkedTrackColor=Lavender,checkedThumbColor=BrightCardInk),interactionSource:MutableInteractionSource?=null){
    val s=source(interactionSource);androidx.compose.material3.Switch(checked,onCheckedChange,modifier.touch(s,CircleShape),thumbContent,enabled,colors,s)
}
@Composable fun Checkbox(checked:Boolean,onCheckedChange:((Boolean)->Unit)?,modifier:Modifier=Modifier,enabled:Boolean=true,colors:CheckboxColors=CheckboxDefaults.colors(),interactionSource:MutableInteractionSource?=null){
    val s=source(interactionSource);androidx.compose.material3.Checkbox(checked,onCheckedChange,modifier.touch(s,RoundedCornerShape(12.dp)),enabled,colors,s)
}
@Composable fun DropdownMenuItem(text:@Composable ()->Unit,onClick:()->Unit,modifier:Modifier=Modifier,leadingIcon:(@Composable ()->Unit)?=null,trailingIcon:(@Composable ()->Unit)?=null,enabled:Boolean=true,colors:MenuItemColors=MenuDefaults.itemColors(),contentPadding:PaddingValues=MenuDefaults.DropdownMenuItemContentPadding,interactionSource:MutableInteractionSource?=null){
    val s=source(interactionSource);androidx.compose.material3.DropdownMenuItem(text,onClick,modifier.touch(s,RoundedCornerShape(16.dp)),leadingIcon,trailingIcon,enabled,colors,contentPadding,s)
}
