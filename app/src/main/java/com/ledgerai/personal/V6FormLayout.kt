package com.ledgerai.personal

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

/** HTML V6 page + fixed actions: content scrolls under the two transparent edge scrims. */
@Composable fun V6FullForm(title:String,dismiss:()->Unit,actions:(@Composable ()->Unit)?=null,footer:(@Composable ()->Unit)?=null,content:@Composable ColumnScope.()->Unit) {
    val density=LocalDensity.current;var footerPixels by remember {mutableIntStateOf(0)}
    val status=WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom=v6BottomClearance()
    val footerHeight=with(density){footerPixels.toDp()}
    Box(Modifier.fillMaxSize()){
        // Reserve the fixed footer in the scroll viewport, so focused/scroll-to fields
        // are brought above the action rather than underneath its hit target.
        Column(Modifier.fillMaxSize().padding(bottom=if(footer==null)bottom else footerHeight+16.dp).testTag("v6-form-scroll").v6FooterFade().verticalScroll(rememberScrollState()).padding(horizontal=24.dp).padding(top=status+98.dp,bottom=48.dp)){
            V6Heading(if(title in listOf("Add transaction","Review before saving","Review transaction","Review transaksi"))v6Text("CATAT","CAPTURE")else if(title in listOf("Transaction details","Detail transaksi"))v6Text("TRANSAKSI","TRANSACTION")else LocalV6PageSection.current,when(title){"Add transaction"->v6Text("Catat transaksi","Record transaction");else->UiCopy.text(title)})
            Spacer(Modifier.height(16.dp))
            Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(11.dp),content=content)
        }
        V6EdgeFade(true,Modifier.align(Alignment.TopCenter).fillMaxWidth().height(status+98.dp))
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground){Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().padding(horizontal=12.dp).padding(top=26.dp),verticalAlignment=Alignment.CenterVertically){IconButton(dismiss){Icon(CoolIcons.Back,UiCopy.text("Back"),tint=MaterialTheme.colorScheme.onBackground)};Spacer(Modifier.weight(1f));actions?.invoke()}}
        if(footer!=null){
            V6EdgeFade(false,Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(footerHeight+35.dp))
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().onSizeChanged {footerPixels=it.height}.padding(start=24.dp,end=24.dp,bottom=bottom),verticalArrangement=Arrangement.spacedBy(12.dp)){Column(Modifier.testTag("v6-form-actions"),verticalArrangement=Arrangement.spacedBy(12.dp)){footer()}}
        }else V6EdgeFade(false,Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(bottom+38.dp))
    }
}
