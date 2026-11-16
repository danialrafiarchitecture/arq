package com.ledgerai.personal

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

@Composable fun V6SettingsIndex(navigate:(String)->Unit) {
    var query by remember {mutableStateOf("")}
    val groups=listOf(listOf("Profile","Appearance","Budget method"),listOf("Auto Capture","Reminders","Local AI"),listOf("Privacy","Backup"),listOf("About"))
    Column(Modifier.fillMaxSize().padding(top=LocalV6ContentInsets.current.calculateTopPadding()).padding(bottom=v6BottomClearance()).padding(horizontal=24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
        Text(v6Text("Pengaturan","Settings"),fontSize=24.sp,lineHeight=30.sp,fontWeight=FontWeight.SemiBold)
        Box(Modifier.weight(1f).fillMaxWidth()){
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top=16.dp,bottom=48.dp).testTag("v6-settings-list"),verticalArrangement=Arrangement.spacedBy(14.dp)){
            if(query.isBlank())groups.forEach {routes->
                V6MenuGroup {routes.forEachIndexed {index,route->val item=V6Preferences.page(route)
                    V6Link(item.title,item.icon){navigate(route)}
                    if(index<routes.lastIndex)HorizontalDivider(color=MaterialTheme.colorScheme.outline)
                }}
            }else {
                val matches=V6Preferences.search(query)
                if(matches.isEmpty())Caption(v6Text("Tidak ada pengaturan yang cocok.","No matching settings."))
                else V6MenuGroup {matches.forEach {item->V6Link(item.title,item.icon,subtitle=if(item.parent=="Settings")v6Text("Pengaturan","Settings")else V6Preferences.page(item.parent).title){navigate(item.route)}}}
            }
        }
        V6EdgeFade(true,Modifier.align(Alignment.TopCenter).fillMaxWidth().height(24.dp),transitionOnly=true)
        V6EdgeFade(false,Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(32.dp),transitionOnly=true)
        }
        Box(Modifier.fillMaxWidth().padding(bottom=6.dp),contentAlignment=Alignment.Center){V6SearchField(query,{query=it},v6Text("Cari pengaturan","Search settings"),Modifier.fillMaxWidth(.86f).widthIn(max=360.dp).testTag("settings-search-bar"))}
    }
}
