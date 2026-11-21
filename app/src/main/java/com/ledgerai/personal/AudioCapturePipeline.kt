package com.ledgerai.personal

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.NoiseSuppressor
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class SpeechErrorKind {
    EXCESSIVE_NOISE,
    NO_SPEECH_DETECTED,
    MIC_UNAVAILABLE,
    RECOGNITION_FAILED,
    LOW_CONFIDENCE,
    PERMISSION_DENIED,
    MODEL_NOT_INSTALLED,
    TIMEOUT,
    CANCELLED
}

internal object SpeechErrorClassifier {
    fun classify(androidErrorCode: Int): SpeechErrorKind = when (androidErrorCode) {
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> SpeechErrorKind.PERMISSION_DENIED
        SpeechRecognizer.ERROR_NO_MATCH -> SpeechErrorKind.NO_SPEECH_DETECTED
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> SpeechErrorKind.TIMEOUT
        SpeechRecognizer.ERROR_AUDIO -> SpeechErrorKind.MIC_UNAVAILABLE
        else -> SpeechErrorKind.RECOGNITION_FAILED
    }

    fun message(kind: SpeechErrorKind): String = when (kind) {
        SpeechErrorKind.EXCESSIVE_NOISE ->
            UiCopy.key(R.string.aiux_speech_err_noise)
        SpeechErrorKind.NO_SPEECH_DETECTED ->
            UiCopy.key(R.string.aiux_speech_err_no_speech)
        SpeechErrorKind.MIC_UNAVAILABLE ->
            UiCopy.key(R.string.aiux_speech_err_mic)
        SpeechErrorKind.LOW_CONFIDENCE ->
            UiCopy.key(R.string.aiux_speech_err_low_confidence)
        SpeechErrorKind.PERMISSION_DENIED ->
            UiCopy.key(R.string.aiux_speech_permission)
        SpeechErrorKind.MODEL_NOT_INSTALLED ->
            UiCopy.key(R.string.aiux_speech_err_model_missing)
        SpeechErrorKind.TIMEOUT ->
            UiCopy.key(R.string.aiux_speech_err_timeout)
        SpeechErrorKind.CANCELLED ->
            UiCopy.key(R.string.aiux_speech_err_cancelled)
        SpeechErrorKind.RECOGNITION_FAILED ->
            UiCopy.key(R.string.aiux_speech_err_failed)
    }
}

internal data class AudioAnalysisResult(
    val sampleRate: Int,
    val totalDurationMs: Long,
    val speechDurationMs: Long,
    val rmsDbfs: Float,
    val noiseFloorDbfs: Float,
    val snrDb: Float,
    val clippingRatio: Float,
    val hasSpeech: Boolean,
    val isExcessiveNoise: Boolean,
    val trimmedPcm: ShortArray
)

internal object AudioSignalAnalyzer {
    const val SAMPLE_RATE = 16_000
    private const val FRAME_MS = 20
    private const val PADDING_MS = 300
    private const val BRIDGE_GAP_FRAMES = 12 // 240 ms pause inside an utterance stays joined

