package com.ledgerai.personal

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

@Composable fun V6AiSettingsHome(vm:LedgerViewModel,navigate:(String)->Unit) {
    val status by vm.ai.status.collectAsState()
    val busy by vm.ai.busy.collectAsState();val progress by vm.ai.progress.collectAsState()
    PageTitle(V6Preferences.page("Local AI").title,"")
    V6PreferenceGroup {
        V6PreferenceInfo(v6Text("Model","Model"),vm.ai.model.name)
        Caption(when {busy->v6Text("Sedang digunakan","In use");progress>0&&!vm.ai.installed()->v6Text("Mengunduh","Downloading");vm.ai.installed()->v6Text("Siap digunakan","Ready");else->v6Text("Belum terpasang","Not installed")})
    }
    V6MenuGroup {listOf("AI install","AI preferences","AI capabilities","AI benchmark","AI feedback","AI memory","AI guide").forEachIndexed {index,route->val item=V6Preferences.page(route)
        V6Link(item.title,item.icon){navigate(route)}
        if(index<6)HorizontalDivider(color=MaterialTheme.colorScheme.outline)
    }}
}

@Composable fun V6BackupMenu(navigate:(String)->Unit) {
    PageTitle(V6Preferences.page("Backup").title,"")
    V6MenuGroup {listOf("Backup create","Backup restore","Export").forEachIndexed {index,route->val item=V6Preferences.page(route)
        V6Link(item.title,item.icon){navigate(route)}
        if(index<2)HorizontalDivider(color=MaterialTheme.colorScheme.outline)
    }}
}

@Composable fun V6AiGuide(navigate:(String)->Unit) {
    PageTitle(V6Preferences.page("AI guide").title,"")
    Panel {Text(v6Text("Setelah model terpasang","Once the model is installed"),fontWeight=FontWeight.SemiBold);Text(v6Text("Chat, foto struk, dan transkrip membantu menyiapkan catatan. Periksa akun, nominal, tanggal, dan jenis transaksi sebelum menyimpan.","Chat, receipt photos and transcripts help prepare records. Check the account, amount, date and transaction type before saving."))}
    Panel {Text(v6Text("Tetap bisa dipakai tanpa AI","Works without AI"),fontWeight=FontWeight.SemiBold);Text(v6Text("Pencatatan manual, rekening, anggaran, dan tagihan tidak bergantung pada model. Model dan bahasa yang didukung menentukan kemampuan suara/foto.","Manual entries, accounts, budgets and bills work without a model. Voice/photo support depends on the installed model and language."))}
    SaveButton(v6Text("Model & kemampuan AI","Model & AI capabilities")){navigate("Local AI")}
}
