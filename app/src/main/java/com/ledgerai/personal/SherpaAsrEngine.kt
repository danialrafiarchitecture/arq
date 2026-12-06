package com.ledgerai.personal

import android.content.Context
import android.os.Build
import android.speech.SpeechRecognizer
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineQwen3AsrModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File

internal data class AsrTranscriptResult(
    val text: String = "",
    val engineId: String = "",
    val confidence: Float? = null,
    val lowConfidence: Boolean = false,
    val errorKind: SpeechErrorKind? = null,
    val latencyMs: Long = 0L
)

internal interface OfflineAsrEngine : AutoCloseable {
    val engineId: String
    suspend fun transcribe(
        pcmFloats: FloatArray,
        sampleRate: Int,
        languageHint: String,
        hotwords: List<String>
    ): AsrTranscriptResult
}

internal object AsrPostProcessor {
    private val nonLatinHallucination = Regex("[\u0600-\u06FF\u4E00-\u9FFF\u3040-\u30FF\uAC00-\uD7AF]")

    fun sanitize(raw: String, speechDurationMs: Long): Pair<String, Boolean> {
        val cleaned = raw
            .replace(Regex("<\\|[^|]+\\|>"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isBlank()) return "" to true
        if (nonLatinHallucination.containsMatchIn(cleaned)) {
            val stripped = cleaned.replace(nonLatinHallucination, "").replace(Regex("\\s+"), " ").trim()
            if (stripped.length < 3) return "" to true
            return stripped to true
        }
        val words = cleaned.split(' ').filter { it.isNotBlank() }
        val uncertain = words.size == 1 && speechDurationMs >= 1600L
        return cleaned to uncertain
    }

    fun defaultHotwords(accounts: List<Account> = emptyList()): List<String> {
        val base = listOf(
            "GoPay", "BCA", "myBCA", "Jago", "QRIS", "ShopeePay",
            "OVO", "DANA", "Mandiri", "Livin", "BNI", "BRI", "BRImo",
            "PLN", "Indomaret", "Alfamart", "Starbucks", "Grab", "Gojek",
            "Tokopedia", "Shopee", "Rp", "IDR"
        )
        return (accounts.map { it.name.trim() }.filter { it.length in 2..32 } + base)
            .distinctBy { it.lowercase() }
            .take(40)
    }
}

internal class SherpaOnnxAsrEngine(
    private val pack: AsrModelPack,
    private val modelDir: File
) : OfflineAsrEngine {
    override val engineId: String = "sherpa-${pack.id}"
    private val mutex = Mutex()
    private var recognizer: OfflineRecognizer? = null
    private var loadedKey: String = ""

    override suspend fun transcribe(
        pcmFloats: FloatArray,
        sampleRate: Int,
        languageHint: String,
        hotwords: List<String>
    ): AsrTranscriptResult = mutex.withLock {
        withContext(Dispatchers.IO) {
            val started = System.currentTimeMillis()
            val hotwordCsv = hotwords.joinToString(",")
            val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
            val key = "${pack.id}|${modelDir.absolutePath}|$languageHint|$hotwordCsv"
            try {
                if (recognizer == null || loadedKey != key) {
                    runCatching { recognizer?.release() }
                    recognizer = buildRecognizer(threads, languageHint, hotwordCsv)
                    loadedKey = key
                }
                val active = recognizer ?: return@withContext AsrTranscriptResult(
                    engineId = engineId,
                    errorKind = SpeechErrorKind.RECOGNITION_FAILED,
                    latencyMs = System.currentTimeMillis() - started
                )
                val stream = active.createStream()
                try {
                    stream.acceptWaveform(pcmFloats, sampleRate)
                    active.decode(stream)
                    val raw = active.getResult(stream).text.orEmpty()
                    val durMs = (pcmFloats.size * 1000L) / sampleRate.coerceAtLeast(1)
                    val (clean, uncertain) = AsrPostProcessor.sanitize(raw, durMs)
                    val elapsed = System.currentTimeMillis() - started
                    if (clean.isBlank()) {
                        AsrTranscriptResult(
                            text = "",
                            engineId = engineId,
                            lowConfidence = true,
                            errorKind = SpeechErrorKind.LOW_CONFIDENCE,
                            latencyMs = elapsed
                        )
                    } else {
                        AsrTranscriptResult(
                            text = clean,
                            engineId = engineId,
                            lowConfidence = uncertain,
                            errorKind = if (uncertain) SpeechErrorKind.LOW_CONFIDENCE else null,
                            latencyMs = elapsed
                        )
                    }
                } finally {
                    runCatching { stream.release() }
                }
            } catch (c: CancellationException) {
                throw c
            } catch (_: Throwable) {
                AsrTranscriptResult(
                    engineId = engineId,
                    errorKind = SpeechErrorKind.RECOGNITION_FAILED,
                    latencyMs = System.currentTimeMillis() - started
                )
            }
        }
    }

    private fun buildRecognizer(threads: Int, languageHint: String, hotwordCsv: String): OfflineRecognizer {
        val modelConfig = when (pack.family) {
            AsrEngineFamily.QWEN3_ASR -> OfflineModelConfig(
                qwen3Asr = OfflineQwen3AsrModelConfig(
                    convFrontend = File(modelDir, "conv_frontend.onnx").absolutePath,
                    encoder = File(modelDir, "encoder.int8.onnx").absolutePath,
                    decoder = File(modelDir, "decoder.int8.onnx").absolutePath,
                    tokenizer = File(modelDir, "tokenizer").absolutePath,
                    maxTotalLen = 512,
                    maxNewTokens = 160,
                    temperature = 1e-6f,
                    topP = 0.8f,
                    seed = 42,
                    hotwords = hotwordCsv
                ),
                numThreads = threads,
                debug = false,
                provider = "cpu"
            )
            AsrEngineFamily.WHISPER_MULTILINGUAL -> {
                val whisperLang = when (languageHint) {
                    "id", "id-ID" -> "id"
                    "en", "en-US" -> "en"
                    else -> "" // Auto-detect handles mixed Indonesian-English much better in Whisper Small
                }
                OfflineModelConfig(
                    whisper = OfflineWhisperModelConfig(
                        encoder = File(modelDir, "small-encoder.int8.onnx").absolutePath,
                        decoder = File(modelDir, "small-decoder.int8.onnx").absolutePath,
                        language = whisperLang,
                        task = "transcribe",
                        tailPaddings = 800
                    ),
                    tokens = File(modelDir, "small-tokens.txt").absolutePath,
                    numThreads = threads,
                    debug = false,
                    provider = "cpu"
                )
            }
        }
        val config = OfflineRecognizerConfig(
            modelConfig = modelConfig,
            decodingMethod = "greedy_search"
        )
        return OfflineRecognizer(config = config)
    }

    override fun close() {
        runCatching { recognizer?.release() }
        recognizer = null
        loadedKey = ""
    }
}

internal enum class AsrEngineMode(val id: String) {
    AUTO("auto"),
    SHERPA("sherpa"),
    GEMMA("gemma"),
    ANDROID("android");

