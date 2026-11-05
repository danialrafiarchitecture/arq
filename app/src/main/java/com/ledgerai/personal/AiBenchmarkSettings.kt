package com.ledgerai.personal

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*

@Composable fun AiBenchmarkSettings(vm:LedgerViewModel) {
    val context=LocalContext.current;val scope=rememberCoroutineScope()
    val requestWorking by vm.aiWorking.collectAsState()
    var report by remember {mutableStateOf(AiBenchmark.read(context))};var progress by remember {mutableStateOf("")};var running by remember {mutableStateOf(false)};var job by remember {mutableStateOf<Job?>(null)};val busy by vm.ai.busy.collectAsState()
    var expanded by remember {mutableStateOf(false)}
    TextButton({expanded=!expanded}){Text(UiCopy.text("Cek performa perangkat"))}
    if(expanded) {
        Caption("Menguji model yang sudah dipasang dengan data contoh. Catatanmu tidak diubah.")
        if(running){LinearProgressIndicator(Modifier.fillMaxWidth());Caption(progress);TextButton({vm.cancelAiRequest()}){Text(UiCopy.text("Hentikan"))}}
        else Button(onClick={running=true;vm.launchAiRequest {try {report=AiBenchmark.run(context,vm.ai){progress=it}}finally{running=false}}},enabled=!busy&&!requestWorking&&AiModels.all.any {vm.ai.installed(it)}){Text(UiCopy.text("Mulai benchmark"))}
        report?.let {r->
            r.samples.forEach {s->Text(UiCopy.text("${AiModels.get(s.model).tier} · ${s.backend} · ${s.task}: ${s.elapsedMs/1000.0}s · ${if(s.passed)"lulus"else"belum lulus"}"),style=MaterialTheme.typography.bodySmall)}
            Caption(r.note)
            if(r.recommendedModel.isNotBlank())Button(onClick={scope.launch {vm.ai.select(AiModels.get(r.recommendedModel));vm.prefs.edit().putString("aiBackend",r.recommendedBackend).putString("aiReasoningProfile","BALANCED").apply();vm.message.value="Rekomendasi diterapkan"}},enabled=!running&&!busy&&!requestWorking){Text(UiCopy.text("Gunakan ${AiModels.get(r.recommendedModel).tier} · ${r.recommendedBackend}"))}
        }
    }
    
}
