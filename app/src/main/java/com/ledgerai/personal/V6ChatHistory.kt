package com.ledgerai.personal

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import java.time.*
import java.time.format.DateTimeFormatter

/** Drawer stays mounted for both directions; only explicitly checked sessions are deleted. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun V6ChatHistory(visible:Boolean,dismiss:()->Unit,newChat:()->Unit,sessions:List<ChatSession>,working:Boolean,open:(ChatSession)->Unit,delete:(Set<String>,(Boolean)->Unit)->Unit){
    val progress=remember {Animatable(0f)};val reduce=LocalV6ReduceMotion.current
    var editing by remember {mutableStateOf(false)};var selected by remember {mutableStateOf(setOf<String>())}
    var deleting by remember {mutableStateOf(false)};var failure by remember {mutableStateOf(false)}
    LaunchedEffect(visible,reduce){progress.animateTo(if(visible)1f else 0f,tween(if(reduce)0 else 280,easing=V6Ease));if(!visible){editing=false;selected=emptySet();failure=false}}
    LaunchedEffect(sessions){selected=selected.intersect(sessions.map {it.id}.toSet())}
    if(visible||progress.value>0f)Dialog(dismiss,properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false)){
        val view=LocalView.current
        val density=LocalDensity.current
        // Read raw insets: this dialog may inherit already-consumed Activity insets.
        val bottomSafe=with(density){maxOf(WindowInsets.systemBarsIgnoringVisibility.getBottom(density),WindowInsets.mandatorySystemGestures.getBottom(density),WindowInsets.ime.getBottom(density)).toDp()}.coerceAtLeast(24.dp)+40.dp
        SideEffect{(view.parent as?DialogWindowProvider)?.window?.apply {setWindowAnimations(0);setDimAmount(0f)}}
        BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black.copy(alpha=.32f*progress.value)).testTag("chat-history-overlay")){
            Box(Modifier.matchParentSize().clickable(interactionSource=remember {androidx.compose.foundation.interaction.MutableInteractionSource()},indication=null,onClick=dismiss))
            val width=(maxWidth*.84f).coerceAtMost(360.dp)
            Surface(Modifier.width(width).fillMaxHeight().graphicsLayer {translationX=-(1-progress.value)*size.width}.testTag("chat-history-panel"),shape=RoundedCornerShape(topEnd=24.dp,bottomEnd=24.dp),color=MaterialTheme.colorScheme.background){
                Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal=24.dp).padding(top=28.dp,bottom=bottomSafe)){
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        Button(newChat,enabled=!working&&!deleting,contentPadding=PaddingValues(horizontal=15.dp,vertical=8.dp)){Text(v6Text("+ Chat baru","+ New chat"),fontSize=11.sp)}
                        Spacer(Modifier.weight(1f))
                        OutlinedButton(dismiss,Modifier.size(40.dp),shape=CircleShape,contentPadding=PaddingValues(0.dp),border=BorderStroke(1.dp,MaterialTheme.colorScheme.onBackground),colors=ButtonDefaults.outlinedButtonColors(contentColor=MaterialTheme.colorScheme.onBackground)){Icon(CoolIcons.Close,UiCopy.text("Close"),Modifier.size(18.dp))}
                    }
                    Spacer(Modifier.height(22.dp))
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        Text(v6Text("Recent chat","Recent chats"),Modifier.weight(1f),fontSize=20.sp,lineHeight=26.sp,fontWeight=FontWeight.SemiBold)
                        TextButton({editing=!editing;selected=emptySet();failure=false},enabled=sessions.isNotEmpty()&&!working&&!deleting){Text(if(editing)v6Text("Selesai","Done")else v6Text("Edit","Edit"),fontSize=12.sp)}
                    }
                    Spacer(Modifier.height(12.dp))
                    LazyColumn(Modifier.weight(1f).fillMaxWidth(),contentPadding=PaddingValues(bottom=16.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        if(sessions.isEmpty())item{Caption(v6Text("Belum ada percakapan tersimpan.","No saved conversations yet."))}
                        items(sessions,key={it.id}){session->
                            val checked=session.id in selected
                            val title=session.title.ifBlank {v6Text("Percakapan baru","New conversation")}
                            Surface(onClick={if(editing)selected=if(checked)selected-session.id else selected+session.id else open(session)},enabled=!working&&!deleting,modifier=Modifier.fillMaxWidth().testTag("chat-session-${session.id}").semantics {if(editing){this.selected=checked;role=Role.Checkbox}},shape=RoundedCornerShape(16.dp),color=if(checked)MaterialTheme.colorScheme.surfaceVariant else Color.Transparent,contentColor=MaterialTheme.colorScheme.onBackground){
                                Row(Modifier.padding(horizontal=10.dp,vertical=14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                                    if(editing)Checkbox(checked,null,Modifier.size(24.dp))
                                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)){
                                        Text(title,fontSize=13.sp,lineHeight=19.sp,fontWeight=FontWeight.Medium,maxLines=2,overflow=TextOverflow.Ellipsis)
                                        val date=Instant.ofEpochMilli(session.updatedAt).atZone(ZoneId.systemDefault()).toLocalDate();val today=LocalDate.now()
                                        Text(when(date){today->v6Text("Hari ini","Today");today.minusDays(1)->v6Text("Kemarin","Yesterday");else->date.format(DateTimeFormatter.ofPattern("d MMM yyyy").withLocale(UiCopy.locale))},fontSize=10.sp,lineHeight=15.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    if(failure)Caption(v6Text("Chat belum dihapus. Coba lagi.","Chats could not be deleted. Try again."))
                    if(editing)V6PreferenceAction(v6Text("Hapus chat (${selected.size})","Delete chats (${selected.size})"),enabled=selected.isNotEmpty()&&!working&&!deleting,destructive=true){
                        deleting=true;failure=false;delete(selected.toSet()){success->deleting=false;failure=!success;if(success){selected=emptySet();editing=false}}
                    }
                }
            }
        }
    }
}
