package com.ledgerai.personal

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch

@Composable
internal fun MemorySettings(vm:LedgerViewModel) {
    var enabled by remember { mutableStateOf(vm.prefs.getBoolean("personalMemory",false)) }
    var behavior by remember { mutableStateOf(vm.prefs.getBoolean("memoryBehavior",false)) }
    var days by remember { mutableIntStateOf(vm.prefs.getInt("memoryRetention",90)) }
    var page by remember { mutableIntStateOf(0) }
    var generation by remember { mutableIntStateOf(0) }
    val store=remember(vm,days){PersonalMemory(vm.db,days)}
    var rows by remember { mutableStateOf(emptyList<MemoryRecord>()) }
    var editing by remember { mutableStateOf<MemoryRecord?>(null) }
    var source by remember { mutableStateOf("") }
    var erase by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val scope=rememberCoroutineScope()
    val foreground by vm.aiForeground.collectAsState()
    val accessible=foreground && !vm.quickAskOnly && (!vm.locked.value || vm.memoryAuthenticated)
    PageTitle(v6Text("Memori AI","AI Memory"),"")
    V6PreferenceGroup {
        Toggle(v6Text("Memori pribadi","Personalized memory"),v6Text("Gunakan preferensi yang sudah kamu setujui di chat lain.","Use preferences you have approved across chats."),enabled) {
            vm.setting("personalMemory",it);enabled=it;editing=null;rows=emptyList();vm.aiConversation.discardDialogue()
        }
        Caption(v6Text("Hanya di perangkat ini. Memori tidak disertakan dalam backup atau PDF keuangan. Menghapus ingatan tetap menyimpan chat aslinya.",
            "On this device only. Memories are excluded from backups and financial PDFs. Forgetting a memory keeps its original chat."))
        if(enabled) {
            Toggle(v6Text("Pelajari pola review","Learn from budget reviews"),v6Text("Sarankan preferensi setelah pilihan berulang.","Suggest a preference after repeated choices."),behavior) {
                behavior=it;vm.setting("memoryBehavior",it)
            }
            Text(v6Text("Simpan ingatan selama","Keep memories for"))
            Row { listOf(30,90,365).forEach { duration->
                TextButton({scope.launch {store.dao.shorten(duration*86_400_000L);vm.prefs.edit().putInt("memoryRetention",duration).apply();days=duration;page=0}},enabled=duration!=days) {
                    Text("$duration "+v6Text("hari","days"))
                }
            } }
        }
    }
    LaunchedEffect(enabled,accessible,days,page,generation) {
        rows=emptyList()
        if(enabled && accessible) {
            store.compact()
            rows=store.dao.page(store.cutoff(),21,page*20)
            if(rows.isEmpty() && page>0)page--
        }
    }
    if(accessible && enabled) {
        V6PreferenceGroup {
            Text(v6Text("Ingatan & usulan","Memories & suggestions"))
            if(rows.isEmpty())Caption(v6Text("Minta Ask arq. untuk mengingat preferensimu.","Ask arq. to remember a preference."))
            rows.take(20).forEach { row->
                TextButton({scope.launch {
                    val ref=store.dao.provenance(row.id)
                    val prior=if(row.status=="SUGGESTED" && row.slot!="EPISODE")store.dao.preference(row.slot,store.cutoff()) else null
                    source=(prior?.let { v6Text("Mengganti","Replaces")+" "+it.content+" · " }.orEmpty())+(ref?.reason ?: v6Text("Preferensi disetujui, chat asal sudah dihapus.","Approved preference, original chat removed."))
                    editing=row
                }}) { Text((if(row.status=="SUGGESTED")v6Text("Tinjau","Review") else v6Text("Tersimpan","Saved"))+" · "+row.content) }
            }
            Row {
                if(page>0)TextButton({page--}){Text(v6Text("Sebelumnya","Previous"))}
                if(rows.size>20)TextButton({page++}){Text(v6Text("Berikutnya","Next"))}
            }
        }
    }
    if(accessible)TextButton({erase=true}){Text(v6Text("Hapus semua memori AI","Clear all AI memories"))}
    if(erase && accessible)AlertDialog(onDismissRequest={erase=false},title={Text(v6Text("Hapus semua ingatan dan usulan?","Clear all memories and suggestions?"))},
        confirmButton={TextButton({scope.launch {store.clear();vm.aiConversation.discardDialogue();page=0;generation++;erase=false}}){Text(v6Text("Hapus semua","Clear all"))}},
        dismissButton={TextButton({erase=false}){Text(v6Text("Batal","Cancel"))}})
    editing?.takeIf { enabled && accessible }?.let { record->
        var value by remember(record.id){mutableStateOf(record.content)}
        AlertDialog(onDismissRequest={editing=null;error=""},title={Text(v6Text("Tinjau ingatan","Review memory"))},
            text={androidx.compose.foundation.layout.Column {
                Caption(record.slot.lowercase().replace('_',' ')+" · v"+record.revision+" · "+source)
                Field(v6Text("Nilai","Value"),value,{value=it.take(240)})
                if(error.isNotBlank())Caption(error)
                TextButton({scope.launch {store.dao.forget(record.id);vm.aiConversation.discardDialogue();editing=null;generation++}}){Text(v6Text("Lupakan","Forget"))}
            }},confirmButton={TextButton({scope.launch {
                try { store.confirm(record.id,record.revision,value);vm.aiConversation.discardDialogue();editing=null;generation++;error="" }
                catch(e:IllegalArgumentException){error=v6Text("Periksa nilai atau buka ulang ingatan terbaru.","Check the value or reopen the latest memory.")}
            }}){Text(v6Text("Setujui","Approve"))}},dismissButton={TextButton({editing=null;error=""}){Text(v6Text("Batal","Cancel"))}})
    }
}