    companion object {
        fun from(raw: String?): AsrEngineMode = entries.firstOrNull { it.id == raw } ?: AUTO
    }
}

internal class AsrCoordinator(
    private val context: Context,
    private val localAi: LocalAi,
    val modelManager: AsrModelManager = AsrModelManager(context)
) : AutoCloseable {
    private val settings = context.getSharedPreferences("settings", 0)
    private var sherpaEngine: SherpaOnnxAsrEngine? = null
    private var sherpaPackId: String = ""

    fun engineMode(): AsrEngineMode = AsrEngineMode.from(settings.getString("asrEngineMode", AsrEngineMode.AUTO.id))

    fun setEngineMode(mode: AsrEngineMode) {
        settings.edit().putString("asrEngineMode", mode.id).apply()
    }

    fun voiceLanguage(): String = settings.getString("voiceLanguage", "auto") ?: "auto"

    fun setVoiceLanguage(tag: String) {
        settings.edit().putString("voiceLanguage", tag).apply()
    }

    fun resolvedPlatformLanguage(): String = when (val pref = voiceLanguage()) {
        "id-ID", "en-US" -> pref
        else -> if (UiCopy.language == "en") "en-US" else "id-ID"
    }

    private fun installedGemmaModel(): AiModelPack? {
        val active = localAi.model
        if (active.multimodal && localAi.installed(active)) return active
        return AiModels.all.firstOrNull { it.multimodal && localAi.installed(it) }
    }

    fun hasRecordedAudioFallback(): Boolean {
        val mode = engineMode()
        if (mode == AsrEngineMode.ANDROID) return false
        return modelManager.firstInstalledPack() != null || installedGemmaModel() != null
    }

    fun activeEngineSummary(): String {
        val sherpaPack = modelManager.firstInstalledPack()
        val gemmaPack = installedGemmaModel()
        val platformReady = Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        return when (engineMode()) {
            AsrEngineMode.SHERPA -> sherpaPack?.name ?: "Offline ASR pack not installed"
            AsrEngineMode.GEMMA -> gemmaPack?.name ?: "${localAi.model.name} not installed"
            AsrEngineMode.ANDROID -> if (platformReady) "Android on-device speech" else "Unavailable"
            AsrEngineMode.AUTO -> when {
                sherpaPack != null -> "${sherpaPack.name} (Offline ASR)"
                gemmaPack != null -> "${gemmaPack.name} (Offline Audio)"
                platformReady -> "Android on-device speech"
                else -> "Offline voice model needed"
            }
        }
    }

    suspend fun transcribeRecorded(
        recorded: RecordedAudioResult,
        accounts: List<Account> = emptyList()
    ): AsrTranscriptResult {
        if (recorded.errorKind != null && recorded.errorKind != SpeechErrorKind.LOW_CONFIDENCE) {
            return AsrTranscriptResult(errorKind = recorded.errorKind)
        }
        val floats = recorded.pcmFloats
        val wavBytes = recorded.wavBytes
        if (floats == null || wavBytes == null) {
            return AsrTranscriptResult(errorKind = SpeechErrorKind.NO_SPEECH_DETECTED)
        }
        val mode = engineMode()
        val langHint = voiceLanguage()
        val hotwords = AsrPostProcessor.defaultHotwords(accounts)

        // 1. Dedicated Offline ASR (Qwen3-ASR 0.6B INT8 or Whisper Small INT8)
        if (mode == AsrEngineMode.AUTO || mode == AsrEngineMode.SHERPA) {
            val pack = modelManager.firstInstalledPack()
            if (pack != null) {
                val res = withTimeout(30_000L) {
                    val engine = obtainSherpa(pack)
                    engine.transcribe(floats, AudioSignalAnalyzer.SAMPLE_RATE, langHint, hotwords)
                }
                if (res.text.isNotBlank() || mode == AsrEngineMode.SHERPA) {
                    return if (recorded.errorKind == SpeechErrorKind.LOW_CONFIDENCE && res.text.isNotBlank()) {
                        res.copy(lowConfidence = true, errorKind = SpeechErrorKind.LOW_CONFIDENCE)
                    } else res
                }
            } else if (mode == AsrEngineMode.SHERPA) {
                return AsrTranscriptResult(errorKind = SpeechErrorKind.MODEL_NOT_INSTALLED)
            }
        }

        // 2. Existing Gemma 4 multimodal fallback (supports E2B and E4B)
        val gemmaPack = installedGemmaModel()
        if ((mode == AsrEngineMode.AUTO || mode == AsrEngineMode.GEMMA) && gemmaPack != null) {
            val gemmaEngineId = if (gemmaPack.id == AiModels.pro.id) "gemma-4-e4b" else "gemma-4-e2b"
            val started = System.currentTimeMillis()
            return try {
                val text = withTimeout(45_000L) { localAi.transcribe(wavBytes, gemmaPack) }
                val durMs = (floats.size * 1000L) / AudioSignalAnalyzer.SAMPLE_RATE
                val (clean, uncertain) = AsrPostProcessor.sanitize(text, durMs)
                val isLow = uncertain || recorded.errorKind == SpeechErrorKind.LOW_CONFIDENCE
                AsrTranscriptResult(
                    text = clean,
                    engineId = gemmaEngineId,
                    lowConfidence = isLow,
                    errorKind = if (clean.isBlank()) SpeechErrorKind.NO_SPEECH_DETECTED else if (isLow) SpeechErrorKind.LOW_CONFIDENCE else null,
                    latencyMs = System.currentTimeMillis() - started
                )
            } catch (c: CancellationException) {
                throw c
            } catch (_: Throwable) {
                AsrTranscriptResult(
                    engineId = gemmaEngineId,
                    errorKind = SpeechErrorKind.RECOGNITION_FAILED,
                    latencyMs = System.currentTimeMillis() - started
                )
            }
        }

        if (mode == AsrEngineMode.GEMMA) {
            return AsrTranscriptResult(errorKind = SpeechErrorKind.MODEL_NOT_INSTALLED)
        }
        return AsrTranscriptResult(errorKind = SpeechErrorKind.MODEL_NOT_INSTALLED)
    }

    private fun obtainSherpa(pack: AsrModelPack): SherpaOnnxAsrEngine {
        val current = sherpaEngine
        if (current != null && sherpaPackId == pack.id) return current
        current?.close()
        val created = SherpaOnnxAsrEngine(pack, modelManager.packDir(pack))
        sherpaEngine = created
        sherpaPackId = pack.id
        return created
    }

    override fun close() {
        sherpaEngine?.close()
        sherpaEngine = null
        sherpaPackId = ""
    }
}
