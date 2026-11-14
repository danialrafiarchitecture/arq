package com.ledgerai.personal

import android.net.Uri
import android.os.Build
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Temporary-photo review is a real gate before OCR/vision, not a scanner success animation. */
@Composable fun V6ReceiptPhotoReview(uri:Uri,retake:()->Unit,usePhoto:()->Unit) {
    val context=LocalContext.current
    var loaded by remember(uri){mutableStateOf(false)}
    val bitmap by produceState<android.graphics.Bitmap?>(null,uri){value=withContext(Dispatchers.IO){runCatching {
        if(Build.VERSION.SDK_INT>=28)android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(context.contentResolver,uri)){decoder,info,_->
            val scale=(1600f/info.size.width.coerceAtLeast(info.size.height)).coerceAtMost(1f)
            decoder.setTargetSize((info.size.width*scale).toInt().coerceAtLeast(1),(info.size.height*scale).toInt().coerceAtLeast(1));decoder.allocator=android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
        }else context.contentResolver.openInputStream(uri)?.use {android.graphics.BitmapFactory.decodeStream(it,null,android.graphics.BitmapFactory.Options().apply {inSampleSize=2})}
    }.getOrNull()};loaded=true}
    Form(v6Text("Periksa foto","Review photo"),retake,fullScreen=true,footer={
        Button(usePhoto,Modifier.fillMaxWidth().height(52.dp),enabled=bitmap!=null,colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.onBackground,contentColor=MaterialTheme.colorScheme.background)){Text(v6Text("Gunakan foto","Use photo"),fontSize=12.sp)}
        TextButton(retake,Modifier.fillMaxWidth()){Text(v6Text("Ambil ulang","Retake"),fontSize=12.sp)}
    }){
        bitmap?.let {Image(it.asImageBitmap(),v6Text("Foto struk yang akan dibaca","Receipt photo to analyze"),Modifier.fillMaxWidth().heightIn(min=230.dp,max=420.dp),contentScale=ContentScale.Fit)}?:if(loaded)InlineValidationMessage(v6Text("Foto tidak bisa dibuka. Pilih foto lain atau ambil ulang.","This photo could not be opened. Choose another image or retake it."))else Column(horizontalAlignment=Alignment.CenterHorizontally){CircularProgressIndicator(Modifier.size(24.dp));Text(v6Text("Membuka foto…","Opening photo…"),fontSize=11.sp)}
        Text(v6Text("Pastikan nominal, merchant, dan tanggal terbaca.","Check that the amount, merchant and date are readable."),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
