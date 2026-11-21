package com.ledgerai.personal

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    V6PreferenceGroup(
        description=v6Text("Hanya di perangkat ini. Memori tidak disertakan dalam backup atau PDF keuangan. Menghapus ingatan tetap menyimpan chat aslinya.",
            "On this device only. Memories are excluded from backups and financial PDFs. Forgetting a memory keeps its original chat.")
    ) {
        Toggle(v6Text("Memori pribadi","Personalized memory"),v6Text("Gunakan preferensi yang sudah kamu setujui di chat lain.","Use preferences you have approved across chats."),enabled) {
            vm.setting("personalMemory",it);enabled=it;editing=null;rows=emptyList();vm.aiConversation.discardDialogue()
        }
        if(enabled) {
            HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha=.35f))
            Toggle(v6Text("Pelajari pola review","Learn from budget reviews"),v6Text("Sarankan preferensi setelah pilihan berulang.","Suggest a preference after repeated choices."),behavior) {
                behavior=it;vm.setting("memoryBehavior",it)
            }
            HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha=.35f))
            Column(Modifier.padding(top=4.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                Text(v6Text("Simpan ingatan selama","Keep memories for"),fontSize=12.sp,fontWeight=FontWeight.Medium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                CompositionLocalProvider(LocalV6InsideMenu provides true){
                    V6SegmentedTabs(listOf("30","90","365"),days.toString(),{selected->
                        val duration=selected.toInt()
                        scope.launch {store.dao.shorten(duration*86_400_000L);vm.prefs.edit().putInt("memoryRetention",duration).apply();days=duration;page=0}
                    }){"$it "+v6Text("hari","days")}
                }
            }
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
        V6PreferenceGroup(v6Text("Ingatan & usulan","Memories & suggestions")) {
            if(rows.isEmpty())Caption(v6Text("Minta Ask arq. untuk mengingat preferensimu.","Ask arq. to remember a preference."))
            val visibleRows=rows.take(20)
            val dark=MaterialTheme.colorScheme.background==androidx.compose.ui.graphics.Color.Black
            val positiveInk=if(dark)Mint else MaterialTheme.colorScheme.secondary
            visibleRows.forEachIndexed { index, row ->
                val suggested=row.status=="SUGGESTED"
                val prefix=if(suggested)v6Text("Tinjau","Review") else v6Text("Tersimpan","Saved")
                val badgeColor=if(suggested)MaterialTheme.colorScheme.primary else positiveInk
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            scope.launch {
                                val ref=store.dao.provenance(row.id)
                                val prior=if(row.status=="SUGGESTED" && row.slot!="EPISODE")store.dao.preference(row.slot,store.cutoff()) else null
                                source=(prior?.let { v6Text("Mengganti","Replaces")+" "+it.content+" · " }.orEmpty())+(ref?.reason ?: v6Text("Preferensi disetujui, chat asal sudah dihapus.","Approved preference, original chat removed."))
                                editing=row
                            }
                        }
                        .padding(vertical=12.dp,horizontal=4.dp),
                    verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(color=badgeColor,fontWeight=FontWeight.SemiBold)){append(prefix)}
                            append(" · ")
                            append(row.content)
                        },
                        Modifier.weight(1f),
                        fontSize=13.sp,
                        lineHeight=19.sp,
                        maxLines=2,
                        overflow=TextOverflow.Ellipsis
                    )
                    Icon(CoolIcons.ChevronRight,null,Modifier.size(16.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if(index<visibleRows.lastIndex)HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha=.3f))
            }
            if(page>0 || rows.size>20)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                if(page>0)TextButton({page--}){Text(v6Text("Sebelumnya","Previous"))} else Spacer(Modifier.width(1.dp))
                if(rows.size>20)TextButton({page++}){Text(v6Text("Berikutnya","Next"))}
            }
        }
    }
    if(accessible)V6PreferenceAction(v6Text("Hapus semua memori AI","Clear all AI memories"),destructive=true){erase=true}
    if(erase && accessible)V6Confirmation(
        v6Text("Hapus semua ingatan dan usulan?","Clear all memories and suggestions?"),
        v6Text("Hapus semua","Clear all"),
        {erase=false},
        {scope.launch {store.clear();vm.aiConversation.discardDialogue();page=0;generation++;erase=false}},
        danger=true
    ){
        Caption(v6Text("Semua preferensi dan ingatan AI yang tersimpan di perangkat ini akan dihapus. Chat aslinya tetap ada.","All saved AI preferences and memories on this device will be removed. Original chats remain intact."))
    }
    editing?.takeIf { enabled && accessible }?.let { record->
        var value by remember(record.id){mutableStateOf(record.content)}
        Form(v6Text("Tinjau ingatan","Review memory"),{editing=null;error=""},footer={
            SaveButton(v6Text("Setujui","Approve")){
                scope.launch {
                    try { store.confirm(record.id,record.revision,value);vm.aiConversation.discardDialogue();editing=null;generation++;error="" }
                    catch(e:IllegalArgumentException){error=v6Text("Periksa nilai atau buka ulang ingatan terbaru.","Check the value or reopen the latest memory.")}
                }
            }
            TextButton({scope.launch {store.dao.forget(record.id);vm.aiConversation.discardDialogue();editing=null;generation++}},Modifier.fillMaxWidth()){
                Text(v6Text("Lupakan","Forget"),color=MaterialTheme.colorScheme.error,fontSize=12.sp)
            }
        }) {
            Caption(record.slot.lowercase().replace('_',' ')+" · v"+record.revision+" · "+source)
            Field(v6Text("Nilai","Value"),value,{value=it.take(240)},single=false)
            InlineValidationMessage(error.takeIf { it.isNotBlank() })
        }
    }
}
