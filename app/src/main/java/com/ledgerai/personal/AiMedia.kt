package com.ledgerai.personal

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.media.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object ReceiptInput {
    suspend fun imageBytes(context:Context,uri:Uri):ByteArray=withContext(Dispatchers.IO) {
        val source=ImageDecoder.createSource(context.contentResolver,uri)
        val bitmap=ImageDecoder.decodeBitmap(source){decoder,info,_->val scale=1600f/maxOf(info.size.width,info.size.height);if(scale<1)decoder.setTargetSize((info.size.width*scale).toInt().coerceAtLeast(1),(info.size.height*scale).toInt().coerceAtLeast(1));decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE}
        try {ByteArrayOutputStream().use {out->bitmap.compress(Bitmap.CompressFormat.JPEG,90,out);out.toByteArray()}} finally {bitmap.recycle()}
    }
    suspend fun ocr(context:Context,uri:Uri):String {
        return ocrBytes(imageBytes(context,uri))
    }
    suspend fun ocrBytes(bytes:ByteArray):String=withContext(Dispatchers.Default+NonCancellable) {
        val bitmap=android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.size)?:error("Image unreadable")
        // ML Kit owns the bitmap until its task completes, even if the UI is dismissed.
        try {
            fun score(text:String)=Regex("(?i)total|subtotal|tunai|tanggal|cash|change|qris|lunas|harga").findAll(text).count()*30+Regex("\\d[\\d.,]{3,}").findAll(text).count()*5+text.length.coerceAtMost(500)/20
            var best=ocr(bitmap);var highest=score(best)
            if(highest<70)for(rotation in listOf(90,180,270)){val candidate=ocr(bitmap,rotation);val value=score(candidate);if(value>highest){best=candidate;highest=value}}
            best
        }finally{bitmap.recycle()}
    }
    suspend fun ocr(bitmap:Bitmap,rotation:Int=0):String=suspendCancellableCoroutine {continuation->
        val recognizer=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(InputImage.fromBitmap(bitmap,rotation)).addOnSuccessListener {if(continuation.isActive)continuation.resume(it.text)}.addOnFailureListener {if(continuation.isActive)continuation.resumeWithException(it)}.addOnCompleteListener {recognizer.close()}
    }
    fun wav(pcm:ByteArray):ByteArray {
        val header=ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray()).putInt(pcm.size+36).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(16000).putInt(32000).putShort(2).putShort(16).put("data".toByteArray()).putInt(pcm.size)
        return header.array()+pcm
    }
}

@Composable fun AiVoiceButton(enabled:Boolean,onAudio:(ByteArray)->Unit,onError:(String)->Unit) {
    val context=androidx.compose.ui.platform.LocalContext.current;val scope=rememberCoroutineScope();var recording by remember {mutableStateOf(false)};val stop=remember {AtomicBoolean(true)};var recorder by remember {mutableStateOf<AudioRecord?>(null)}
    fun record() {
        if(recording){stop.set(true);return}
        recording=true;stop.set(false)
        scope.launch {
            try {
                val bytes=withContext(Dispatchers.IO) {
                    val bufferSize=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(4096)
                    // Prefer the speech capture profile over general-purpose microphone processing.
                    // Keep the same mono PCM format and fall back only if this source cannot initialize.
                    fun create(source:Int)=AudioRecord(source,16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,bufferSize)
                    val speech=runCatching {create(MediaRecorder.AudioSource.VOICE_RECOGNITION)}.getOrNull()
                    val mic=if(speech?.state==AudioRecord.STATE_INITIALIZED)speech else {speech?.release();create(MediaRecorder.AudioSource.MIC)};recorder=mic
                    require(mic.state==AudioRecord.STATE_INITIALIZED){"Microphone unavailable"}
                    try {mic.startRecording();val out=ByteArrayOutputStream();val buffer=ByteArray(bufferSize);val started=System.currentTimeMillis();while(!stop.get() && System.currentTimeMillis()-started<30000){ensureActive();val count=mic.read(buffer,0,buffer.size);require(count>=0){"Microphone read failed"};out.write(buffer,0,count)};out.toByteArray()}finally{runCatching {mic.stop()};mic.release();recorder=null}
                }
                recording=false;if(bytes.size>3200)onAudio(ReceiptInput.wav(bytes))else onError(UiCopy.text("Recording too short"))
            }catch(e:CancellationException){throw e}catch(e:Exception){android.util.Log.w("ArqSpeech","Microphone recording failed",e);onError(UiCopy.key(R.string.aiux_speech_retry))}finally{recording=false;stop.set(true)}
        }
    }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){if(it)record()else onError(UiCopy.text("Allow microphone access to speak"))}
    DisposableEffect(Unit){onDispose {stop.set(true);runCatching {recorder?.stop()}}}
    IconButton(onClick={if(ContextCompat.checkSelfPermission(context,Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)record()else permission.launch(Manifest.permission.RECORD_AUDIO)},enabled=enabled||recording){Icon(if(recording)ArqIcons.Close else ArqIcons.Mic,UiCopy.key(if(recording)R.string.aiux_speech_stop else R.string.aiux_speech_record_limited),tint=if(recording)MaterialTheme.colorScheme.error else LocalContentColor.current)}
}
