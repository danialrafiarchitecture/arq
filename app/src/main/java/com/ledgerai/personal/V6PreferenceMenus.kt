package com.ledgerai.personal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

@Composable fun V6AiSettingsHome(vm:LedgerViewModel,navigate:(String)->Unit) {
    val context = LocalContext.current
    val deviceRamGb = remember(context) { LocalAi.deviceRamGb(context) }
    val dark = MaterialTheme.colorScheme.background == Color.Black
    val positiveInk = if (dark) Mint else MaterialTheme.colorScheme.secondary
    val warningInk = if (dark) Coral else MaterialTheme.colorScheme.error
    val status by vm.ai.status.collectAsState()
    val busy by vm.ai.busy.collectAsState();val progress by vm.ai.progress.collectAsState()
    val activeModel = remember(status, busy) { vm.ai.model }
    val activeInstalled = vm.ai.installed(activeModel)
    val isDownloading = vm.ai.isDownloading()
    PageTitle(V6Preferences.page("Local AI").title,"")
    V6PreferenceGroup {
        V6PreferenceInfo(v6Text("Model aktif","Active model"),activeModel.label)
        if (deviceRamGb > 0) {
            V6PreferenceInfo(v6Text("RAM perangkat","Device RAM"),"~$deviceRamGb GB")
        }
        Caption(when {
            busy -> v6Text("Sedang digunakan","In use")
            isDownloading || (progress > 0 && !activeInstalled) -> v6Text("Mengunduh","Downloading")
            activeInstalled -> v6Text("Siap digunakan","Ready")
            else -> v6Text("Belum terpasang","Not installed")
        })
        HorizontalDivider(color=MaterialTheme.colorScheme.outline)
        AiModels.all.forEachIndexed { index, pack ->
            val installed = vm.ai.installed(pack)
            val lowRam = deviceRamGb > 0 && deviceRamGb < pack.minRamGb
            val sizeGb = String.format(java.util.Locale.US, "%.2f GB", pack.size / 1_000_000_000.0)
            val contextLabel = "${pack.context / 1024}K"
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${pack.name} (${pack.tier.substringBefore(" ·")})", fontSize = 13.sp, fontWeight = if (pack.id == activeModel.id) FontWeight.SemiBold else FontWeight.Medium)
                    Text(
                        v6Text("$sizeGb · $contextLabel · Multimodal · Min. RAM ${pack.minRamGb} GB", "$sizeGb · $contextLabel · Multimodal · Min. ${pack.minRamGb} GB RAM"),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    when {
                        installed && pack.id == activeModel.id -> v6Text("Aktif", "Active")
                        installed -> v6Text("Terpasang", "Installed")
                        else -> v6Text("Belum ada", "Not installed")
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (installed) positiveInk else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (lowRam) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Coral.copy(alpha = .12f),
                    border = BorderStroke(.5.dp, Color(0xFFF5A623).copy(alpha = .6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        v6Text(
                            "Peringatan RAM (~$deviceRamGb GB < ${pack.minRamGb} GB): ${pack.name} berisiko OOM. Disarankan Gemma 4 E2B.",
                            "RAM warning (~$deviceRamGb GB < ${pack.minRamGb} GB): ${pack.name} risks OOM. Gemma 4 E2B recommended."
                        ),
                        Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = warningInk
                    )
                }
            }
            if (index < AiModels.all.lastIndex) HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha = .5f))
        }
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