    fun analyze(pcm: ShortArray, sampleRate: Int = SAMPLE_RATE): AudioAnalysisResult {
        if (pcm.isEmpty()) {
            return AudioAnalysisResult(sampleRate, 0L, 0L, -96f, -96f, 0f, 0f, false, false, pcm)
        }
        val frameSamples = (sampleRate * FRAME_MS / 1000).coerceAtLeast(160)
        val totalDurationMs = pcm.size * 1000L / sampleRate
        val frameDbs = ArrayList<Float>((pcm.size / frameSamples) + 1)
        var clipped = 0
        var peakAbs = 0
        var sumSqTotal = 0.0

        var idx = 0
        while (idx < pcm.size) {
            val end = minOf(pcm.size, idx + frameSamples)
            var frameSq = 0.0
            for (i in idx until end) {
                val s = pcm[i].toInt()
                val a = abs(s)
                if (a > peakAbs) peakAbs = a
                if (a >= 32_400) clipped++
                val d = s / 32_768.0
                frameSq += d * d
                sumSqTotal += d * d
            }
            val rms = sqrt(frameSq / (end - idx).coerceAtLeast(1))
            val db = if (rms > 1e-6) (20.0 * log10(rms)).toFloat() else -96f
            frameDbs.add(db)
            idx += frameSamples
        }

        val globalRms = sqrt(sumSqTotal / pcm.size)
        val rmsDbfs = if (globalRms > 1e-6) (20.0 * log10(globalRms)).toFloat() else -96f
        val peakDbfs = if (peakAbs > 0) (20.0 * log10(peakAbs / 32_768.0)).toFloat() else -96f
        val clippingRatio = clipped.toFloat() / pcm.size.toFloat()

        val sortedDbs = frameDbs.sorted()
        val p15Index = ((sortedDbs.size - 1) * 0.15f).toInt().coerceIn(0, sortedDbs.lastIndex)
        val p90Index = ((sortedDbs.size - 1) * 0.90f).toInt().coerceIn(0, sortedDbs.lastIndex)
        val noiseFloorDbfs = sortedDbs[p15Index]
        val activeDb = sortedDbs[p90Index]
        val snrDb = (activeDb - noiseFloorDbfs).coerceAtLeast(0f)

        val speechThreshDb = maxOf(-46f, noiseFloorDbfs + 7.5f)
        val rawActive = BooleanArray(frameDbs.size) { frameDbs[it] >= speechThreshDb }

        // Bridge short silent gaps (< 240 ms) inside a spoken sentence
        val bridged = rawActive.copyOf()
        var lastTrue = -1
        for (f in rawActive.indices) {
            if (rawActive[f]) {
                if (lastTrue >= 0 && f - lastTrue in 2..BRIDGE_GAP_FRAMES) {
                    for (k in (lastTrue + 1) until f) bridged[k] = true
                }
                lastTrue = f
            }
        }

        val speechFrames = bridged.count { it }
        val speechDurationMs = speechFrames.toLong() * FRAME_MS
        val firstActive = bridged.indexOfFirst { it }
        val lastActive = bridged.indexOfLast { it }

        val excessiveNoise = clippingRatio > 0.12f || (noiseFloorDbfs > -18f && snrDb < 4.5f)
        val hasSpeech = speechDurationMs >= 160L && peakDbfs >= -46f && (snrDb >= 4.5f || activeDb >= -32f)

        val trimmed = if (firstActive >= 0 && lastActive >= firstActive) {
            val padFrames = (PADDING_MS / FRAME_MS).coerceAtLeast(1)
            val startFrame = (firstActive - padFrames).coerceAtLeast(0)
            val endFrame = (lastActive + padFrames).coerceAtMost(frameDbs.lastIndex)
            val startSample = (startFrame * frameSamples).coerceIn(0, pcm.size)
            val endSample = minOf(pcm.size, (endFrame + 1) * frameSamples)
            normalizePeak(pcm.copyOfRange(startSample, endSample), snrDb)
        } else {
            normalizePeak(pcm, snrDb)
        }

        return AudioAnalysisResult(
            sampleRate = sampleRate,
            totalDurationMs = totalDurationMs,
            speechDurationMs = speechDurationMs,
            rmsDbfs = rmsDbfs,
            noiseFloorDbfs = noiseFloorDbfs,
            snrDb = snrDb,
            clippingRatio = clippingRatio,
            hasSpeech = hasSpeech,
            isExcessiveNoise = excessiveNoise,
            trimmedPcm = trimmed
        )
    }

