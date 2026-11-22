package com.ledgerai.personal

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlin.math.roundToInt

/** Presentation routes keep the existing tool/deep-link names intact. */
object V6Navigation {
    val roots=listOf("Home","Insight","Plan","Assistant")
    fun canonical(route:String)=when(route){"Wallet"->"Home";"Flow"->"Insight";"More"->"Plan";"Ask arq."->"Assistant";"Categories"->"Rules";else->route}
}

val LocalV6ReduceMotion=staticCompositionLocalOf {false}
val LocalV6PageSection=staticCompositionLocalOf {""}
val LocalV6InsideMenu=staticCompositionLocalOf {false}
val LocalV6ContentInsets=staticCompositionLocalOf {PaddingValues()}

/** Non-interactive edge scrims. Content scrolls behind them; no opaque Scaffold bars. */
@Composable fun V6EdgeFade(top:Boolean,modifier:Modifier=Modifier,transitionOnly:Boolean=false) {
    val background=MaterialTheme.colorScheme.background
    val colors=if(transitionOnly)if(top)arrayOf(0f to background,1f to Color.Transparent)else arrayOf(0f to Color.Transparent,1f to background)
        else if(top)arrayOf(0f to background,.84f to background,1f to Color.Transparent)
        else arrayOf(0f to Color.Transparent,1f to background)
    Box(modifier.background(Brush.verticalGradient(*colors)))
}
val V6Ease=CubicBezierEasing(.22f,1f,.36f,1f)
@Composable fun V6MotionPolicy(content:@Composable ()->Unit) {
    val resolver=LocalContext.current.contentResolver
    fun reduced()=Settings.Global.getFloat(resolver,Settings.Global.ANIMATOR_DURATION_SCALE,1f)==0f
    var reduce by remember {mutableStateOf(reduced())}
    DisposableEffect(resolver){
        val observer=object:ContentObserver(Handler(Looper.getMainLooper())){override fun onChange(selfChange:Boolean){reduce=reduced()}}
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),false,observer)
        onDispose {resolver.unregisterContentObserver(observer)}
    }
    CompositionLocalProvider(LocalV6ReduceMotion provides reduce,content=content)
}

/** Explicit bilingual copy for the new shell; user-entered names never pass through translation. */
fun v6Text(id:String,en:String)=if(UiCopy.language=="en")en else id

