package com.ledgerai.personal

import android.content.SharedPreferences
import android.os.Build
import android.os.PowerManager
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

data class InsightAvailability(val model:String,val installed:Boolean,val enabled:Boolean,val foreground:Boolean,val thermal:Int,val settings:Int) {
    val canGenerate:Boolean get()=installed&&enabled&&foreground&&thermal<2
}

/** Observe readiness changes, not every inference status string. No background polling/service. */
@Composable internal fun insightAvailability(vm:LedgerViewModel):InsightAvailability {
    val context=LocalContext.current
    val status by vm.ai.status.collectAsState()
    val foreground by vm.aiForeground.collectAsState()
    var revision by remember {mutableIntStateOf(0)}
    val power=remember(context){context.getSystemService(PowerManager::class.java)}
    var thermal by remember {mutableIntStateOf(if(Build.VERSION.SDK_INT>=29)power.currentThermalStatus else 0)}
    DisposableEffect(vm.prefs) {
        val keys=setOf("aiModel","aiInsights","aiAutomaticInsights","aiBackend","aiTokens","aiTopK","aiTopP","aiTemperature","aiThinking","aiReasoningProfile","aiUserInstruction")
        val listener=SharedPreferences.OnSharedPreferenceChangeListener {_,key->if(key in keys)revision++}
        vm.prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {vm.prefs.unregisterOnSharedPreferenceChangeListener(listener)}
    }
    DisposableEffect(power) {
        if(Build.VERSION.SDK_INT>=29) {
            val listener=PowerManager.OnThermalStatusChangedListener {thermal=it}
            power.addThermalStatusListener(context.mainExecutor,listener)
            onDispose {power.removeThermalStatusListener(listener)}
        } else onDispose {}
    }
    val installed=remember(status,revision){vm.ai.installed()}
    val settings=remember(revision){AiModelOptions.read(vm.prefs).hashCode()+vm.prefs.getString("aiBackend","GPU").hashCode()}
    return InsightAvailability(vm.ai.model.id,installed,vm.prefs.getBoolean("aiInsights",true)&&vm.prefs.getBoolean("aiAutomaticInsights",true),foreground,thermal,settings)
}