    private fun normalizePeak(pcm: ShortArray, snrDb: Float): ShortArray {
        if (pcm.isEmpty()) return pcm
        var peak = 0
        for (s in pcm) {
            val a = abs(s.toInt())
            if (a > peak) peak = a
        }
        // Only boost weak signals that have clear speech SNR so pure ambient noise stays unboosted
        if (peak !in 800..11_999 || snrDb < 4.0f) return pcm
        val gain = (23_000f / peak.toFloat()).coerceIn(1f, 8f)
        return ShortArray(pcm.size) { i ->
            (pcm[i] * gain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    fun pcmBytesToShorts(bytes: ByteArray): ShortArray {
        val count = bytes.size / 2
        val shorts = ShortArray(count)
        ByteBuffer.wrap(bytes, 0, count * 2).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(shorts)
        return shorts
    }

    fun shortsToBytes(shorts: ShortArray): ByteArray {
        val buf = ByteBuffer.allocate(shorts.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        buf.asShortBuffer().put(shorts)
        return buf.array()
    }

    fun shortsToFloat(shorts: ShortArray): FloatArray =
        FloatArray(shorts.size) { shorts[it] / 32_768f }

    fun encodeWav(shorts: ShortArray, sampleRate: Int = SAMPLE_RATE): ByteArray {
        val pcm = shortsToBytes(shorts)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(pcm.size + 36)
        header.put("WAVEfmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1)
        header.putShort(1)
        header.putInt(sampleRate)
        header.putInt(sampleRate * 2)
        header.putShort(2)
        header.putShort(16)
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(pcm.size)
        return header.array() + pcm
    }

    fun readWavFloats(wavFile: File): Pair<FloatArray, Int>? = runCatching {
        val bytes = wavFile.readBytes()
        if (bytes.size <= 44) return null
        val header = ByteBuffer.wrap(bytes, 0, 44).order(ByteOrder.LITTLE_ENDIAN)
        val sampleRate = header.getInt(24).takeIf { it in 8000..48000 } ?: SAMPLE_RATE
        // Scan for "data" subchunk cleanly in case metadata chunks appear
        var offset = 12
        var dataStart = 44
        var dataLen = bytes.size - 44
        while (offset + 8 <= bytes.size) {
            val tag = String(bytes, offset, 4, Charsets.US_ASCII)
            val size = ByteBuffer.wrap(bytes, offset + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (tag == "data" && size >= 0) {
                dataStart = offset + 8
                dataLen = minOf(size, bytes.size - dataStart)
                break
            }
            offset += 8 + size.coerceAtLeast(0)
        }
        val shorts = pcmBytesToShorts(bytes.copyOfRange(dataStart, dataStart + dataLen))
        shortsToFloat(shorts) to sampleRate
    }.getOrNull()
}

internal data class RecordedAudioResult(
    val wavFile: File?,
    val wavBytes: ByteArray?,
    val pcmFloats: FloatArray?,
    val analysis: AudioAnalysisResult?,
    val errorKind: SpeechErrorKind? = null,
    val interruptedByFocusLoss: Boolean = false
)

internal class AudioCapturePipeline(private val context: Context) {
    private val _recording = MutableStateFlow(false)
    val recording: StateFlow<Boolean> = _recording.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _elapsedMs = MutableStateFlow(0L)
    val elapsedMs: StateFlow<Long> = _elapsedMs.asStateFlow()

    private val stopFlag = AtomicBoolean(true)
    private val cancelFlag = AtomicBoolean(false)
    private val interruptedFlag = AtomicBoolean(false)
    private var captureJob: Job? = null
    @Volatile private var activeResult: RecordedAudioResult? = null

    fun start(scope: CoroutineScope, onFinished: (RecordedAudioResult) -> Unit) {
        if (_recording.value) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            onFinished(RecordedAudioResult(null, null, null, null, SpeechErrorKind.PERMISSION_DENIED))
            return
        }
        stopFlag.set(false)
        cancelFlag.set(false)
        interruptedFlag.set(false)
        _amplitude.value = 0f
        _elapsedMs.value = 0L
        _recording.value = true

        captureJob = scope.launch {
            val result = withContext(Dispatchers.IO) { recordInternal() }
            _recording.value = false
            _amplitude.value = 0f
            activeResult = result
            if (!cancelFlag.get()) {
                onFinished(result)
            }
        }
    }

    fun stop() {
        stopFlag.set(true)
    }

    fun cancel() {
        cancelFlag.set(true)
        stopFlag.set(true)
        captureJob?.cancel()
        _recording.value = false
        _amplitude.value = 0f
    }

    private suspend fun recordInternal(): RecordedAudioResult {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setOnAudioFocusChangeListener { change ->
                if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                    interruptedFlag.set(true)
                    stopFlag.set(true)
                }
            }
            .build()
        audioManager?.requestAudioFocus(focusRequest)

        val minBuf = AudioRecord.getMinBufferSize(
            AudioSignalAnalyzer.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(3200)
        val bufferSize = maxOf(minBuf * 2, 6400)

        fun buildRecorder(source: Int): AudioRecord = AudioRecord(
            source,
            AudioSignalAnalyzer.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize
        )

        val preferred = runCatching { buildRecorder(MediaRecorder.AudioSource.VOICE_RECOGNITION) }.getOrNull()
        val recorder = if (preferred?.state == AudioRecord.STATE_INITIALIZED) {
            preferred
        } else {
            preferred?.release()
            buildRecorder(MediaRecorder.AudioSource.MIC)
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { recorder.release() }
            audioManager?.abandonAudioFocusRequest(focusRequest)
            return RecordedAudioResult(null, null, null, null, SpeechErrorKind.MIC_UNAVAILABLE)
        }

        var suppressor: NoiseSuppressor? = null
        try {
            if (NoiseSuppressor.isAvailable()) {
                suppressor = runCatching { NoiseSuppressor.create(recorder.audioSessionId) }
                    .getOrNull()
                    ?.apply { enabled = true }
            }
            recorder.startRecording()
            val out = ByteArrayOutputStream()
            val buf = ByteArray(1600) // ~50 ms @ 16kHz 16-bit mono
            val started = System.currentTimeMillis()
            while (!stopFlag.get() && !cancelFlag.get() && System.currentTimeMillis() - started < 45_000L) {
                currentCoroutineContextOrThrow()
                val read = recorder.read(buf, 0, buf.size)
                if (read < 0) {
                    return RecordedAudioResult(null, null, null, null, SpeechErrorKind.MIC_UNAVAILABLE)
                }
                if (read > 0) {
                    out.write(buf, 0, read)
                    val frame = AudioSignalAnalyzer.pcmBytesToShorts(buf.copyOf(read))
                    var sq = 0.0
                    for (s in frame) {
                        val v = s / 32_768.0
                        sq += v * v
                    }
                    val rms = sqrt(sq / frame.size.coerceAtLeast(1)).toFloat()
                    _amplitude.value = (rms * 4.5f).coerceIn(0f, 1f)
                    _elapsedMs.value = System.currentTimeMillis() - started
                }
            }
            if (cancelFlag.get()) {
                return RecordedAudioResult(null, null, null, null, SpeechErrorKind.CANCELLED)
            }
            val rawShorts = AudioSignalAnalyzer.pcmBytesToShorts(out.toByteArray())
            val analysis = AudioSignalAnalyzer.analyze(rawShorts, AudioSignalAnalyzer.SAMPLE_RATE)
            if (analysis.totalDurationMs < 200L || !analysis.hasSpeech) {
                return RecordedAudioResult(
                    wavFile = null,
                    wavBytes = null,
                    pcmFloats = null,
                    analysis = analysis,
                    errorKind = if (analysis.isExcessiveNoise) SpeechErrorKind.EXCESSIVE_NOISE else SpeechErrorKind.NO_SPEECH_DETECTED,
                    interruptedByFocusLoss = interruptedFlag.get()
                )
            }
            val wavBytes = AudioSignalAnalyzer.encodeWav(analysis.trimmedPcm, AudioSignalAnalyzer.SAMPLE_RATE)
            val floats = AudioSignalAnalyzer.shortsToFloat(analysis.trimmedPcm)
            val folder = File(context.cacheDir, "voice").apply { mkdirs() }
            val wavFile = File(folder, "recording-${uid()}.wav").apply { writeBytes(wavBytes) }
            return RecordedAudioResult(
                wavFile = wavFile,
                wavBytes = wavBytes,
                pcmFloats = floats,
                analysis = analysis,
                errorKind = if (analysis.isExcessiveNoise) SpeechErrorKind.LOW_CONFIDENCE else null,
                interruptedByFocusLoss = interruptedFlag.get()
            )
        } catch (c: CancellationException) {
            throw c
        } catch (_: Exception) {
            return RecordedAudioResult(null, null, null, null, SpeechErrorKind.MIC_UNAVAILABLE)
        } finally {
            runCatching { suppressor?.release() }
            runCatching { recorder.stop() }
            runCatching { recorder.release() }
            audioManager?.abandonAudioFocusRequest(focusRequest)
        }
    }

    private suspend fun currentCoroutineContextOrThrow() {
        kotlin.coroutines.coroutineContext.ensureActive()
    }

    companion object {
        fun cleanTempVoice(context: Context) {
            File(context.cacheDir, "voice").listFiles()?.filter { it.isFile }?.forEach { it.delete() }
        }

        fun deleteTempWav(file: File?) {
            if (file != null && file.isFile && file.parentFile?.name == "voice") {
                runCatching { file.delete() }
            }
        }
    }
}
