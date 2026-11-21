package com.ledgerai.personal

import android.Manifest
import android.app.KeyguardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.launch

/**
 * Minimal visible offline voice capture UI launched directly by the Voice arq. widget.
 * Never opens full Ask arq. before recording completes; respects RECORD_AUDIO and device keyguard.
 */
class QuickVoiceActivity : FragmentActivity() {
    private lateinit var vm: LedgerViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        vm = ViewModelProvider(this)[LedgerViewModel::class.java]
        vm.quickAskOnly = true

        setContent {
            val appearance by vm.appearance.collectAsState()
            val ready by vm.ready.collectAsState()
            val dark = when (appearance) {
                "Dark" -> true
                "Light" -> false
                else -> isSystemInDarkTheme()
            }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            LedgerTheme(dark) {
                Surface(Modifier.fillMaxSize().testTag("quick-voice-screen"), color = MaterialTheme.colorScheme.background) {
                    QuickVoiceCaptureSurface(
                        vm = vm,
                        ready = ready,
                        onTranscriptConfirmed = { transcript ->
                            startActivity(QuickAskActivity.voiceResultIntent(this@QuickVoiceActivity, transcript))
                            finishAndRemoveTask()
                        },
                        onCancel = { finishAndRemoveTask() }
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (getSystemService(KeyguardManager::class.java).isDeviceLocked) {
            finishAndRemoveTask()
            return
        }
        if (::vm.isInitialized) vm.aiForeground.value = true
    }

    override fun onStop() {
        super.onStop()
        if (::vm.isInitialized) {
            vm.aiForeground.value = false
        }
    }
}

@Composable
private fun QuickVoiceCaptureSurface(
    vm: LedgerViewModel,
    ready: Boolean,
    onTranscriptConfirmed: (String) -> Unit,
    onCancel: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val accounts by vm.accounts.collectAsState()

    var permitted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    var startedOnce by remember { mutableStateOf(false) }
    var transcribing by remember { mutableStateOf(false) }
    var draftTranscript by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf("") }
    var lastRecorded by remember { mutableStateOf<RecordedAudioResult?>(null) }
    var languageChoice by remember { mutableStateOf(vm.asr.voiceLanguage()) }

    val useRecordedPipeline = vm.asr.engineMode() != AsrEngineMode.ANDROID &&
        (vm.asr.hasRecordedAudioFallback() || Build.VERSION.SDK_INT < 31 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(context))

    val pipeline = remember(context) { AudioCapturePipeline(context) }
    val recActive by pipeline.recording.collectAsState()
    val recAmp by pipeline.amplitude.collectAsState()
    val recMs by pipeline.elapsedMs.collectAsState()

    var platformListening by remember { mutableStateOf(false) }
    var platformAmp by remember { mutableFloatStateOf(0f) }

    fun handleRecorded(result: RecordedAudioResult) {
        if (result.errorKind != null && result.errorKind != SpeechErrorKind.LOW_CONFIDENCE) {
            errorMessage = SpeechErrorClassifier.message(result.errorKind)
            AudioCapturePipeline.deleteTempWav(result.wavFile)
            lastRecorded = null
            return
        }
        lastRecorded = result
        transcribing = true
        errorMessage = ""
        statusMessage = v6Text("Mentranskripsi secara offline…", "Transcribing offline…")
        scope.launch {
            try {
                val res = vm.asr.transcribeRecorded(result, accounts)
                if (res.text.isNotBlank() && !res.lowConfidence && res.errorKind == null) {
                    AudioCapturePipeline.deleteTempWav(result.wavFile)
                    lastRecorded = null
                    onTranscriptConfirmed(res.text)
                } else if (res.text.isNotBlank()) {
                    draftTranscript = res.text
                    statusMessage = SpeechErrorClassifier.message(res.errorKind ?: SpeechErrorKind.LOW_CONFIDENCE)
                } else {
                    errorMessage = SpeechErrorClassifier.message(res.errorKind ?: SpeechErrorKind.RECOGNITION_FAILED)
                    statusMessage = ""
                }
            } finally {
                transcribing = false
            }
        }
    }

    val platformEngine = remember(languageChoice, useRecordedPipeline) {
        if (useRecordedPipeline || Build.VERSION.SDK_INT < 31 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) null
        else AndroidOfflineSpeechEngine(
            context = context,
            onTranscript = { t ->
                draftTranscript = t.text
                if (t.isFinal && t.text.isNotBlank()) {
                    onTranscriptConfirmed(t.text)
                }
            },
            onListening = {
                platformListening = it
                if (!it) platformAmp = 0f
            },
            onError = { code ->
                errorMessage = SpeechErrorClassifier.message(SpeechErrorClassifier.classify(code))
            },
            onRms = { platformAmp = it }
        )
    }

    DisposableEffect(platformEngine) {
        onDispose {
            platformEngine?.close()
            pipeline.cancel()
            AudioCapturePipeline.deleteTempWav(lastRecorded?.wavFile)
        }
    }

    fun startRecordingNow() {
        errorMessage = ""
        statusMessage = ""
        if (useRecordedPipeline) {
            if (!vm.asr.hasRecordedAudioFallback()) {
                errorMessage = SpeechErrorClassifier.message(SpeechErrorKind.MODEL_NOT_INSTALLED)
                return
            }
            pipeline.start(scope) { handleRecorded(it) }
        } else if (platformEngine != null) {
            runCatching { platformEngine.start(vm.asr.resolvedPlatformLanguage()) }
                .onFailure { errorMessage = SpeechErrorClassifier.message(SpeechErrorKind.MIC_UNAVAILABLE) }
        } else {
            errorMessage = SpeechErrorClassifier.message(SpeechErrorKind.MODEL_NOT_INSTALLED)
        }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permitted = granted
        if (granted && !startedOnce) {
            startedOnce = true
            startRecordingNow()
        } else if (!granted) {
            errorMessage = SpeechErrorClassifier.message(SpeechErrorKind.PERMISSION_DENIED)
        }
    }

    LaunchedEffect(ready, permitted) {
        if (!ready || startedOnce) return@LaunchedEffect
        if (permitted) {
            startedOnce = true
            startRecordingNow()
        } else {
            startedOnce = true
            permLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), contentAlignment = Alignment.Center) {
        val isRecording = recActive || platformListening
        val dark = MaterialTheme.colorScheme.background == Color.Black
        val stroke = if (dark) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
        Surface(
            Modifier.fillMaxWidth().widthIn(max = 480.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, stroke)
        ) {
            Column(
                Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Voice arq.", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Surface(
                        onClick = {
                            val next = when (languageChoice) {
                                "auto" -> "id-ID"
                                "id-ID" -> "en-US"
                                else -> "auto"
                            }
                            languageChoice = next
                            vm.asr.setVoiceLanguage(next)
                        },
                        shape = CircleShape,
                        color = Lavender.copy(alpha = 0.14f)
                    ) {
                        Text(
                            when (languageChoice) {
                                "id-ID" -> "ID"
                                "en-US" -> "EN"
                                else -> "ID / EN"
                            },
                            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Caption(vm.asr.activeEngineSummary())

                Box(Modifier.height(64.dp), contentAlignment = Alignment.Center) {
                    when {
                        transcribing -> CircularProgressIndicator(Modifier.size(32.dp), color = Lavender)
                        isRecording -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            VoiceWaveformBars(if (recActive) recAmp else platformAmp, Modifier.height(28.dp))
                            val sec = (recMs / 1000L).coerceAtLeast(0L)
                            Text(
                                if (recActive) v6Text("Mendengarkan · %02d:%02d".format(sec / 60, sec % 60), "Listening · %02d:%02d".format(sec / 60, sec % 60))
                                else v6Text("Mendengarkan…", "Listening…"),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
                            )
                        }
                        else -> Icon(CoolIcons.Mic, null, Modifier.size(32.dp), tint = Lavender)
                    }
                }

                if (statusMessage.isNotBlank()) Caption(statusMessage)
                if (errorMessage.isNotBlank()) ErrorText(errorMessage)

                if (draftTranscript.isNotBlank() && !isRecording && !transcribing) {
                    Field(
                        label = v6Text("Periksa transkrip sebelum kirim", "Review transcript before sending"),
                        value = draftTranscript,
                        onChange = { draftTranscript = it },
                        single = false
                    )
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            pipeline.cancel()
                            platformEngine?.close()
                            AudioCapturePipeline.deleteTempWav(lastRecorded?.wavFile)
                            onCancel()
                        },
                        Modifier.weight(1f).height(48.dp),
                        shape = CircleShape
                    ) {
                        Text(v6Text("Batal", "Cancel"), fontSize = 12.sp)
                    }

                    when {
                        !permitted -> Button(
                            onClick = { permLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            Modifier.weight(1f).height(48.dp),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Lavender, contentColor = Color(0xFF191A18))
                        ) {
                            Text(v6Text("Izinkan mikrofon", "Allow mic"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }

                        isRecording -> Button(
                            onClick = {
                                if (recActive) pipeline.stop()
                                else platformEngine?.stop()
                            },
                            Modifier.weight(1f).height(48.dp).testTag("quick-voice-stop"),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Lavender, contentColor = Color(0xFF191A18))
                        ) {
                            Text(v6Text("Selesai", "Stop"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }

                        draftTranscript.isNotBlank() -> Button(
                            onClick = {
                                AudioCapturePipeline.deleteTempWav(lastRecorded?.wavFile)
                                onTranscriptConfirmed(draftTranscript)
                            },
                            Modifier.weight(1f).height(48.dp),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Lavender, contentColor = Color(0xFF191A18))
                        ) {
                            Text(v6Text("Lanjut ke Ask arq.", "Continue"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }

                        lastRecorded != null -> Button(
                            onClick = { lastRecorded?.let { handleRecorded(it) } },
                            Modifier.weight(1f).height(48.dp),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Lavender, contentColor = Color(0xFF191A18))
                        ) {
                            Text(v6Text("Ulang transkrip", "Retry"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }

                        else -> Button(
                            onClick = { startRecordingNow() },
                            Modifier.weight(1f).height(48.dp),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Lavender, contentColor = Color(0xFF191A18))
                        ) {
                            Text(v6Text("Rekam lagi", "Record again"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                if (!permitted) {
                    TextButton(
                        onClick = {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                            )
                        }
                    ) {
                        Text(v6Text("Buka Pengaturan Android", "Open Android Settings"), fontSize = 11.sp)
                    }
                }
            }
        }
    }
}
