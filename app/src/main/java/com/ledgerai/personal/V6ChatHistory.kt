package com.ledgerai.personal

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*

/** V6 recent-panel drawer; storage/retention stay in the native session repository. */
@Composable fun V6ChatHistory(dismiss:()->Unit,newChat:()->Unit,content:@Composable ColumnScope.()->Unit) {
    val progress=remember {Animatable(0f)};val reduced=LocalV6ReduceMotion.current
    LaunchedEffect(Unit){progress.animateTo(1f,tween(if(reduced)0 else 350,easing=V6Ease))}
    Dialog(dismiss,properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false)){
        BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black.copy(alpha=.44f*progress.value))){
            Box(Modifier.matchParentSize().clickable(onClick=dismiss))
            val width=maxWidth.coerceAtMost(330.dp)
            Surface(Modifier.width(width).fillMaxHeight().graphicsLayer {translationX=-(1-progress.value)*size.width},shape=RoundedCornerShape(topEnd=25.dp,bottomEnd=25.dp),color=MaterialTheme.colorScheme.background){
                Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal=22.dp).padding(top=32.dp,bottom=24.dp)){
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){IconButton(dismiss){Icon(CoolIcons.Close,UiCopy.text("Close"),Modifier.size(20.dp))}}
                    Text(v6Text("Percakapan terakhir","Recent chats"),fontSize=21.sp,fontWeight=FontWeight.SemiBold)
                    Spacer(Modifier.height(20.dp));TextButton(newChat,Modifier.fillMaxWidth().height(48.dp)){Icon(CoolIcons.Add,null,Modifier.size(18.dp));Spacer(Modifier.width(10.dp));Text(v6Text("Percakapan baru","New conversation"),fontSize=12.sp)}
                    Spacer(Modifier.height(12.dp));content()
                }
            }
        }
    }
}
