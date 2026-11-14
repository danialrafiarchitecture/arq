package com.ledgerai.personal

import android.app.KeyguardManager
import android.os.Bundle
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
        enableEdgeToEdge();window.isNavigationBarContrastEnforced=false
        vm=ViewModelProvider(this)[LedgerViewModel::class.java]
        vm.quickAskOnly=true
        setContent {
            val appearance by vm.appearance.collectAsState();val ready by vm.ready.collectAsState()
            val dark=when(appearance){"Dark"->true;"Light"->false;else->isSystemInDarkTheme()}
            SideEffect {WindowCompat.getInsetsController(window,window.decorView).apply {isAppearanceLightStatusBars=!dark;isAppearanceLightNavigationBars=!dark}}
            LedgerTheme(dark){V6MotionPolicy {
                CompositionLocalProvider(LocalFormFeedback provides if(vm.aiUxV2)FormFeedback(vm.actionError){vm.actionError.value=null;vm.message.value=null}else null){
                    Surface {if(ready)AskArq(vm,"Assistant",access=AskArqAccess.WIDGET){exitAssistant()}else V6LedgerLoading()}
                }
            }}
            val page by vm.requestedPage.collectAsState();val entry by vm.requestedEntry.collectAsState()
            val plan by vm.requestedPlan.collectAsState();val type by vm.requestedTransactionType.collectAsState()
            LaunchedEffect(page,entry,plan,type){
                if(page!=null||entry!=null||plan!=null||type!=null){
                    vm.requestedPage.value=null;vm.requestedEntry.value=null;vm.requestedPlan.value=null;vm.requestedTransactionType.value=null
                    vm.aiRequestError.value=v6Text("Widget ini khusus Ask arq. Buka aplikasi utama untuk mengakses menu lainnya.","This widget is for Ask arq. Open the main app to access other menus.")
                }
            }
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
