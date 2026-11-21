package com.ledgerai.personal

/** Normalized speech events; negative/missing platform confidence is unknown, never certainty. */
data class SpeechTranscript(val text: String, val isFinal: Boolean, val confidence: Float? = null) {
    companion object {
        fun result(text: String, isFinal: Boolean, confidence: Float?) =
            SpeechTranscript(text.trim(), isFinal, confidence?.takeIf { it in 0f..1f })
    }
}

interface SpeechEngine : AutoCloseable {
    fun start(languageTag: String)
    fun stop()
}

/** The Android implementation explicitly creates an on-device recognizer; no network fallback. */
@androidx.annotation.RequiresApi(31)
class AndroidOfflineSpeechEngine(
    context: android.content.Context,
    private val onTranscript: (SpeechTranscript) -> Unit,
    private val onListening: (Boolean) -> Unit,
    private val onError: (Int) -> Unit,
    private val onRms: ((Float) -> Unit)? = null
) : SpeechEngine {
    private val recognizer = android.speech.SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
    private val callbackExecutor = androidx.core.content.ContextCompat.getMainExecutor(context)
    private var closed = false
    private var latestPartial = ""
    private var emittedFinal = false

    internal val listener = object : android.speech.RecognitionListener {
        override fun onReadyForSpeech(params: android.os.Bundle?) {
            if (!closed) {
                latestPartial = ""
                emittedFinal = false
                onListening(true)
            }
        }

        override fun onBeginningOfSpeech() {}

        override fun onRmsChanged(rms: Float) {
            if (!closed) {
                // Platform RMS is roughly -2..10 dB
                onRms?.invoke(((rms + 2f) / 12f).coerceIn(0f, 1f))
            }
        }

        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}

        override fun onError(error: Int) {
            if (closed) return
            onListening(false)
            // Preserve partial speech on no-match/timeout so spoken words are never silently thrown away.
            if (!emittedFinal && latestPartial.isNotBlank() &&
                (error == android.speech.SpeechRecognizer.ERROR_NO_MATCH ||
                    error == android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
            ) {
                emittedFinal = true
                onTranscript(SpeechTranscript.result(latestPartial, true, 0.35f))
                return
            }
            this@AndroidOfflineSpeechEngine.onError(error)
        }

        override fun onResults(results: android.os.Bundle?) {
            if (closed) return
            onListening(false)
            emittedFinal = true
            emit(results, true)
        }

        override fun onPartialResults(partialResults: android.os.Bundle?) {
            emit(partialResults, false)
        }

        override fun onEvent(eventType: Int, params: android.os.Bundle?) {}

        private fun emit(bundle: android.os.Bundle?, final: Boolean) {
            if (closed) return
            val candidates = bundle?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            val text = candidates.firstOrNull { it.isNotBlank() }.orEmpty()
            if (text.isNotBlank()) {
                if (!final) latestPartial = text
                val score = bundle?.getFloatArray(android.speech.SpeechRecognizer.CONFIDENCE_SCORES)?.firstOrNull()
                onTranscript(SpeechTranscript.result(text, final, score))
            }
        }
    }

    init {
        recognizer.setRecognitionListener(listener)
    }

    /** Probe installed language support without opening the microphone or downloading anything.
     * null means this provider cannot report support: keep the normal recognition/error path. */
    fun checkLanguage(languageTag: String, onResult: (Boolean?) -> Unit) {
        if (android.os.Build.VERSION.SDK_INT < 33) {
            onResult(null)
            return
        }
        runCatching {
            recognizer.checkRecognitionSupport(
                intent(languageTag),
                callbackExecutor,
                object : android.speech.RecognitionSupportCallback {
                    override fun onSupportResult(support: android.speech.RecognitionSupport) {
                        if (!closed) onResult(SpeechLanguage.isInstalled(languageTag, support.installedOnDeviceLanguages))
                    }

                    override fun onError(error: Int) {
                        if (!closed) onResult(null)
                    }
                }
            )
        }.onFailure { if (!closed) onResult(null) }
    }

    private fun intent(languageTag: String) =
        android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(
                android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            .putExtra(android.speech.RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(android.speech.RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            .putExtra(android.speech.RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            .putExtra(android.speech.RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
            .putExtra(android.speech.RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
            .putExtra(android.speech.RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 3000L)

    override fun start(languageTag: String) {
        check(!closed) { "Speech engine is closed" }
        latestPartial = ""
        emittedFinal = false
        onListening(true)
        recognizer.startListening(intent(languageTag))
    }

    override fun stop() {
        if (!closed) recognizer.stopListening()
    }

    override fun close() {
        if (closed) return
        closed = true
        onListening(false)
        recognizer.cancel()
        recognizer.destroy()
    }
}

internal object SpeechLanguage {
    fun isInstalled(requested: String, installed: List<String>): Boolean {
        val target = java.util.Locale.forLanguageTag(requested.replace('_', '-'))
        return installed.any { tag ->
            val candidate = java.util.Locale.forLanguageTag(tag.replace('_', '-'))
            candidate.language == target.language &&
                (candidate.country.isBlank() || target.country.isBlank() || candidate.country == target.country)
        }
    }
}
