package com.ledgerai.personal

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

@Composable fun V6Appearance(vm:LedgerViewModel) {
    val appearance by vm.appearance.collectAsState();val hidden by vm.hidden.collectAsState();val context=LocalContext.current
    V6Heading(v6Text("Pengaturan / Tampilan","Settings / Appearance"),v6Text("Nyaman untuk matamu.","Easy on your eyes."))
    Text(v6Text("Tema","Theme"),fontWeight=FontWeight.Medium)
    val system=v6Text("Sistem","System");val oled=v6Text("OLED · Hitam pekat","OLED · Pure black")
    PillTabs(listOf("Light",oled,system),when(appearance){"Dark"->oled;"Light"->"Light";else->system}){vm.appearance(when(it){oled->"Dark";"Light"->"Light";else->"System"})}
    Panel {Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(v6Text("Nominal keuangan","Money display"),Modifier.weight(1f),fontWeight=FontWeight.Medium);V6MoneyControls(hidden){vm.setting("hidden",!hidden)}}}
    Text(v6Text("Bahasa","Language"),fontWeight=FontWeight.Medium)
    Choice("",if(UiCopy.language=="en")"English"else"Bahasa Indonesia",listOf("English","Bahasa Indonesia")){UiCopy.set(context,if(it=="English")"en"else"id");vm.aiOverviewText.clear()}
}
