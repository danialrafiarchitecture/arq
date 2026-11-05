package com.ledgerai.personal

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.*
import java.time.LocalDate

@Composable fun AiFeedbackButtons(vm:LedgerViewModel,record:AiFeedbackRecord) {
    val summary by vm.aiFeedback.collectAsState();val rating=summary.ratings[record.id]?:0
    var editor by remember(record.id){mutableStateOf(false)}
    Row {
        IconToggleButton(rating==1,{vm.rateAiResponse(record,1)},modifier=Modifier.testTag("ai-feedback-up-${record.id}")) {
            Icon(ArqIcons.ThumbUp,"Jawaban membantu",tint=if(rating==1)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconToggleButton(rating== -1,{vm.rateAiResponse(record,-1)},modifier=Modifier.testTag("ai-feedback-down-${record.id}")) {
            Icon(ArqIcons.ThumbDown,"Jawaban kurang membantu",tint=if(rating== -1)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if(rating!=0)TextButton({editor=true}){Text(UiCopy.text("Catatan"))}
    }
    if(editor) {
        val context=LocalContext.current
        var note by remember {mutableStateOf("")};var expected by remember {mutableStateOf("")};var loading by remember {mutableStateOf(true)};var saving by remember {mutableStateOf(false)}
        var error by remember {mutableStateOf("")}
        LaunchedEffect(record.id){try {withContext(Dispatchers.IO){AiFeedbackLog.record(context,record.id)}?.let {note=it.note;expected=it.expectedAnswer}}catch(e:Exception){error="Catatan lama belum bisa dibaca."}finally{loading=false}}
        Form("Catatan feedback",{editor=false}) {
            OutlinedTextField(note,{note=it.take(2000)},label={Text(UiCopy.text("Apa yang perlu diperbaiki? (opsional)"))},modifier=Modifier.fillMaxWidth(),maxLines=4,enabled=!loading&&!saving)
            OutlinedTextField(expected,{expected=it.take(4000)},label={Text(UiCopy.text("Jawaban atau draft yang benar (opsional)"))},modifier=Modifier.fillMaxWidth(),maxLines=6,enabled=!loading&&!saving)
            if(error.isNotBlank())Caption(error)
            Button({saving=true;vm.annotateAiResponse(record,note,expected){saved->saving=false;if(saved)editor=false else error="Belum tersimpan. Coba lagi."}},enabled=!loading&&!saving,modifier=Modifier.fillMaxWidth()){Text(UiCopy.text("Simpan catatan"))}
        }
    }
}

@Composable fun AiFeedbackSettings(vm:LedgerViewModel) {
    val context=LocalContext.current;val scope=rememberCoroutineScope();val summary by vm.aiFeedback.collectAsState()
    var expanded by remember {mutableStateOf(false)};var exporting by remember {mutableStateOf(false)};var status by remember {mutableStateOf("")};var confirmClear by remember {mutableStateOf(false)}
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/x-ndjson")){uri->if(uri!=null)scope.launch {
        exporting=true;status=""
        try {val count=withContext(Dispatchers.IO){context.contentResolver.openOutputStream(uri,"wt")?.bufferedWriter(Charsets.UTF_8)?.use {AiFeedbackLog.export(context,it)}?:error("Tidak bisa membuka file")};status="$count jawaban diekspor"}
        catch(e:Exception){status="Ekspor belum berhasil. Coba lokasi lain."}finally{exporting=false}
    }}
    TextButton({expanded=!expanded}){Text(UiCopy.text("Log & feedback AI"))}
    if(expanded) {
        Caption("${summary.count} jawaban · ${summary.ratings.count {it.value==1}} membantu · ${summary.ratings.count {it.value== -1}} kurang membantu")
        Caption("Chat dan draft disimpan terenkripsi di HP. Ekspor JSONL berisi konteks chat untuk evaluasi dan latihan berikutnya.")
        Caption("Maksimal 1.000 jawaban / 16 MB; log paling lama dibersihkan otomatis. Foto, audio mentah dan isi Thinking tidak disimpan.")
        Button({export.launch("arq-ai-feedback-${LocalDate.now()}.jsonl")},enabled=summary.count>0&&!exporting,modifier=Modifier.fillMaxWidth()){Text(UiCopy.text("Ekspor log AI"))}
        TextButton({confirmClear=true},enabled=summary.count>0&&!exporting){Text(UiCopy.text("Hapus log AI"))}
        if(status.isNotBlank())Caption(status)
        if(exporting)LinearProgressIndicator(Modifier.fillMaxWidth())
    }
    if(confirmClear)AlertDialog(onDismissRequest={confirmClear=false},title={Text(UiCopy.text("Hapus log AI?"))},text={Text(UiCopy.text("Penilaian dan catatan log akan dihapus. Chat dan transaksi tetap tersedia."))},confirmButton={TextButton({vm.clearAiFeedback();confirmClear=false}){Text(UiCopy.text("Hapus"))}},dismissButton={TextButton({confirmClear=false}){Text(UiCopy.text("Batal"))}})
}
