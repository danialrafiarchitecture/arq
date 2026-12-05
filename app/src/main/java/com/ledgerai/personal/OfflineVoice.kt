package com.ledgerai.personal

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch

internal data class VoiceCaptureUiState(
    val recording: Boolean = false,
    val transcribing: Boolean = false,
    val amplitude: Float = 0f,
    val elapsedMs: Long = 0L,
    val engineLabel: String = "",
    val canRetryLastAudio: Boolean = false,
    val onStop: () -> Unit = {},
    val onCancel: () -> Unit = {},
    val onRetryAudio: () -> Unit = {},
    val onDismissRetry: () -> Unit = {}
)

/**
 * Offline voice input supporting:
 * 1) Local Sherpa-ONNX offline ASR (Qwen3-ASR 0.6B INT8 or Whisper Small INT8)
 * 2) Local Gemma 4 E2B multimodal audio fallback
 * 3) Android on-device SpeechRecognizer (id-ID primary / en-US, no network fallback)
 */
@Composable
internal fun AiVoiceInput(
    enabled: Boolean,
    nativeAudio: Boolean,
    coordinator: AsrCoordinator? = null,
    accounts: List<Account> = emptyList(),
    onText: (String) -> Unit,
    onAudio: (ByteArray) -> Unit,
    onError: (String) -> Unit,
    onUiStateChanged: ((VoiceCaptureUiState) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val asr = coordinator
    val mode = asr?.engineMode() ?: AsrEngineMode.AUTO
    val hasRecordedEngine = asr?.hasRecordedAudioFallback() == true || nativeAudio
    val platformAvailable = remember {
        Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
    }
    val languageTag = asr?.resolvedPlatformLanguage() ?: if (UiCopy.language == "en") "en-US" else "id-ID"
    var modelFallback by remember(languageTag) { mutableStateOf(false) }

    // Dedicated audio recording pipeline when local Sherpa-ONNX or Gemma multimodal is active (or forced).
    val useRecordedPipeline = when (mode) {
        AsrEngineMode.SHERPA, AsrEngineMode.GEMMA -> true
        AsrEngineMode.ANDROID -> false
        AsrEngineMode.AUTO -> (asr?.modelManager?.firstInstalledPack() != null) || !platformAvailable || nativeAudio || modelFallback
    }

    val textCallback by rememberUpdatedState(onText)
    val errorCallback by rememberUpdatedState(onError)
    val audioCallback by rememberUpdatedState(onAudio)
    val stateCallback by rememberUpdatedState(onUiStateChanged)
    val currentAccounts by rememberUpdatedState(accounts)

    if (useRecordedPipeline && hasRecordedEngine && asr != null) {
        val pipeline = remember(context) { AudioCapturePipeline(context) }
        val recording by pipeline.recording.collectAsState()
        val amplitude by pipeline.amplitude.collectAsState()
        val elapsedMs by pipeline.elapsedMs.collectAsState()
        var transcribing by remember { mutableStateOf(false) }
        var lastRecorded by remember { mutableStateOf<RecordedAudioResult?>(null) }

        fun cleanupLast() {
            AudioCapturePipeline.deleteTempWav(lastRecorded?.wavFile)
            lastRecorded = null
        }

        fun runTranscription(recorded: RecordedAudioResult) {
            if (recorded.errorKind != null && recorded.errorKind != SpeechErrorKind.LOW_CONFIDENCE) {
                errorCallback(SpeechErrorClassifier.message(recorded.errorKind))
                AudioCapturePipeline.deleteTempWav(recorded.wavFile)
                lastRecorded = null
                return
            }
            transcribing = true
            scope.launch {
                try {
                    val res = asr.transcribeRecorded(recorded, currentAccounts)
                    if (res.text.isNotBlank()) {
                        transcribing = false
                        AudioCapturePipeline.deleteTempWav(recorded.wavFile)
                        lastRecorded = null
                        stateCallback?.invoke(VoiceCaptureUiState())
                        textCallback(res.text)
                        if (res.lowConfidence || res.errorKind == SpeechErrorKind.LOW_CONFIDENCE) {
                            errorCallback(SpeechErrorClassifier.message(SpeechErrorKind.LOW_CONFIDENCE))
                        } else if (recorded.interruptedByFocusLoss) {
                            errorCallback(v6Text("Rekaman dihentikan oleh gangguan audio; silakan periksa teks.", "Recording stopped due to audio interruption; please check the text."))
                        }
                    } else {
                        lastRecorded = recorded
                        errorCallback(SpeechErrorClassifier.message(res.errorKind ?: SpeechErrorKind.RECOGNITION_FAILED))
                    }
                } finally {
                    transcribing = false
                }
            }
        }

        LaunchedEffect(recording, transcribing, amplitude, elapsedMs, lastRecorded) {
            stateCallback?.invoke(
                VoiceCaptureUiState(
                    recording = recording,
                    transcribing = transcribing,
                    amplitude = amplitude,
                    elapsedMs = elapsedMs,
                    engineLabel = asr.activeEngineSummary(),
                    canRetryLastAudio = !recording && !transcribing && lastRecorded?.wavBytes != null,
                    onStop = { pipeline.stop() },
                    onCancel = {
                        pipeline.cancel()
                        cleanupLast()
                    },
                    onRetryAudio = { lastRecorded?.let { runTranscription(it) } },
                    onDismissRetry = { cleanupLast() }
                )
            )
        }

        DisposableEffect(Unit) {
            onDispose {
                pipeline.cancel()
                cleanupLast()
                stateCallback?.invoke(VoiceCaptureUiState())
            }
        }

        fun beginRecording() {
            if (transcribing) return
            if (recording) {
                pipeline.stop()
                return
            }
            cleanupLast()
            pipeline.start(scope) { recorded -> runTranscription(recorded) }
        }

        val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) beginRecording()
            else errorCallback(SpeechErrorClassifier.message(SpeechErrorKind.PERMISSION_DENIED))
        }

        IconButton(
            onClick = {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    beginRecording()
                } else {
                    permission.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            enabled = enabled || recording,
            modifier = Modifier.testTag("ask-voice-button")
        ) {
            if (transcribing) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Lavender)
            } else {
                Icon(
                    if (recording) ArqIcons.Close else ArqIcons.Mic,
                    UiCopy.key(if (recording) R.string.aiux_speech_stop else R.string.aiux_speech_start),
                    tint = if (recording) MaterialTheme.colorScheme.error else LocalContentColor.current
                )
            }
        }
        return
    }

    if (Build.VERSION.SDK_INT < 31 || !platformAvailable || modelFallback) {
        IconButton(
            onClick = { errorCallback(SpeechErrorClassifier.message(SpeechErrorKind.MODEL_NOT_INSTALLED)) },
            enabled = enabled,
            modifier = Modifier.testTag("ask-voice-button")
        ) {
            Icon(
                ArqIcons.Mic,
                UiCopy.key(R.string.aiux_speech_record_limited),
                tint = LocalContentColor.current.copy(alpha = 0.6f)
            )
        }
        return
    }

    var listening by remember { mutableStateOf(false) }
    var rmsLevel by remember { mutableFloatStateOf(0f) }
    val recognizer = remember(languageTag, nativeAudio) {
        AndroidOfflineSpeechEngine(
            context = context,
            onTranscript = { result -> textCallback(result.text) },
            onListening = { listening = it; if (!it) rmsLevel = 0f },
            onError = { code ->
                val kind = SpeechErrorClassifier.classify(code)
                val unavailable = code == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                    code == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
                if (unavailable && nativeAudio) {
                    modelFallback = true
                }
                val msg = if (unavailable && nativeAudio) {
                    UiCopy.key(R.string.aiux_speech_unavailable)
                } else if (unavailable) {
                    UiCopy.key(R.string.aiux_speech_language_missing)
                } else {
                    SpeechErrorClassifier.message(kind)
                }
                errorCallback(msg)
            },
            onRms = { rmsLevel = it }
        )
    }

    LaunchedEffect(listening, rmsLevel) {
        stateCallback?.invoke(
            VoiceCaptureUiState(
                recording = listening,
                transcribing = false,
                amplitude = rmsLevel,
                elapsedMs = 0L,
                engineLabel = "Android ($languageTag)",
                onStop = { recognizer.stop() },
                onCancel = { recognizer.close() }
            )
        )
    }

    DisposableEffect(recognizer) {
        recognizer.checkLanguage(languageTag) { supported ->
            if (supported == false && nativeAudio && !listening) {
                modelFallback = true
            }
        }
        onDispose {
            recognizer.close()
            stateCallback?.invoke(VoiceCaptureUiState())
        }
    }

    fun begin() {
        if (listening) {
            recognizer.stop()
            return
        }
        runCatching { recognizer.start(languageTag) }
            .onFailure {
                listening = false
                errorCallback(SpeechErrorClassifier.message(SpeechErrorKind.MIC_UNAVAILABLE))
            }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) begin()
        else errorCallback(SpeechErrorClassifier.message(SpeechErrorKind.PERMISSION_DENIED))
    }

    IconButton(
        onClick = {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                begin()
            } else {
                permission.launch(Manifest.permission.RECORD_AUDIO)
            }
        },
        enabled = enabled || listening,
        modifier = Modifier.testTag("ask-voice-button")
    ) {
        Icon(
            if (listening) ArqIcons.Close else ArqIcons.Mic,
            UiCopy.key(if (listening) R.string.aiux_speech_stop else R.string.aiux_speech_start),
            tint = if (listening) MaterialTheme.colorScheme.error else LocalContentColor.current
        )
    }
}

