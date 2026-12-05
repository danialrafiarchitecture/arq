package com.ledgerai.personal

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/** Direct translation of aiHomeHTML + V3/V6 CSS, without the prototype's fake navigation. */
@Composable fun V6AskLanding(prompt:(String)->Unit) {
    Column(Modifier.fillMaxWidth().padding(top=115.dp),horizontalAlignment=Alignment.CenterHorizontally){
        Image(painterResource(R.drawable.arq_mark),"arq.",Modifier.size(43.dp))
        Spacer(Modifier.height(24.dp))
        Text(v6Text("Apa yang ingin\nkamu lakukan?","What would you\nlike to do?"),Modifier.widthIn(max=330.dp),fontSize=28.sp,lineHeight=35.sp,fontWeight=FontWeight.Medium,letterSpacing=(-.9).sp,textAlign=TextAlign.Center)
        Spacer(Modifier.height(48.dp))
        val suggestions=listOf(v6Text("Catat makan siang 45rb dari Jago","Record lunch 45k from Jago"),v6Text("Analisis kondisi keuanganku bulan ini","Analyze my financial health this month"),v6Text("Lihat tagihan mendatang","Show upcoming bills"))
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            val dark=MaterialTheme.colorScheme.background==Color.Black
            val pillStroke=if(dark)Color.White.copy(alpha=.08f) else MaterialTheme.colorScheme.outline.copy(alpha=.8f)
            suggestions.forEach {suggestion->
                OutlinedButton({prompt(suggestion)},Modifier.fillMaxWidth().height(48.dp),shape=CircleShape,border=BorderStroke(.5.dp,pillStroke),contentPadding=PaddingValues(horizontal=18.dp),colors=ButtonDefaults.outlinedButtonColors(containerColor=MaterialTheme.colorScheme.surface.copy(alpha=.7f),contentColor=MaterialTheme.colorScheme.onBackground)){
                    Text(suggestion,Modifier.weight(1f),fontSize=12.sp,maxLines=1,fontWeight=FontWeight.Medium)
                    Icon(CoolIcons.Outgoing,null,Modifier.size(16.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun V6AskComposer(input:String,change:(String)->Unit,add:()->Unit,camera:()->Unit,send:()->Unit,stop:()->Unit,working:Boolean,voice:@Composable ()->Unit) {
    val dark=MaterialTheme.colorScheme.background==Color.Black
    val card=if(dark)Color(0xFF141512)else Color.White
    val rim=if(dark)Color.White.copy(alpha=.10f) else MaterialTheme.colorScheme.outline.copy(alpha=.85f)
    Surface(Modifier.fillMaxWidth().heightIn(min=56.dp),shape=RoundedCornerShape(28.dp),color=card,contentColor=MaterialTheme.colorScheme.onBackground,border=BorderStroke(.5.dp,rim)){
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 36.dp){
            Row(Modifier.padding(horizontal=10.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                IconButton(add,Modifier.size(36.dp),enabled=!working){Icon(CoolIcons.Add,v6Text("Tambahkan gambar atau berkas","Attach image or file"),Modifier.size(21.dp))}
                BasicTextField(input,change,Modifier.weight(1f).v6RevealOnFocus().testTag("ask-message-input"),singleLine=false,maxLines=4,textStyle=LocalTextStyle.current.copy(fontSize=14.sp,lineHeight=20.sp,color=MaterialTheme.colorScheme.onBackground),cursorBrush=SolidColor(MaterialTheme.colorScheme.primary),decorationBox={field->if(input.isBlank())Text(v6Text("Tanya arq.…","Ask arq.…"),fontSize=14.sp,color=MaterialTheme.colorScheme.onSurfaceVariant);field()})
                IconButton(camera,Modifier.size(36.dp),enabled=!working){Icon(CoolIcons.Camera,UiCopy.key(R.string.ui_scan_receipt_d6eb9adc),Modifier.size(21.dp))}
                when {
                    working->Box(Modifier.size(36.dp),contentAlignment=Alignment.Center){Icon(CoolIcons.Mic,null,Modifier.size(21.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)}
                    input.isNotBlank()->FilledIconButton(send,Modifier.size(36.dp),shape=CircleShape,colors=IconButtonDefaults.filledIconButtonColors(containerColor=Lavender,contentColor=Color(0xFF191A18))){Icon(CoolIcons.Forward,UiCopy.key(R.string.ui_send_11c7a905),Modifier.size(19.dp))}
                    else->Box(Modifier.size(36.dp),contentAlignment=Alignment.Center){voice()}
                }
            }
        }
    }
}

/** Indeterminate response cue, not a fabricated percentage or a model thought transcript. */
@Composable fun V6ThinkingIndicator(stop:()->Unit) {V6ResponseDots(stop)}

@Composable fun V6ResponseDots(stop:(()->Unit)?=null) {
    val owner=LocalLifecycleOwner.current
    var resumed by remember {mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))}
    DisposableEffect(owner){val observer=LifecycleEventObserver{_,_->resumed=owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)};owner.lifecycle.addObserver(observer);onDispose{owner.lifecycle.removeObserver(observer)}}
    val phase=if(resumed&&!LocalV6ReduceMotion.current){rememberInfiniteTransition(label="Response dots").animateFloat(0f,1f,infiniteRepeatable(tween(1350,easing=LinearEasing)),label="Response dot wave").value}else 0f
    val ink=MaterialTheme.colorScheme.onSurface
    Row(Modifier.fillMaxWidth().height(44.dp).testTag("ask-thinking").semantics {stateDescription=v6Text("arq. sedang memproses permintaan","arq. is processing your request")},verticalAlignment=Alignment.CenterVertically){
        Canvas(Modifier.size(30.dp,24.dp).testTag("ask-thinking-dots")){
            repeat(3){i->val wave=kotlin.math.sin((phase*2*Math.PI-i*.7)).toFloat();drawCircle(ink.copy(alpha=.45f+.55f*(wave+1f)/2f),1.7.dp.toPx(),Offset(5.dp.toPx()+i*6.dp.toPx(),size.height/2-wave*2.2.dp.toPx()))}
        }
        Spacer(Modifier.weight(1f))
        if(stop!=null)IconButton(stop,Modifier.size(40.dp)){Icon(CoolIcons.Close,UiCopy.key(R.string.ui_stop_4c65829a),Modifier.size(17.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)}
    }
}

@Composable fun V6AskAurora(modifier:Modifier=Modifier) {
    val owner=LocalLifecycleOwner.current
    var resumed by remember {mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))}
    DisposableEffect(owner){val observer=LifecycleEventObserver{_,_->resumed=owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)};owner.lifecycle.addObserver(observer);onDispose{owner.lifecycle.removeObserver(observer)}}
    val reduced=LocalV6ReduceMotion.current
    val phase=if(resumed&&!reduced){val transition=rememberInfiniteTransition(label="V6 aurora");transition.animateFloat(0f,2f,infiniteRepeatable(tween(12000,easing=FastOutSlowInEasing),RepeatMode.Reverse),label="V6 aurora drift").value}else 0f
    val opacity=if(MaterialTheme.colorScheme.background==Color.Black).12f else .08f
    fun position(a:Float,b:Float,c:Float)=if(phase<=1f)a+(b-a)*phase else b+(c-b)*(phase-1f)
    BoxWithConstraints(modifier,contentAlignment=Alignment.BottomCenter){
        Image(painterResource(R.drawable.v6_aurora),null,Modifier.requiredSize(maxWidth*1.6f,480.dp).offset(y=90.dp).graphicsLayer {
            alpha=opacity;translationX=size.width*position(-.04f,.08f,-.04f);translationY=size.height*position(.08f,-.08f,-.03f)
            rotationZ=position(-9f,5f,-3f);scaleX=position(1f,1.1f,1.05f);scaleY=scaleX
            transformOrigin=TransformOrigin(.5f,1f)
        },contentScale=androidx.compose.ui.layout.ContentScale.FillBounds)
    }
}
