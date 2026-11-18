package com.ledgerai.personal

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.*
import java.time.LocalDate

@Composable fun AiFeedbackButtons(vm:LedgerViewModel,record:AiFeedbackRecord) {
    val summary by vm.aiFeedback.collectAsState();val rating=summary.ratings[record.id]?:0
    var editor by rememberSaveable(record.id){mutableStateOf(false)}
    Row {
        IconToggleButton(rating==1,{vm.rateAiResponse(record,1)},modifier=Modifier.testTag("ai-feedback-up-${record.id}")) {
            Icon(ArqIcons.ThumbUp,UiCopy.key(R.string.ui_helpful_answer_4a54b597),tint=if(rating==1)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconToggleButton(rating== -1,{vm.rateAiResponse(record,-1)},modifier=Modifier.testTag("ai-feedback-down-${record.id}")) {
            Icon(ArqIcons.ThumbDown,UiCopy.key(R.string.ui_unhelpful_answer_6dc9eea2),tint=if(rating== -1)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if(rating!=0)TextButton({editor=true}){Text(UiCopy.key(R.string.ui_notes_aacb9fb1))}
    }
    if(editor) {
        val context=LocalContext.current
        var note by rememberSaveable(record.id) {mutableStateOf("")};var expected by rememberSaveable(record.id) {mutableStateOf("")};var loadedDraft by rememberSaveable(record.id) {mutableStateOf(false)};var loading by remember {mutableStateOf(!loadedDraft)};var saving by remember {mutableStateOf(false)}
        var error by remember {mutableStateOf("")}
        LaunchedEffect(record.id){if(loadedDraft)return@LaunchedEffect;try {withContext(Dispatchers.IO){AiFeedbackLog.record(context,record.id)}?.let {note=it.note;expected=it.expectedAnswer};loadedDraft=true}catch(e:CancellationException){throw e}catch(e:Exception){error="Catatan lama belum bisa dibaca."}finally{loading=false}}
        Form(R.string.ui_feedback_notes_1c2e8551,{editor=false}) {
            Field(UiCopy.key(R.string.ui_what_needs_improvement_optional_ab6f78bc),note,{if(!loading&&!saving)note=it.take(2000)},single=false)
            Field(UiCopy.key(R.string.ui_correct_answer_or_draft_optional_f4f22da0),expected,{if(!loading&&!saving)expected=it.take(4000)},single=false)
            if(error.isNotBlank())Caption(error)
            Button({saving=true;vm.annotateAiResponse(record,note,expected){saved->saving=false;if(saved)editor=false else error="Belum tersimpan. Coba lagi."}},enabled=!loading&&!saving,modifier=Modifier.fillMaxWidth()){Text(UiCopy.key(R.string.ui_save_notes_3f8f022e))}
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
    V6PreferenceGroup {
        V6PreferenceInfo(v6Text("Jawaban tersimpan","Saved responses"),summary.count.toString());V6PreferenceInfo(v6Text("Membantu","Helpful"),summary.ratings.count {it.value==1}.toString());V6PreferenceInfo(v6Text("Kurang membantu","Unhelpful"),summary.ratings.count {it.value== -1}.toString())
        Caption(R.string.ui_chat_and_drafts_are_encrypted_on_your_phone_jsonl_exports_cont_4ebe6c17)
        Caption(R.string.ui_up_to_1_000_answers_16_mb_old_logs_are_removed_automatically_r_d5590aca)
        Button({export.launch("arq-ai-feedback-${LocalDate.now()}.jsonl")},enabled=summary.count>0&&!exporting,modifier=Modifier.fillMaxWidth()){Text(UiCopy.key(R.string.ui_export_ai_logs_add52227))}
        TextButton({confirmClear=true},enabled=summary.count>0&&!exporting){Text(UiCopy.key(R.string.ui_clear_ai_logs_f7b715d8))}
        if(status.isNotBlank())Caption(status)
        if(exporting)LinearProgressIndicator(Modifier.fillMaxWidth())
    }
    if(confirmClear)Form(v6Text("Hapus log AI?","Clear AI logs?"),{confirmClear=false}){
        Caption(UiCopy.key(R.string.ui_ratings_and_log_notes_will_be_removed_chat_and_transactions_re_1e53193e))
        V6PreferenceAction(v6Text("Hapus log","Clear logs"),destructive=true){vm.clearAiFeedback();confirmClear=false}
        TextButton({confirmClear=false},Modifier.fillMaxWidth()){Text(UiCopy.text("Cancel"))}
    }
}
