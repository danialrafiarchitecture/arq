package com.ledgerai.personal

/** Normalized speech events; negative/missing platform confidence is unknown, never certainty. */
data class SpeechTranscript(val text:String,val isFinal:Boolean,val confidence:Float?=null) {
    companion object {
        fun result(text:String,isFinal:Boolean,confidence:Float?)=SpeechTranscript(text.trim(),isFinal,confidence?.takeIf {it in 0f..1f})
    }
}

interface SpeechEngine:AutoCloseable {
    fun start(languageTag:String)
    fun stop()
}

/** The Android implementation explicitly creates an on-device recognizer; no network fallback. */
@androidx.annotation.RequiresApi(31)
class AndroidOfflineSpeechEngine(
    context:android.content.Context,
    private val onTranscript:(SpeechTranscript)->Unit,
    private val onListening:(Boolean)->Unit,
    private val onError:(Int)->Unit
):SpeechEngine {
    private val recognizer=android.speech.SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
    private val callbackExecutor=androidx.core.content.ContextCompat.getMainExecutor(context)
    private var closed=false
    internal val listener=object:android.speech.RecognitionListener {
            override fun onReadyForSpeech(params:android.os.Bundle?){if(!closed)onListening(true)}
            override fun onBeginningOfSpeech(){}
            override fun onRmsChanged(rms:Float){}
            override fun onBufferReceived(buffer:ByteArray?){}
            override fun onEndOfSpeech(){}
            override fun onError(error:Int){if(closed)return;onListening(false);this@AndroidOfflineSpeechEngine.onError(error)}
            override fun onResults(results:android.os.Bundle?){if(closed)return;onListening(false);emit(results,true)}
            override fun onPartialResults(partialResults:android.os.Bundle?){emit(partialResults,false)}
            override fun onEvent(eventType:Int,params:android.os.Bundle?){}
            private fun emit(bundle:android.os.Bundle?,final:Boolean) {
                if(closed)return
                val text=bundle?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if(text.isNotBlank())onTranscript(SpeechTranscript.result(text,final,bundle?.getFloatArray(android.speech.SpeechRecognizer.CONFIDENCE_SCORES)?.firstOrNull()))
            }
        }
    init {recognizer.setRecognitionListener(listener)}
    /** Probe installed language support without opening the microphone or downloading anything.
     * null means this provider cannot report support: keep the normal recognition/error path. */
    fun checkLanguage(languageTag:String,onResult:(Boolean?)->Unit) {
        if(android.os.Build.VERSION.SDK_INT<33){onResult(null);return}
        runCatching {
            recognizer.checkRecognitionSupport(intent(languageTag),callbackExecutor,object:android.speech.RecognitionSupportCallback {
                override fun onSupportResult(support:android.speech.RecognitionSupport) {
                    if(!closed)onResult(SpeechLanguage.isInstalled(languageTag,support.installedOnDeviceLanguages))
                }
                override fun onError(error:Int) {if(!closed)onResult(null)}
            })
        }.onFailure {if(!closed)onResult(null)}
    }
    private fun intent(languageTag:String)=android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE,languageTag)
        .putExtra(android.speech.RecognizerIntent.EXTRA_PARTIAL_RESULTS,true)
        .putExtra(android.speech.RecognizerIntent.EXTRA_PREFER_OFFLINE,true)
        .putExtra(android.speech.RecognizerIntent.EXTRA_MAX_RESULTS,1)
    override fun start(languageTag:String) {
        check(!closed){"Speech engine is closed"}
        onListening(true)
        recognizer.startListening(intent(languageTag))
    }
    override fun stop(){if(!closed)recognizer.stopListening()}
    override fun close(){if(closed)return;closed=true;onListening(false);recognizer.cancel();recognizer.destroy()}
}

internal object SpeechLanguage {
    fun isInstalled(requested:String,installed:List<String>):Boolean {
        val target=java.util.Locale.forLanguageTag(requested.replace('_','-'))
        return installed.any {tag->
            val candidate=java.util.Locale.forLanguageTag(tag.replace('_','-'))
            candidate.language==target.language&&(candidate.country.isBlank()||target.country.isBlank()||candidate.country==target.country)
        }
    }
}
