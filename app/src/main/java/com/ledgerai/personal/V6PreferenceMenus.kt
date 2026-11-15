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
    PageTitle(v6Text("Model & kemampuan AI","Model & AI capabilities"),"")
    Panel {Icon(CoolIcons.Sparkles,null);Text(vm.ai.model.name,fontSize=16.sp,fontWeight=FontWeight.SemiBold);Caption(when {busy->v6Text("Model sedang digunakan","Model is in use");progress>0&&!vm.ai.installed()->v6Text("Mengunduh model","Downloading model");vm.ai.installed()->v6Text("Siap · ","Ready · ")+vm.ai.model.name;else->v6Text("Model belum terpasang","No model installed")})}
    V6MenuGroup {listOf(
        Triple("AI install",v6Text("Pasang / impor model","Install / import model"),CoolIcons.File),
        Triple("AI preferences",v6Text("Pengaturan model","Model preferences"),CoolIcons.Settings),
        Triple("AI capabilities",v6Text("Kemampuan AI","AI capabilities"),CoolIcons.Sparkles),
        Triple("AI benchmark",v6Text("Benchmark lokal","Local benchmark"),CoolIcons.Chart),
        Triple("AI feedback",v6Text("Feedback AI","AI feedback"),ArqIcons.ThumbUp),
        Triple("AI guide",v6Text("Panduan AI","AI guide"),CoolIcons.File)
    ).forEach {(route,title,icon)->V6Link(title,icon){navigate(route)}}}
}

@Composable fun V6BackupMenu(navigate:(String)->Unit) {
    PageTitle(v6Text("Backup & data","Backup & data"),"")
    V6Link(v6Text("Backup terenkripsi","Encrypted backup"),CoolIcons.Shield){navigate("Backup create")}
    V6Link(v6Text("Restore backup","Restore backup"),CoolIcons.File){navigate("Backup restore")}
    V6Link(v6Text("Export CSV / ICS","Export CSV / ICS"),CoolIcons.Forward){navigate("Export")}
}

@Composable fun V6AiGuide(navigate:(String)->Unit) {
    PageTitle(v6Text("Model lokal, kendali tetap padamu.","Local model, your control."),"")
    Panel {Text(v6Text("Setelah model terpasang","Once the model is installed"),fontWeight=FontWeight.SemiBold);Text(v6Text("Chat, foto struk, dan transkrip membantu menyiapkan catatan. Periksa akun, nominal, tanggal, dan jenis transaksi sebelum menyimpan.","Chat, receipt photos and transcripts help prepare records. Check the account, amount, date and transaction type before saving."))}
    Panel {Text(v6Text("Tetap bisa dipakai tanpa AI","Works without AI"),fontWeight=FontWeight.SemiBold);Text(v6Text("Pencatatan manual, rekening, anggaran, dan tagihan tidak bergantung pada model. Model dan bahasa yang didukung menentukan kemampuan suara/foto.","Manual entries, accounts, budgets and bills work without a model. Voice/photo support depends on the installed model and language."))}
    SaveButton(v6Text("Model & kemampuan AI","Model & AI capabilities")){navigate("Local AI")}
}
