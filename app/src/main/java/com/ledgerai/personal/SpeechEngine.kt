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
    init {
        recognizer.setRecognitionListener(object:android.speech.RecognitionListener {
            override fun onReadyForSpeech(params:android.os.Bundle?){onListening(true)}
            override fun onBeginningOfSpeech(){}
            override fun onRmsChanged(rms:Float){}
            override fun onBufferReceived(buffer:ByteArray?){}
            override fun onEndOfSpeech(){}
            override fun onError(error:Int){onListening(false);onError(error)}
            override fun onResults(results:android.os.Bundle?){onListening(false);emit(results,true)}
            override fun onPartialResults(partialResults:android.os.Bundle?){emit(partialResults,false)}
            override fun onEvent(eventType:Int,params:android.os.Bundle?){}
            private fun emit(bundle:android.os.Bundle?,final:Boolean) {
                val text=bundle?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if(text.isNotBlank())onTranscript(SpeechTranscript.result(text,final,bundle?.getFloatArray(android.speech.SpeechRecognizer.CONFIDENCE_SCORES)?.firstOrNull()))
            }
        })
    }
    override fun start(languageTag:String) {
        onListening(true)
        recognizer.startListening(android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE,languageTag)
            .putExtra(android.speech.RecognizerIntent.EXTRA_PARTIAL_RESULTS,true)
            .putExtra(android.speech.RecognizerIntent.EXTRA_PREFER_OFFLINE,true)
            .putExtra(android.speech.RecognizerIntent.EXTRA_MAX_RESULTS,1))
    }
    override fun stop(){recognizer.stopListening()}
    override fun close(){recognizer.cancel();recognizer.destroy()}
}
