package com.ledgerai.personal

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/** On-device recognizer only; never falls back silently to network speech. */
@Composable fun AiVoiceInput(enabled:Boolean,nativeAudio:Boolean,onText:(String)->Unit,onAudio:(ByteArray)->Unit,onError:(String)->Unit) {
    val context=LocalContext.current
    val available=remember {Build.VERSION.SDK_INT>=31&&SpeechRecognizer.isOnDeviceRecognitionAvailable(context)}
    if(Build.VERSION.SDK_INT<31||!available){AiVoiceButton(enabled,onAudio,onError);return}
    var listening by remember {mutableStateOf(false)}
    val textCallback by rememberUpdatedState(onText);val errorCallback by rememberUpdatedState(onError)
    val recognizer=remember {SpeechRecognizer.createOnDeviceSpeechRecognizer(context)}
    DisposableEffect(recognizer) {
        recognizer.setRecognitionListener(object:RecognitionListener {
            override fun onReadyForSpeech(params:Bundle?){listening=true}
            override fun onBeginningOfSpeech(){}
            override fun onRmsChanged(rms:Float){}
            override fun onBufferReceived(buffer:ByteArray?){}
            override fun onEndOfSpeech(){}
            override fun onError(error:Int){listening=false;errorCallback(if(error==SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED||error==SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE)"Bahasa Indonesia offline belum tersedia di HP ini. Gunakan teks atau pasang model Quality untuk suara."else "Suara belum terbaca. Coba lagi di tempat lebih tenang.")}
            override fun onResults(results:Bundle?){listening=false;results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf {it.isNotBlank()}?.let(textCallback)}
            override fun onPartialResults(partialResults:Bundle?){partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf {it.isNotBlank()}?.let(textCallback)}
            override fun onEvent(eventType:Int,params:Bundle?){}
        })
        onDispose {recognizer.cancel();recognizer.destroy()}
    }
    fun begin(){if(listening){recognizer.stopListening();return};listening=true;recognizer.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE,if(UiCopy.language=="en")"en-US"else"id-ID").putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true).putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true).putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1))}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){if(it)begin()else onError("Izinkan mikrofon untuk input suara")}
    IconButton(onClick={if(ContextCompat.checkSelfPermission(context,Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)begin()else permission.launch(Manifest.permission.RECORD_AUDIO)},enabled=enabled||listening){Icon(if(listening)ArqIcons.Close else ArqIcons.Mic,if(listening)"Selesai bicara"else"Input suara offline")}
}
