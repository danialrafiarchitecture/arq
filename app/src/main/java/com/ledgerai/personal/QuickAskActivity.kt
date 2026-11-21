package com.ledgerai.personal

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

enum class AskArqAccess { FULL, WIDGET }

/** Private, separate task for Ask arq., Voice arq. handoff, and direct Scan arq. camera capture. */
class QuickAskActivity : FragmentActivity() {
    companion object {
        const val EXTRA_START_MODE = "arq.quick.startMode"
        const val MODE_ASK = "ASK"
        const val MODE_SCAN = "SCAN"
        const val EXTRA_INITIAL_TRANSCRIPT = "arq.quick.transcript"
        const val EXTRA_AUTO_SUBMIT = "arq.quick.autoSubmit"

        fun scanIntent(context: Context): Intent = Intent(context, QuickAskActivity::class.java).apply {
            action = "com.ledgerai.personal.WIDGET_SCAN"
            putExtra(EXTRA_START_MODE, MODE_SCAN)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        fun voiceResultIntent(context: Context, transcript: String, autoSubmit: Boolean = true): Intent =
            Intent(context, QuickAskActivity::class.java).apply {
                action = "com.ledgerai.personal.WIDGET_VOICE_RESULT"
                putExtra(EXTRA_START_MODE, MODE_ASK)
                putExtra(EXTRA_INITIAL_TRANSCRIPT, transcript)
                putExtra(EXTRA_AUTO_SUBMIT, autoSubmit)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
    }

    private lateinit var vm: LedgerViewModel
    private var closing = false
    private var intentLaunchState by mutableStateOf<LaunchArgs?>(null)

    private data class LaunchArgs(
        val startScan: Boolean,
        val transcript: String?,
        val autoSubmit: Boolean
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        vm = ViewModelProvider(this)[LedgerViewModel::class.java]
        vm.quickAskOnly = true
        intentLaunchState = parseLaunch(intent)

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

            val args = intentLaunchState ?: LaunchArgs(false, null, false)
            var scanGateOpen by rememberSaveable(args.startScan) { mutableStateOf(args.startScan) }
            var capturedPhotoUri by rememberSaveable { mutableStateOf<String?>(null) }
            var capturedOcrOverride by rememberSaveable { mutableStateOf<String?>(null) }

            LedgerTheme(dark) {
                V6MotionPolicy {
                    CompositionLocalProvider(
                        LocalFormFeedback provides if (vm.aiUxV2) FormFeedback(vm.actionError) {
                            vm.actionError.value = null
                            vm.message.value = null
                        } else null
                    ) {
                        Surface {
                            if (scanGateOpen) {
                                // Direct Scan arq. launch: show CameraX / Photo Review BEFORE ever showing Ask chat.
                                ReceiptCamera(
                                    dismiss = { finishAndRemoveTask() },
                                    captured = { uri ->
                                        capturedPhotoUri = uri.toString()
                                        capturedOcrOverride = null
                                        scanGateOpen = false
                                    },
                                    onCapturedWithOcr = { uri, editedOcr ->
                                        capturedPhotoUri = uri.toString()
                                        capturedOcrOverride = editedOcr
                                        scanGateOpen = false
                                    }
                                )
                            } else if (ready) {
                                AskArq(
                                    vm = vm,
                                    page = "Assistant",
                                    access = AskArqAccess.WIDGET,
                                    initialTranscript = args.transcript,
                                    autoSubmitTranscript = args.autoSubmit,
                                    initialPhotoUri = capturedPhotoUri?.let(Uri::parse),
                                    initialOcrOverride = capturedOcrOverride
                                ) { exitAssistant() }
                                QuickAskPanels(vm)
                            } else {
                                V6LedgerLoading()
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasExtra(EXTRA_START_MODE) || intent.hasExtra(EXTRA_INITIAL_TRANSCRIPT)) {
            setIntent(intent)
            intentLaunchState = parseLaunch(intent)
        }
    }

    private fun parseLaunch(i: Intent?): LaunchArgs = LaunchArgs(
        startScan = i?.getStringExtra(EXTRA_START_MODE) == MODE_SCAN,
        transcript = i?.getStringExtra(EXTRA_INITIAL_TRANSCRIPT),
        autoSubmit = i?.getBooleanExtra(EXTRA_AUTO_SUBMIT, false) == true
    )

    private fun exitAssistant() {
        if (closing) return
        closing = true
        vm.cancelAiRequest()
        lifecycleScope.launch {
            runCatching { withTimeoutOrNull(1500) { vm.closeQuickChat() } }
            finishAndRemoveTask()
        }
    }

    override fun onStart() {
        super.onStart()
        // App biometric is intentionally skipped; the Android device lock is not.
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
            if (!AiTaskService.active()) {
                vm.ai.cancel()
                vm.run { vm.ai.release() }
            }
        }
    }
}
