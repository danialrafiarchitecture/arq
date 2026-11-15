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
    val groups=listOf(
        v6Text("Tampilan & personalisasi","Appearance & personalization") to listOf(
            Triple("Appearance",v6Text("Tampilan & bahasa","Appearance & language"),CoolIcons.Sun),
            Triple("Budget method",v6Text("Metode anggaran","Budgeting method"),CoolIcons.Wallet),
            Triple("Profile",v6Text("Profil","Profile"),ArqIcons.Person)),
        v6Text("AI & pengingat","AI & reminders") to listOf(
            Triple("Local AI",v6Text("Model & kemampuan AI","Model & AI capabilities"),CoolIcons.Sparkles),
            Triple("Reminders",v6Text("Pengingat & kalender","Reminders & calendar"),CoolIcons.Calendar)),
        v6Text("Privasi & data","Privacy & data") to listOf(
            Triple("Privacy",v6Text("Privasi & keamanan","Privacy & security"),CoolIcons.Shield),
            Triple("Backup",v6Text("Backup & restore","Backup & restore"),CoolIcons.File),
            Triple("Import",v6Text("Import & scan","Import & scan"),CoolIcons.Receipt),
            Triple("About",v6Text("Tentang arq.","About arq."),CoolIcons.Settings)))
    Column(Modifier.fillMaxSize().padding(top=LocalV6ContentInsets.current.calculateTopPadding()).navigationBarsPadding().imePadding().padding(horizontal=24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
        Text(v6Text("Pengaturan","Settings"),fontSize=24.sp,lineHeight=30.sp,fontWeight=FontWeight.SemiBold)
        Box(Modifier.weight(1f).fillMaxWidth()){
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical=16.dp).testTag("v6-settings-list"),verticalArrangement=Arrangement.spacedBy(14.dp)){
            groups.forEach {(title,items)->val matches=items.filter {query.isBlank()||it.second.contains(query,true)||it.first.contains(query,true)}
                if(matches.isNotEmpty()){

                    V6MenuGroup {matches.forEachIndexed {index,(route,label,icon)->
                        V6Link(label,icon){navigate(route)}
                        if(index<matches.lastIndex)HorizontalDivider(color=MaterialTheme.colorScheme.outline)
                    }}
                }
            }
        }
        V6EdgeFade(true,Modifier.align(Alignment.TopCenter).fillMaxWidth().height(24.dp),transitionOnly=true)
        V6EdgeFade(false,Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(32.dp),transitionOnly=true)
        }
        Box(Modifier.fillMaxWidth().padding(bottom=6.dp),contentAlignment=Alignment.Center){V6SearchField(query,{query=it},v6Text("Cari pengaturan","Search settings"),Modifier.fillMaxWidth(.86f).widthIn(max=360.dp))}
    }
}
