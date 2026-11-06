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
    val languageTag=if(UiCopy.language=="en")"en-US"else"id-ID"
    var modelFallback by remember(languageTag) {mutableStateOf(false)}
    if(Build.VERSION.SDK_INT<31||!available||modelFallback){AiVoiceButton(enabled&&nativeAudio,onAudio,onError);return}
    var listening by remember {mutableStateOf(false)}
    val textCallback by rememberUpdatedState(onText);val errorCallback by rememberUpdatedState(onError)
    val recognizer=remember(languageTag,nativeAudio) {AndroidOfflineSpeechEngine(context,
        onTranscript={result->textCallback(result.text)},onListening={listening=it},onError={code->
            val unavailable=code==SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED||code==SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
            if(unavailable&&nativeAudio)modelFallback=true
            errorCallback(UiCopy.key(if(unavailable&&nativeAudio)R.string.aiux_speech_unavailable else if(unavailable)R.string.aiux_speech_language_missing else R.string.aiux_speech_retry))
        })}
    DisposableEffect(recognizer){
        recognizer.checkLanguage(languageTag){supported->if(supported==false&&nativeAudio&&!listening)modelFallback=true}
        onDispose {recognizer.close()}
    }
    fun begin(){if(listening){recognizer.stop();return};runCatching {recognizer.start(languageTag)}.onFailure {listening=false;errorCallback(UiCopy.key(R.string.aiux_speech_retry))}}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){if(it)begin()else onError(UiCopy.key(R.string.aiux_speech_permission))}
    IconButton(onClick={if(ContextCompat.checkSelfPermission(context,Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)begin()else permission.launch(Manifest.permission.RECORD_AUDIO)},enabled=enabled||listening){Icon(if(listening)ArqIcons.Close else ArqIcons.Mic,UiCopy.key(if(listening)R.string.aiux_speech_stop else R.string.aiux_speech_start))}
}
