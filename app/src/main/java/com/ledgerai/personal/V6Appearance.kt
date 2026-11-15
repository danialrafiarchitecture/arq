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
    PageTitle(v6Text("Tampilan & bahasa","Appearance & language"),"")
    Text(v6Text("Tema","Theme"),fontSize=12.sp,fontWeight=FontWeight.Medium)
    V6SegmentedTabs(listOf("Light","Dark","System"),appearance,{vm.appearance(it)}){UiCopy.text(it)}
    Panel {
        Toggle(v6Text("Tampilkan nominal","Show amounts"),"",!hidden){vm.setting("hidden",!it)}
        HorizontalDivider(color=MaterialTheme.colorScheme.outline)
        Toggle(v6Text("Tampilkan desimal","Show decimals"),"",DisplayMoney.decimals){DisplayMoney.decimals=it;vm.prefs.edit().putBoolean("moneyDecimals",it).apply()}
    }
    Choice(v6Text("Bahasa","Language"),if(UiCopy.language=="en")"English"else"Bahasa Indonesia",listOf("English","Bahasa Indonesia")){UiCopy.set(context,if(it=="English")"en"else"id");vm.aiOverviewText.clear()}
}
