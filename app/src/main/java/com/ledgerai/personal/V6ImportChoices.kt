package com.ledgerai.personal

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

@Composable fun V6ImportChoices(scan:()->Unit,image:()->Unit,file:()->Unit,guide:()->Unit,enabled:Boolean=true) {
    val items=listOf(Triple(CoolIcons.Camera,v6Text("Scan struk","Scan receipt"),scan),Triple(ArqIcons.PhotoLibrary,v6Text("Gambar","Image"),image),Triple(CoolIcons.File,"CSV · Excel · PDF",file),Triple(CoolIcons.Shield,v6Text("Panduan import","Import guide"),guide))
    items.chunked(2).forEach {row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
        row.forEach {(icon,label,action)->Surface(action,Modifier.weight(1f).height(112.dp),enabled=enabled,shape=RoundedCornerShape(25.dp),color=MaterialTheme.colorScheme.surface){Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.SpaceBetween){Icon(icon,null,Modifier.size(25.dp));Text(label,fontSize=12.sp,fontWeight=FontWeight.Medium)}}}
    }}
}

@Composable fun V6ImportGuide(dismiss:()->Unit) {
    Form(v6Text("Panduan import","Import guide"),dismiss,fullScreen=true){
        V6MenuGroup {
            V6DetailLine("CSV / TSV",v6Text("Maks. 1.000 baris","Up to 1,000 rows"))
            V6DetailLine("Excel",v6Text("XLSX, pilih sheet","XLSX, select a sheet"))
            V6DetailLine("PDF",v6Text("Maks. 40 halaman teks","Up to 40 text pages"))
            V6DetailLine(v6Text("PDF hasil scan","Scanned PDF"),v6Text("Maks. 12 halaman","Up to 12 pages"))
        }
        Panel {Text(v6Text("Transaksi, tagihan & cicilan","Transactions, bills & installments"),fontSize=16.sp,fontWeight=FontWeight.SemiBold);Text(v6Text("Pilih berkas, cocokkan kolom bila dibutuhkan, lalu periksa setiap catatan sebelum menyimpan. File sumber tidak diubah.","Choose a file, map columns when needed, then review records before saving. The source file is unchanged."),fontSize=12.sp)}
        Text(v6Text("Gunakan mata uang IDR. Jadwal yang sudah dibayar memerlukan transaksi pembayaran yang cocok; jangan mengimpor ulang sebagai pengeluaran baru.","Use IDR. Paid schedules need matching payment transactions; do not import them again as new expenses."),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
