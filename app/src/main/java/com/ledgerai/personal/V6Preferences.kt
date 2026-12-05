package com.ledgerai.personal

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

/** Settings routes and searchable leaf labels are one inventory, including advanced controls. */
data class V6PreferencePage(val route:String,val parent:String,val id:String,val en:String,val icon:ImageVector,val leaves:String=""){
    val title get()=v6Text(id,en)
}
object V6Preferences {
    val pages get()=listOf(
        V6PreferencePage("Profile","Settings","Profil","Profile",CoolIcons.User,"name nama save simpan"),
        V6PreferencePage("Appearance","Settings","Tampilan & bahasa","Appearance & language",CoolIcons.Sun,"theme light dark system nominal language bahasa tema"),
        V6PreferencePage("Budget method","Settings","Metode anggaran","Budgeting method",CoolIcons.Wallet,"envelope amplop category limits kategori allocation alokasi"),
        V6PreferencePage("Auto Capture","Settings","Deteksi otomatis & notifikasi","Auto Capture & notifications",CoolIcons.Bell,"notification deteksi capture inbox sources mybca bca gopay jago permission izin smart auto review"),
        V6PreferencePage("Reminders","Settings","Pengingat","Reminders",CoolIcons.Calendar,"notifications notifikasi bills tagihan check-in ICS"),
        V6PreferencePage("Local AI","Settings","Asisten AI","AI assistant",CoolIcons.Sparkles,"model offline"),
        V6PreferencePage("Privacy","Settings","Privasi & keamanan","Privacy & security",CoolIcons.Shield,"biometric biometrik PIN lock kunci encryption erase reset hapus"),
        V6PreferencePage("Backup","Settings","Backup & ekspor","Backup & export",CoolIcons.File,"restore data"),
        V6PreferencePage("About","Settings","Tentang arq.","About arq.",CoolIcons.Settings,"version versi offline"),
        V6PreferencePage("Backup create","Backup","Buat backup","Create backup",CoolIcons.Shield,"password encrypt enkripsi ulangi repeat save simpan"),
        V6PreferencePage("Backup restore","Backup","Restore backup","Restore backup",CoolIcons.File,"password choose file replace ganti ledger"),
        V6PreferencePage("Export","Backup","Ekspor data","Export data",CoolIcons.Forward,"CSV transactions transaksi ICS calendar kalender"),
        V6PreferencePage("AI memory","Local AI","Memori AI","AI Memory",CoolIcons.Book,"memory preferences recall forget ingatan preferensi lupakan"),
        V6PreferencePage("AI install","Local AI","Model lokal","Local model",CoolIcons.File,"select pilih download unduh wifi import impor remove hapus cancel batal"),
        V6PreferencePage("AI preferences","Local AI","Respons & kinerja","Response & performance",CoolIcons.Settings,"backend GPU CPU thinking reasoning depth balanced mendalam voice speech asr whisper qwen3"),
        V6PreferencePage("AI advanced","AI preferences","Pengaturan lanjutan","Advanced settings",CoolIcons.Controls,"tokens context top k top p temperature instructions instruksi recommended rekomendasi"),
        V6PreferencePage("AI capabilities","Local AI","Kemampuan AI","AI capabilities",CoolIcons.Sparkles,"capture cashback edits insights search imports automatic analysis analisis otomatis"),
        V6PreferencePage("AI benchmark","Local AI","Performa perangkat","Device performance",CoolIcons.Chart,"benchmark start stop sample recommendation rekomendasi"),
        V6PreferencePage("AI feedback","Local AI","Feedback & log","Feedback & logs",CoolIcons.ThumbUp,"ratings helpful export JSONL clear delete hapus"),
        V6PreferencePage("AI guide","Local AI","Panduan AI","AI guide",CoolIcons.Book,"help bantuan privacy review foto voice suara")
    )
    fun contains(route:String)=route=="Settings"||pages.any {it.route==route}
    fun page(route:String)=pages.first {it.route==route}
    fun search(query:String)=pages.filter {("${it.id} ${it.en} ${it.leaves}").contains(query,true)}
}
@Composable fun V6PreferenceGroup(title:String="",description:String="",content:@Composable ColumnScope.()->Unit){
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
        if(title.isNotBlank())Text(title.uppercase(UiCopy.locale),Modifier.padding(horizontal=4.dp),fontSize=10.sp,lineHeight=14.sp,letterSpacing=1.1.sp,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Panel(content=content)
        if(description.isNotBlank())Text(description,Modifier.padding(horizontal=4.dp),fontSize=11.sp,lineHeight=17.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable fun V6PreferenceAction(title:String,enabled:Boolean=true,destructive:Boolean=false,onClick:()->Unit){
    Button(onClick,Modifier.fillMaxWidth().heightIn(min=48.dp),enabled=enabled,colors=ButtonDefaults.buttonColors(containerColor=if(destructive)MaterialTheme.colorScheme.error else Lavender,contentColor=if(destructive)MaterialTheme.colorScheme.onError else BrightCardInk)){Text(title,fontSize=12.sp,lineHeight=18.sp,fontWeight=FontWeight.SemiBold)}
}
@Composable fun V6PreferenceInfo(title:String,value:String){
    Row(Modifier.fillMaxWidth().padding(vertical=8.dp),horizontalArrangement=Arrangement.spacedBy(16.dp)){
        Text(title,Modifier.weight(1f),fontSize=13.sp,lineHeight=19.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value,fontSize=13.sp,lineHeight=19.sp,fontWeight=FontWeight.Medium)
    }
}
