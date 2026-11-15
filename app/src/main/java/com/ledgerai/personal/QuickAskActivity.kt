package com.ledgerai.personal

import android.app.KeyguardManager
import android.os.Bundle
import android.os.Build
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

enum class AskArqAccess { FULL, WIDGET }

/** Private, separate task. It never changes MainActivity's authentication or lock preference. */
class QuickAskActivity:FragmentActivity() {
    private lateinit var vm:LedgerViewModel
    private var closing=false
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if(Build.VERSION.SDK_INT>=29)window.isNavigationBarContrastEnforced=false
        vm=ViewModelProvider(this)[LedgerViewModel::class.java]
        vm.quickAskOnly=true
        setContent {
            val appearance by vm.appearance.collectAsState();val ready by vm.ready.collectAsState()
            val dark=when(appearance){"Dark"->true;"Light"->false;else->isSystemInDarkTheme()}
            SideEffect {WindowCompat.getInsetsController(window,window.decorView).apply {isAppearanceLightStatusBars=!dark;isAppearanceLightNavigationBars=!dark}}
            LedgerTheme(dark){V6MotionPolicy {
                CompositionLocalProvider(LocalFormFeedback provides if(vm.aiUxV2)FormFeedback(vm.actionError){vm.actionError.value=null;vm.message.value=null}else null){
                    Surface {if(ready){
                        AskArq(vm,"Assistant",access=AskArqAccess.WIDGET){exitAssistant()}
                        QuickAskPanels(vm)
                    }else V6LedgerLoading()}
                }
            }}
        }
    }
    private fun exitAssistant(){if(closing)return;closing=true;vm.cancelAiRequest();lifecycleScope.launch {runCatching {withTimeoutOrNull(1500){vm.closeQuickChat()}};finishAndRemoveTask()}}
    override fun onStart(){
        super.onStart()
        // App biometric is intentionally skipped; the Android device lock is not.
        if(getSystemService(KeyguardManager::class.java).isDeviceLocked){finishAndRemoveTask();return}
        if(::vm.isInitialized)vm.aiForeground.value=true
    }
    override fun onStop(){
        super.onStop()
        if(::vm.isInitialized){vm.aiForeground.value=false;if(!AiTaskService.active()){vm.ai.cancel();vm.run {vm.ai.release()}}}
    }
}