@Composable
internal fun V6VoiceStatusBar(state: VoiceCaptureUiState) {
    val visible = state.recording || state.transcribing || state.canRetryLastAudio
    AnimatedVisibility(visible = visible) {
        val dark = MaterialTheme.colorScheme.background == Color.Black
        val stroke = if (dark) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .testTag("voice-status-bar"),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, stroke)
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.transcribing) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Lavender)
                    Column(Modifier.weight(1f)) {
                        Text(
                            v6Text("Mentranskripsi suara secara offline…", "Transcribing offline speech…"),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        if (state.engineLabel.isNotBlank()) {
                            Text(state.engineLabel, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else if (state.recording) {
                    VoiceWaveformBars(state.amplitude, Modifier.height(22.dp))
                    val sec = (state.elapsedMs / 1000L).coerceAtLeast(0L)
                    Column(Modifier.weight(1f)) {
                        Text(
                            v6Text("Mendengarkan · %02d:%02d".format(sec / 60, sec % 60), "Listening · %02d:%02d".format(sec / 60, sec % 60)),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
                        )
                        if (state.engineLabel.isNotBlank()) {
                            Text(state.engineLabel, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    TextButton(onClick = state.onCancel) {
                        Text(v6Text("Batal", "Cancel"), fontSize = 11.sp)
                    }
                    FilledIconButton(
                        onClick = state.onStop,
                        modifier = Modifier.size(34.dp).testTag("voice-stop-button"),
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = Lavender, contentColor = Color(0xFF191A18))
                    ) {
                        Icon(CoolIcons.Check, UiCopy.key(R.string.aiux_speech_stop), Modifier.size(16.dp))
                    }
                } else if (state.canRetryLastAudio) {
                    Text(
                        v6Text("Audio tersimpan sementara.", "Audio kept temporarily for retry."),
                        Modifier.weight(1f),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = state.onRetryAudio) {
                        Text(v6Text("Coba ulang transkripsi", "Retry transcription"), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    IconButton(onClick = state.onDismissRetry, modifier = Modifier.size(32.dp)) {
                        Icon(CoolIcons.Close, v6Text("Tutup", "Dismiss"), Modifier.size(15.dp))
                    }
                }
            }
        }
    }
}

@Composable
internal fun VoiceWaveformBars(amplitude: Float, modifier: Modifier = Modifier) {
    val barMultipliers = listOf(0.45f, 0.85f, 1.0f, 0.7f, 0.5f)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        barMultipliers.forEach { mult ->
            val h = (6f + 16f * (amplitude * mult).coerceIn(0.05f, 1f)).dp
            Box(
                Modifier
                    .width(3.dp)
                    .height(h)
                    .background(Lavender, CircleShape)
            )
        }
    }
}