@Composable fun V6Dock(selected:String,navigate:(String)->Unit) {
    val index=V6Navigation.roots.indexOf(V6Navigation.canonical(selected)).coerceAtLeast(0)
    val labels=listOf("Wallet","Flow","Plan","Ask arq.");val icons=listOf(CoolIcons.Wallet,CoolIcons.Chart,CoolIcons.Calendar,CoolIcons.Sparkles)
    val reduce=LocalV6ReduceMotion.current
    val haptic=LocalHapticFeedback.current
    val density=LocalDensity.current
    BoxWithConstraints(Modifier.widthIn(max=520.dp).fillMaxWidth().height(62.dp).testTag("v6-dock").clip(CircleShape).background(Color(0xFF11120F)).border(.5.dp,Color.White.copy(alpha=.10f),CircleShape).padding(6.dp)){
        val unit=maxWidth/4.65f
        val unitPx=with(density){unit.toPx()}
        val leftPx by animateFloatAsState(
            unitPx*index,
            if(reduce)snap() else spring(dampingRatio=Spring.DampingRatioNoBouncy,stiffness=480f),
            label="dock capsule position"
        )
        Row(Modifier.fillMaxSize()){
            V6Navigation.roots.forEachIndexed {i,route->
                val iconTint by animateColorAsState(if(i==index)Color.Transparent else Color.White,if(reduce)snap() else tween(140),label="dock icon tint")
                Box(Modifier.weight(if(i==index)1.65f else 1f).fillMaxHeight().clip(CircleShape).semantics {role=Role.Tab;this.selected=i==index;contentDescription=labels[i]}.clickable {
                    if(i!=index)haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    navigate(route)
                },contentAlignment=Alignment.Center){Icon(icons[i],null,Modifier.size(23.dp),tint=iconTint)}
            }
        }
        Box(Modifier.offset { IntOffset(leftPx.roundToInt(),0) }.width(unit*1.65f).fillMaxHeight().background(Color(0xFFF4F4EF),CircleShape)){
            Row(Modifier.fillMaxSize(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center){Icon(icons[index],null,Modifier.size(23.dp),tint=Color(0xFF191A18));Spacer(Modifier.width(7.dp));Text(labels[index],color=Color(0xFF191A18),fontWeight=FontWeight.SemiBold,fontSize=13.sp,maxLines=1,overflow=TextOverflow.Ellipsis)}
        }
    }
}

@Composable fun V6Brand(actionIcon:ImageVector=CoolIcons.Settings,actionLabel:String=UiCopy.key(R.string.ui_settings_6a43beef),beforeAction:(@Composable RowScope.()->Unit)?=null,action:()->Unit) {
    Row(Modifier.fillMaxWidth().height(52.dp),verticalAlignment=Alignment.CenterVertically){
        Image(painterResource(R.drawable.arq_mark),"arq.",Modifier.size(31.dp))
        Spacer(Modifier.width(7.dp));Text("arq.",Modifier.weight(1f),fontSize=28.sp,fontWeight=FontWeight.Bold,letterSpacing=(-1).sp)
        beforeAction?.invoke(this)
        IconButton(action,Modifier.clip(CircleShape)){Icon(actionIcon,actionLabel,Modifier.size(24.dp))}
    }
}

@Composable fun V6Heading(section:String,title:String) {
    if(LocalV6InsideMenu.current){Text(title,fontSize=24.sp,lineHeight=30.sp,fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(top=4.dp,bottom=12.dp));return}
    Column(Modifier.padding(top=12.dp,bottom=8.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        if(section.isNotBlank())Text(section.uppercase(UiCopy.locale),fontSize=9.sp,lineHeight=11.sp,letterSpacing=1.4.sp,fontWeight=FontWeight.Medium,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Text(title,fontSize=29.sp,lineHeight=34.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-1).sp)
    }
}

/** One pair per page/summary. Hidden amounts stay masked in rendered semantics too. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun V6MoneyControls(hidden:Boolean,toggle:()->Unit) {
    val context=LocalContext.current;val tone=LocalV6SummaryTone.current
    val fill=when(tone){V6SummaryTone.Straw->Color.White.copy(alpha=.31f);V6SummaryTone.Charcoal->Color(0xFF3B3D32);else->if(LocalV6InsideSummary.current)MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.surface}
    val ink=when(tone){V6SummaryTone.Straw->Color(0xFF494939);V6SummaryTone.Charcoal->Color(0xFFEAE7D7);else->MaterialTheme.colorScheme.onSurfaceVariant}
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 40.dp){
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically){
            Surface(shape=CircleShape,color=fill,contentColor=ink){MoneyVisibilityButton(hidden,toggle)}
            Surface(shape=CircleShape,color=fill,contentColor=ink){IconButton({DisplayMoney.decimals=!DisplayMoney.decimals;context.getSharedPreferences("settings",0).edit().putBoolean("moneyDecimals",DisplayMoney.decimals).apply()},Modifier.size(40.dp).semantics {stateDescription=if(DisplayMoney.decimals)v6Text("Desimal aktif","Decimals on")else v6Text("Desimal nonaktif","Decimals off")}){
                Icon(CoolIcons.Hash,v6Text("Tampilkan desimal","Show decimals"),Modifier.size(22.dp),tint=ink)
            }}
        }
    }
}

@Composable fun V6Link(title:String,icon:ImageVector,subtitle:String="",value:String="",click:()->Unit) {
    val dark=MaterialTheme.colorScheme.background==Color.Black
    val badgeBorder=if(dark)Color.White.copy(alpha=.06f) else MaterialTheme.colorScheme.outline.copy(alpha=.5f)
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(onClick=click).heightIn(min=64.dp).padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(36.dp).background(if(LocalV6InsideMenu.current)MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.surface,CircleShape).border(.5.dp,badgeBorder,CircleShape),contentAlignment=Alignment.Center){Icon(icon,null,Modifier.size(18.dp))}
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){Text(title,fontSize=14.sp,fontWeight=FontWeight.SemiBold);if(subtitle.isNotEmpty())Text(subtitle,fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
        if(value.isNotEmpty())Text(value,fontSize=13.sp,fontWeight=FontWeight.Medium,style=LocalTextStyle.current.copy(fontFeatureSettings="tnum"))else Icon(CoolIcons.ChevronRight,null,Modifier.size(18.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable fun V6WalletHeaderControls(vm:LedgerViewModel){
    val hidden by vm.hidden.collectAsState();val context=LocalContext.current
    CaptureBell(vm)
    IconButton({vm.setting("hidden",!hidden)},Modifier.size(40.dp).semantics {stateDescription=if(hidden)"Hidden"else"Visible"}){Icon(if(hidden)CoolIcons.EyeOff else CoolIcons.Eye,v6Text(if(hidden)"Tampilkan nominal"else"Sembunyikan nominal",if(hidden)"Show amounts"else"Hide amounts"),Modifier.size(24.dp))}
    IconButton({DisplayMoney.decimals=!DisplayMoney.decimals;context.getSharedPreferences("settings",0).edit().putBoolean("moneyDecimals",DisplayMoney.decimals).apply()},Modifier.size(40.dp).semantics {stateDescription=if(DisplayMoney.decimals)"Decimals on"else"Decimals off"}){Icon(CoolIcons.Hash,v6Text("Tampilkan desimal","Show decimals"),Modifier.size(24.dp))}
}
