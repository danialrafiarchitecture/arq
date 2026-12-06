package com.ledgerai.personal

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.service.notification.NotificationListenerService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.*
import java.time.format.DateTimeFormatter

@Composable fun CaptureBell(vm:LedgerViewModel){
    val count by vm.db.capture().unread().collectAsState(0)
    IconButton({vm.requestedPage.value="Notifications"},Modifier.size(40.dp).testTag("notification-bell").semantics {stateDescription=if(count>0)"$count unread"else"No unread notifications"}){
        Box {Icon(CoolIcons.Bell,v6Text("Notifikasi","Notifications"),Modifier.size(24.dp));if(count>0)Box(Modifier.align(Alignment.TopEnd).size(6.dp).background(Lavender,CircleShape).testTag("notification-unread-dot"))}
    }
}
@Composable fun NotificationCenterScreen(vm:LedgerViewModel,requested:String,consume:()->Unit,navigate:(String)->Unit){
    val repo=remember(vm){CaptureRepository(vm.db)};val scope=rememberCoroutineScope();val context=LocalContext.current
    var readTab by rememberSaveable {mutableStateOf(false)}
    var limit by rememberSaveable {mutableIntStateOf(50)}
    var cutoff by remember {mutableLongStateOf(System.currentTimeMillis()-NOTICE_RETENTION_MS)}
    val lifecycle=androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycle) {
        val observer=androidx.lifecycle.LifecycleEventObserver {_,e->
            if(e==androidx.lifecycle.Lifecycle.Event.ON_RESUME)cutoff=System.currentTimeMillis()-NOTICE_RETENTION_MS
        }
        lifecycle.lifecycle.addObserver(observer)
        onDispose {lifecycle.lifecycle.removeObserver(observer)}
    }
    val expiry by remember(cutoff){repo.dao.nextReadExpiry(cutoff)}.collectAsState(null)
    LaunchedEffect(expiry,cutoff){
        expiry?.let {
            kotlinx.coroutines.delay((it+NOTICE_RETENTION_MS-System.currentTimeMillis()).coerceAtLeast(1))
            cutoff=System.currentTimeMillis()-NOTICE_RETENTION_MS
        }
    }
    val bills by vm.bills.collectAsState()
    LaunchedEffect(bills){repo.dao.completeResolvedBills(System.currentTimeMillis())}
    val hidden by vm.hidden.collectAsState()
    val accounts by vm.accounts.collectAsState()
    val categories by vm.categories.collectAsState()
    val rules by vm.rules.collectAsState()
    val rows by remember(readTab,limit,cutoff){repo.dao.notices(limit,readTab,cutoff)}.collectAsState(emptyList())
    val visibleRows = remember(rows, readTab) {
        if (readTab) rows.filterNot { it.state == "AI_FILTERED_PROMO" } else rows
    }
    val promoFiltered by repo.dao.aiFilteredPromos().collectAsState(emptyList())
    val aiInstalled = remember { vm.ai.installed() }
    var aiMeta by remember { mutableStateOf<Map<String, CaptureAiMeta>>(emptyMap()) }
    var aiRefining by remember { mutableStateOf(false) }
    var aiProgress by remember { mutableStateOf(0 to 0) }
    var aiBatchJob by remember { mutableStateOf<Job?>(null) }
    var promoExpanded by rememberSaveable { mutableStateOf(false) }
    val unreadLabel=v6Text("Belum dibaca","Unread")
    val readLabel=v6Text("Dibaca","Read")
    var active by rememberSaveable {mutableStateOf("")};var error by remember {mutableStateOf("")}
    LaunchedEffect(requested){if(requested.isNotBlank()){active=requested;consume()}}
    fun launchAiRefinement(forceRerun: Boolean) {
        if (!aiInstalled || aiRefining) return
        aiBatchJob = scope.launch {
            try {
                if (forceRerun) {
                    val targetIds = visibleRows.filter { it.category == "AUTO_CAPTURE" }.map { it.target } + promoFiltered.map { it.id }
                    withContext(Dispatchers.IO) { CaptureAiMetaStore.resetForRerun(context, targetIds) }
                }
                val unrefined = CaptureAiFilter.pendingUnrefinedCount(context, vm.db)
                if (unrefined <= 0) {
                    aiMeta = withContext(Dispatchers.IO) { CaptureAiMetaStore.all(context) }
                    return@launch
                }
                aiRefining = true
                aiProgress = 0 to minOf(unrefined, 4)
                CaptureAiFilter.refinePendingBatch(
                    context = context,
                    db = vm.db,
                    ai = vm.ai,
                    accounts = accounts,
                    categories = categories,
                    rules = rules
                ) { done, total ->
                    aiProgress = done to total
                }
                aiMeta = withContext(Dispatchers.IO) { CaptureAiMetaStore.all(context) }
            } finally {
                aiRefining = false
                aiBatchJob = null
            }
        }
    }
    LaunchedEffect(aiInstalled, readTab) {
        aiMeta = withContext(Dispatchers.IO) { CaptureAiMetaStore.all(context) }
        if (!readTab && aiInstalled && !aiRefining) {
            launchAiRefinement(forceRerun = false)
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            aiBatchJob?.cancel()
            vm.ai.cancel()
        }
    }
    Column(Modifier.fillMaxSize().padding(top=LocalV6ContentInsets.current.calculateTopPadding(),bottom=v6BottomClearance()).padding(horizontal=24.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
        Text(v6Text("Notifikasi","Notifications"),fontSize=24.sp,lineHeight=30.sp,fontWeight=FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Box(Modifier.weight(1f)){
                PillTabs(listOf(unreadLabel,readLabel),if(readTab)readLabel else unreadLabel){readTab=it==readLabel;limit=50}
            }
            IconButton({navigate("Auto Capture")}){Icon(CoolIcons.Settings,v6Text("Pengaturan notifikasi","Notification settings"))}
        }
        if(aiRefining){
            Surface(modifier=Modifier.fillMaxWidth().testTag("ai-capture-progress"),shape=RoundedCornerShape(18.dp),color=Lavender.copy(alpha=.14f)){
                Column(Modifier.padding(horizontal=14.dp,vertical=10.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                        Icon(CoolIcons.Sparkles,null,Modifier.size(16.dp),tint=Lavender)
                        val (done,total)=aiProgress
                        val progressLabel=if(total>0)" ($done/$total)" else ""
                        Text(v6Text("Menyaring notifikasi ambigu…$progressLabel","Filtering ambiguous notifications…$progressLabel"),Modifier.weight(1f),fontSize=12.sp,fontWeight=FontWeight.Medium)
                        TextButton({vm.ai.cancel();vm.ai.endActivity();aiBatchJob?.cancel()},contentPadding=PaddingValues(horizontal=8.dp,vertical=0.dp)){
                            Text(v6Text("Batal","Cancel"),fontSize=11.sp)
                        }
                    }
                    if(aiProgress.second>0){
                        LinearProgressIndicator(progress={(aiProgress.first.toFloat()/aiProgress.second).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth().height(3.dp))
                    } else {
                        LinearProgressIndicator(modifier=Modifier.fillMaxWidth().height(3.dp))
                    }
                }
            }
        } else if(aiInstalled&&!readTab&&visibleRows.any {it.category=="AUTO_CAPTURE"}){
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){
                TextButton({launchAiRefinement(forceRerun=true)}){
                    Icon(CoolIcons.Sparkles,null,Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(v6Text("Saring ulang dengan AI","Re-filter with AI"),fontSize=11.sp)
                }
            }
        }
        if(error.isNotBlank())ErrorText(error)
        LazyColumn(Modifier.weight(1f).fillMaxWidth().v6FooterFade().testTag("notification-list"),contentPadding=PaddingValues(bottom=48.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            if(visibleRows.isEmpty()&&(readTab||promoFiltered.isEmpty()))item{
                Caption(if(readTab)v6Text("Belum ada pemberitahuan yang selesai dalam 24 jam terakhir.","No completed notices in the last 24 hours.")
                    else v6Text("Tidak ada pemberitahuan yang perlu ditindaklanjuti.","No notices need your attention."))
            }
            items(visibleRows,key={it.id},contentType={it.category}){n->
                val c by remember(n.target){repo.dao.observeCandidate(n.target)}.collectAsState(null)
                val draft=c?.let {runCatching {repo.entry(it)}.getOrNull()}
                val meta=if(n.category=="AUTO_CAPTURE")aiMeta[n.target] else null
                Surface(onClick={active=n.id},modifier=Modifier.fillMaxWidth().testTag("notice-${n.id}"),shape=RoundedCornerShape(22.dp),color=if(n.completedAt>0)MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant){
                    Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                        Icon(if(n.category=="AUTO_CAPTURE")CoolIcons.Receipt else CoolIcons.Bell,null,Modifier.size(22.dp),tint=if(n.completedAt>0)MaterialTheme.colorScheme.onSurfaceVariant else Lavender)
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)){
                            Text(if(n.category=="AUTO_CAPTURE")captureState(n.state)else if(n.category=="CAPTURE_BLOCKED")v6Text("Isi notifikasi disembunyikan","Notification content hidden")else UiCopy.text(n.title),fontSize=13.sp,fontWeight=if(n.completedAt>0)FontWeight.Medium else FontWeight.SemiBold)
                            draft?.let {Text(it.merchant.ifBlank {v6Text("Merchant belum dikonfirmasi","Merchant unconfirmed")},fontSize=12.sp);Caption(visibleMoney(hidden,it.amount))}
                            Caption(Instant.ofEpochMilli(n.completedAt.takeIf {it>1}?:n.createdAt).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM · HH:mm").withLocale(UiCopy.locale)))
                            if(n.completedAt==0L){
                                Row(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically){
                                    Surface(shape=CircleShape,color=Lavender.copy(alpha=.14f)){Text(v6Text("Belum dibaca","Unread"),Modifier.padding(horizontal=8.dp,vertical=2.dp),fontSize=9.sp,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.primary)}
                                    if(meta?.aiVerdict=="TRANSACTION"){
                                        Surface(shape=CircleShape,color=Mint.copy(alpha=.16f)){Text(v6Text("AI Verified Draft · cek sebelum simpan","AI Verified Draft · check before saving"),Modifier.padding(horizontal=8.dp,vertical=2.dp),fontSize=9.sp,fontWeight=FontWeight.SemiBold,color=Mint)}
                                    }
                                }
                            }
                        }
                        if(n.completedAt==0L&&n.category !in setOf("AUTO_CAPTURE","BILL")){
                            IconButton({scope.launch {acknowledgeNotice(repo,context,n)}}){
                                Icon(CoolIcons.Close,v6Text("Tandai dibaca","Mark as read"),Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            if(!readTab&&promoFiltered.isNotEmpty()){
                item(key="promo-filtered-drawer"){
                    Surface(onClick={promoExpanded=!promoExpanded},modifier=Modifier.fillMaxWidth().testTag("promo-filtered-drawer"),shape=RoundedCornerShape(22.dp),color=MaterialTheme.colorScheme.surface){
                        Row(Modifier.padding(horizontal=16.dp,vertical=14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                            Icon(CoolIcons.Sparkles,null,Modifier.size(18.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(v6Text("Promo terfilter (${promoFiltered.size})","Filtered promos (${promoFiltered.size})"),Modifier.weight(1f),fontSize=13.sp,fontWeight=FontWeight.Medium)
                            Icon(if(promoExpanded)CoolIcons.ChevronDown else CoolIcons.ChevronRight,null,Modifier.size(18.dp))
                        }
                    }
                }
                if(promoExpanded){
                    items(promoFiltered,key={"promo-${it.id}"}){promo->
                        val promoDraft=remember(promo.id,promo.payload){runCatching {repo.entry(promo)}.getOrNull()}
                        val promoMeta=aiMeta[promo.id]
                        Surface(onClick={active="capture:${promo.id}"},modifier=Modifier.fillMaxWidth().testTag("promo-${promo.id}"),shape=RoundedCornerShape(20.dp),color=MaterialTheme.colorScheme.surface){
                            Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                    Text(promoDraft?.merchant?.ifBlank {v6Text("Promo / non-transaksi","Promo / non-transaction")}?:v6Text("Promo / non-transaksi","Promo / non-transaction"),Modifier.weight(1f),fontSize=13.sp,fontWeight=FontWeight.Medium)
                                    promoDraft?.let {Caption(visibleMoney(hidden,it.amount))}
                                }
                                val reasonText=promoMeta?.aiReason?.ifBlank {promo.reason}?:promo.reason
                                if(reasonText.isNotBlank())Caption(reasonText)
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){
                                    TextButton({scope.launch {
                                        withContext(Dispatchers.IO){
                                            val prev=promoMeta?.previousState?:"NEEDS_REVIEW"
                                            repo.restoreAiFilteredPromo(promo.id,prev)
                                            CaptureAiMetaStore.markUserRestored(context,promo.id)
                                            aiMeta=CaptureAiMetaStore.all(context)
                                        }
                                    }}){Text(v6Text("Pulihkan","Restore"),fontSize=11.sp)}
                                    TextButton({scope.launch {repo.reject(promo.id);CaptureNotifications.cancel(context,promo.id)}}){Text(v6Text("Hapus","Dismiss"),fontSize=11.sp)}
                                }
                            }
                        }
                    }
                }
            }
            if(visibleRows.size>=limit)item{TextButton({limit+=50}){Text(v6Text("Muat lainnya","Load more"))}}
        }
    }
    if(active.isNotBlank()) {
        var notice by remember(active){mutableStateOf<AppNotice?>(null)};var loaded by remember(active){mutableStateOf(false)}
        LaunchedEffect(active){try {notice=repo.dao.notice(active);loaded=true}catch(e:kotlinx.coroutines.CancellationException){throw e}catch(e:Exception){error=v6Text("Notifikasi belum dapat dibuka. Coba lagi.","Could not open notification. Try again.");active=""}}
        if(loaded)when(val n=notice){
            null->if(active.startsWith("capture:"))CaptureReviewDestination(vm,active.removePrefix("capture:")){active=""} else Form(v6Text("Notifikasi tidak tersedia","Notification unavailable"),{active=""}){Caption(v6Text("Catatan telah dihapus atau tidak lagi tersedia.","This record was removed or is no longer available."))}
            else->when(n.category){
                "CAPTURE_BLOCKED"->Form(v6Text("Isi notifikasi disembunyikan","Notification content hidden"),{active=""}){Caption(v6Text("Android menyembunyikan isi notifikasi aplikasi sumber. Tidak ada nominal yang ditebak atau transaksi yang dibuat. Periksa transaksi di aplikasi sumber dan catat manual.","Android concealed the source notification. No amount was guessed and no transaction was created. Check the source app and record manually."));SaveButton(v6Text("Pengaturan deteksi","Capture settings")){scope.launch {acknowledgeNotice(repo,context,n);active="";navigate("Auto Capture")}};TextButton({scope.launch {acknowledgeNotice(repo,context,n);active=""}}){Text(v6Text("Tandai dibaca","Mark as read"))}}
                "AUTO_CAPTURE"->CaptureReviewDestination(vm,n.target){active=""}
                "BILL"->{var bill by remember(n.target){mutableStateOf<Bill?>(null)};var billLoaded by remember(n.target){mutableStateOf(false)};LaunchedEffect(n.target){bill=vm.db.ledger().bill(n.target);billLoaded=true};if(billLoaded){if(bill!=null)V6BillDetail(vm,bill!!){active=""}else Form(v6Text("Pengingat selesai","Reminder resolved"),{active=""}){Caption(v6Text("Tagihan tidak lagi tersedia.","This bill is no longer available."))}}}
                else->Form(UiCopy.text(n.title),{active=""}){Text(UiCopy.text(n.message));SaveButton(v6Text("Buka transaksi","Open transactions")){scope.launch {acknowledgeNotice(repo,context,n);active="";navigate("Transactions")}};TextButton({scope.launch {acknowledgeNotice(repo,context,n);active=""}}){Text(v6Text("Tandai dibaca","Mark as read"))}}
            }
        }
    }
}
private suspend fun acknowledgeNotice(repo:CaptureRepository,context:android.content.Context,notice:AppNotice){
    if(repo.dao.acknowledge(notice.id,System.currentTimeMillis())==0)return
    val manager=context.getSystemService(android.app.NotificationManager::class.java)
    if(notice.category=="CAPTURE_BLOCKED")manager.cancel(notice.id,0)
    else if(notice.category=="SYSTEM")manager.cancel(102)
}

fun captureState(state:String)=when(state){"SAVED"->v6Text("Transaksi tersimpan","Transaction saved");"REJECTED"->v6Text("Deteksi ditolak","Detection rejected");"AI_FILTERED_PROMO"->v6Text("Promo terfilter AI","Filtered by AI as promo");"CONFLICT"->v6Text("Bukti tidak cocok","Conflicting evidence");"SUPERSEDED"->v6Text("Deteksi digabung","Detection merged");else->v6Text("Transaksi perlu direview","Transaction needs review")}
@Composable fun CaptureReviewDestination(vm:LedgerViewModel,id:String,dismiss:()->Unit){
    val repo=remember(vm){CaptureRepository(vm.db)};val scope=rememberCoroutineScope();val context=LocalContext.current
    var canonical by remember(id){mutableStateOf<CaptureCandidate?>(null)};var loaded by remember(id){mutableStateOf(false)}
    LaunchedEffect(id){canonical=repo.beginReview(id);loaded=true}
    val key=canonical?.id.orEmpty();val current by remember(key){repo.dao.observeCandidate(key)}.collectAsState(canonical)
    val evidence by remember(key){repo.dao.observeEvidence(key)}.collectAsState(emptyList())
    val c=current
    if(!loaded)return
    if(c==null){Form(v6Text("Deteksi tidak tersedia","Detection unavailable"),dismiss){Caption(v6Text("Tidak ada transaksi yang ditulis.","No transaction was written."))};return}
    if(c.redirect.isNotBlank()){key(c.redirect){CaptureReviewDestination(vm,c.redirect,dismiss)};return}
    if(c.state=="REJECTED"){Form(captureState(c.state),dismiss){Caption(v6Text("Deteksi ini ditolak. Saldo tidak berubah.","This detection was rejected. Balances were not changed."))};return}
    if(c.state=="AI_FILTERED_PROMO"){
        val promoMeta=remember(c.id){CaptureAiMetaStore.get(context,c.id)}
        val promoDraft=remember(c.id,c.payload){runCatching {repo.entry(c)}.getOrNull()}
        Form(captureState(c.state),dismiss){
            promoDraft?.let {
                Text(it.merchant.ifBlank {v6Text("Promo / non-transaksi","Promo / non-transaction")},fontSize=15.sp,fontWeight=FontWeight.SemiBold)
                Caption("${DisplayMoney.format(it.amount)} · ${it.date}")
            }
            Caption(promoMeta?.aiReason?.ifBlank {c.reason}?:c.reason.ifBlank {v6Text("Disaring Gemma sebagai promo atau notifikasi non-transaksi. Saldo tidak berubah.","Filtered by Gemma as promo or non-transaction notification. Balances were not changed.")})
            SaveButton(v6Text("Pulihkan ke inbox review","Restore to review inbox")){
                scope.launch {
                    withContext(Dispatchers.IO){
                        repo.restoreAiFilteredPromo(c.id,promoMeta?.previousState?:"NEEDS_REVIEW")
                        CaptureAiMetaStore.markUserRestored(context,c.id)
                    }
                    dismiss()
                }
            }
            TextButton({scope.launch {repo.reject(c.id);CaptureNotifications.cancel(context,c.id);dismiss()}},Modifier.fillMaxWidth()){
                Text(v6Text("Tolak permanen","Dismiss permanently"))
            }
        }
        return
    }
    if(c.entryId.isNotBlank()){
        val entry by vm.entries.collectAsState();val saved=entry.firstOrNull {it.id==c.entryId}
        var editing by remember(c.id){mutableStateOf(false)}
        if(saved!=null){V6TransactionDetail(vm,saved,{editing=true},dismiss);if(editing)TransactionDialog(vm,saved,{editing=false},onSaved={scope.launch{CaptureNotifications.publish(context,c.id)}})}
        else Form(v6Text("Transaksi sudah diselesaikan","Transaction resolved"),dismiss){Caption(v6Text("Catatan telah berubah atau dihapus; deteksi ini tidak akan disimpan ulang.","The record changed or was deleted; this detection will not be saved again."))}
        return
    }
    val initial=remember(c.id){repo.entry(c)}
    val aiMeta=remember(c.id){CaptureAiMetaStore.get(context,c.id)}
    key(c.id){TransactionDialog(vm,initial,dismiss,onSaved={scope.launch {CaptureNotifications.publish(context,c.id)}},reviewRequestId="capture:${c.id}",expectedOriginal=null,captureId=c.id,captureCurrency=c.currency,captureComplete=c.reviewedComplete||evidence.isNotEmpty()&&evidence.all {it.status=="SUCCESS"},captureMetadata={
        V6PreferenceGroup(v6Text("Sumber deteksi","Detection sources")){
            evidence.forEach {e->Caption("${CaptureSources.label(e.source)} · ${e.status} · ${e.currency} ${java.math.BigDecimal.valueOf(e.amount,2).toPlainString()} · ${if(e.reference.isBlank())v6Text("Tanpa referensi","No reference")else "…"+e.reference.takeLast(8)}")}
            if(aiMeta?.aiVerdict=="TRANSACTION")Caption(v6Text("Saran Gemma · cek sebelum simpan","Gemma suggestion · check before saving"))
            if(c.reason.isNotBlank())Caption(UiCopy.text(c.reason))
            Caption(v6Text("Periksa jenis, nominal, rekening dan waktu. Aplikasi sumber bukan bukti identitas rekening.","Check type, amount, account and time. A source app does not establish account identity."))
        }
        if(c.state=="CONFLICT")CaptureConflictActions(vm,c,dismiss)
        val matching by vm.entries.collectAsState()
        matching.filter {it.amount==initial.amount&&it.type==initial.type&&it.account==initial.account&&it.date==initial.date}.take(3).forEach {entry->TextButton({scope.launch {repo.linkExisting(c.id,entry.id);CaptureNotifications.cancel(context,c.id)}}){Text(v6Text("Sudah dicatat: ${entry.merchant}","Already recorded: ${entry.merchant}"))}}
    })}
}
@Composable private fun CaptureConflictActions(vm:LedgerViewModel,c:CaptureCandidate,dismiss:()->Unit){
    val context=LocalContext.current;val repo=remember(vm){CaptureRepository(vm.db)};val scope=rememberCoroutineScope();var options by remember(c.id){mutableStateOf(emptyList<CaptureCandidate>())};var error by remember{mutableStateOf("")}
    LaunchedEffect(c.id){options=repo.dao.recent(c.createdAt-24*60*60*1000L).filter {it.id!=c.id&&it.redirect.isBlank()&&it.state!="REJECTED"&&repo.entry(it).amount==repo.entry(c).amount}}
    Caption(v6Text("Pertahankan sebagai transaksi terpisah setelah kamu memeriksa bukti, atau gabungkan dengan kandidat yang kamu pastikan sama.","Keep as a separate transaction after checking evidence, or merge into a candidate you verify is the same event."))
    options.take(8).forEach {target->OutlinedButton({scope.launch {runCatching {repo.merge(c.id,target.id);CaptureNotifications.cancel(context,c.id);CaptureNotifications.publish(context,target.id);dismiss()}.onFailure {error=v6Text("Kandidat belum bisa digabung.","Could not merge these candidates.")}}}){Text(v6Text("Gabung: ${repo.entry(target).merchant}","Merge: ${repo.entry(target).merchant}"))}}
    if(error.isNotBlank())ErrorText(error)
}
@Composable fun AutoCaptureSettings(vm:LedgerViewModel){
    val context=LocalContext.current;val scope=rememberCoroutineScope();val repo=remember(vm){CaptureRepository(vm.db)}
    val accounts by vm.accounts.collectAsState();val bindings by repo.dao.bindings().collectAsState(emptyList())
    var revision by remember {mutableIntStateOf(0)}
    DisposableEffect(vm.prefs){val l=android.content.SharedPreferences.OnSharedPreferenceChangeListener{_,_->revision++};vm.prefs.registerOnSharedPreferenceChangeListener(l);onDispose{vm.prefs.unregisterOnSharedPreferenceChangeListener(l)}}
    val lifecycle=androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycle){val l=androidx.lifecycle.LifecycleEventObserver{_,e->if(e==androidx.lifecycle.Lifecycle.Event.ON_RESUME)revision++};lifecycle.lifecycle.addObserver(l);onDispose{lifecycle.lifecycle.removeObserver(l)}}
    val enabled=remember(revision){CaptureSources.enabled(context)};val granted=remember(revision){CaptureSources.granted(context)}
    var consent by remember {mutableStateOf(false)};var smart by remember {mutableStateOf(false)}
    val installed=remember(revision){CaptureSources.installed(context)}
    val outgoing=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){revision++;CaptureRecovery.enqueue(context)}
    var showDiagnostics by remember {mutableStateOf(false)}
    PageTitle(v6Text("Deteksi otomatis & notifikasi","Auto Capture & notifications"),"")
    V6PreferenceGroup(v6Text("Deteksi transaksi · Hybrid 2-Tahap","Transaction detection · 2-Tier Hybrid")){
        Toggle("Auto Capture",v6Text("Tahap 1 filter promo & OTP instan di background (0 MB AI). Tahap 2 Gemma lokal hanya saat kamu membuka Notifikasi, lalu memori langsung dilepas.","Tier 1 instant promo & OTP filter in background (zero AI RAM). Tier 2 local Gemma runs only when you open Notifications, then releases memory immediately."),enabled){value->if(value)consent=true else {vm.prefs.edit().putBoolean("autoCapture",false).apply()}}
        val statusColor=if(!enabled)MaterialTheme.colorScheme.onSurfaceVariant else if(!granted)Coral else if(AutoCaptureService.connected)Mint else Lavender
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
            Box(Modifier.size(7.dp).background(statusColor,CircleShape))
            Caption(if(!enabled)v6Text("Dijeda","Paused")else if(!granted)v6Text("Izin akses notifikasi diperlukan","Notification access required")else if(AutoCaptureService.connected)v6Text("Aktif · menunggu transaksi","Active · waiting for transactions")else v6Text("Menunggu koneksi listener · periksa pembatasan Android","Waiting for listener · check Android restrictions"))
        }
        V6PreferenceAction(v6Text("Buka akses notifikasi Android","Open Android notification access")){CaptureSources.requestAccess(context)}
        TextButton({revision++;if(enabled&&granted){CaptureRecovery.rebind(context,explicit=true);CaptureRecovery.enqueue(context)}}){Text(v6Text("Periksa koneksi","Check connection"))}
        val mode=remember(revision){vm.prefs.getString("captureMode","Manual Review").orEmpty()}
        Choice(v6Text("Mode pencatatan","Capture mode"),mode,listOf("Manual Review","Smart Auto")){if(it=="Smart Auto")smart=true else vm.prefs.edit().putString("captureMode",it).apply()}
        Caption(v6Text("Manual Review adalah default. Saran AI lokal selalu menunggu konfirmasimu sebelum masuk ke buku kas. Smart Auto hanya untuk pola yang sudah disetujui (maks. Rp1 juta).","Manual Review is the default. Local AI suggestions always wait for your confirmation before entering the ledger. Smart Auto applies only to confirmed patterns (max Rp1 million)."))
    }
    V6PreferenceGroup(v6Text("Aplikasi terpantau","Monitored apps"),v6Text("Rekening ditentukan oleh pemetaanmu; semua deteksi masuk ke inbox untuk review.","Accounts come from your mapping; all detections enter your inbox for review.")){
        if(installed.isEmpty())Caption(v6Text("Tidak ada aplikasi sumber terpasang yang terdeteksi. GoPay, Gojek, Jago, BCA, blu by BCA, Mandiri, BNI, BRImo, SeaBank, Jenius, DANA, OVO dan ShopeePay menjadi target deteksi.","No installed source apps found. Detection targets include GoPay, Gojek, Jago, BCA, blu by BCA, Mandiri, BNI, BRImo, SeaBank, Jenius, DANA, OVO and ShopeePay."))
        installed.forEach {(source,label)->
            val binding=bindings.firstOrNull {it.source==source};val selected=remember(revision){source in vm.prefs.getStringSet("captureSources",emptySet()).orEmpty()}
            var advancedOpen by remember(source) {mutableStateOf(false)}
            Toggle(label,source,selected){on->scope.launch {repo.dao.put((binding?:CaptureBinding(source,"",enabled=on)).copy(enabled=on));val set=vm.prefs.getStringSet("captureSources",emptySet()).orEmpty().toMutableSet();if(on)set.add(source)else set.remove(source);vm.prefs.edit().putStringSet("captureSources",set).apply()}}
            if(selected){
                fun bind(value:CaptureBinding){scope.launch {repo.dao.clearRules();repo.dao.put(value)}}
                val current=binding?:CaptureBinding(source,"")
                Choice(v6Text("Rekening sumber","Funding account"),accounts.firstOrNull {it.id==current.account}?.name?:v6Text("Belum dikonfirmasi","Unconfirmed"),listOf(v6Text("Belum dikonfirmasi","Unconfirmed"))+accounts.map {it.name}){n->bind(current.copy(account=accounts.firstOrNull {it.name==n}?.id.orEmpty()))}
                Choice(v6Text("Tujuan top-up / transfer","Top-up / transfer destination"),accounts.firstOrNull {it.id==current.destination}?.name?:"—",listOf("—")+accounts.map {it.name}){n->bind(current.copy(destination=accounts.firstOrNull {it.name==n}?.id.orEmpty()))}
                TextButton({advancedOpen=!advancedOpen}){Text(v6Text(if(advancedOpen)"Sembunyikan opsi lanjutan" else "Opsi pencocokan lanjutan",if(advancedOpen)"Hide advanced matching" else "Advanced matching options"),fontSize=11.sp)}
                if(advancedOpen){
                    var accountHint by remember(current.source,current.accountHint){mutableStateOf(current.accountHint)}
                    Field(v6Text("Petunjuk rekening dalam notifikasi","Account hint in notification"),accountHint,{accountHint=it;bind(current.copy(accountHint=it.trim().take(100)))})
                    var namespace by remember(current.source,current.referenceScope){mutableStateOf(current.referenceScope)}
                    Field(v6Text("Namespace referensi bersama","Shared reference namespace"),namespace,{namespace=it;bind(current.copy(referenceScope=it.trim().take(80)))})
                    Caption(v6Text("Isi petunjuk rekening untuk Smart Auto, dan samakan namespace hanya bila dua penyedia memakai ID transaksi yang sama.","Set an account hint for Smart Auto, and share a namespace only when two providers use the same transaction ID."))
                }
            }
        }
    }
    V6PreferenceGroup(v6Text("Notifikasi & diagnostik","Notifications & diagnostics")){
        val notify=remember(revision){vm.prefs.getBoolean("captureSystemNotifications",true)}
        Toggle(v6Text("Pemberitahuan deteksi","Detection notifications"),v6Text("Inbox tetap bekerja walau izin Android ditolak.","The inbox works even when Android notification permission is denied."),notify){vm.prefs.edit().putBoolean("captureSystemNotifications",it).apply()}
        V6PreferenceAction(v6Text("Izinkan notifikasi Android","Allow Android notifications")){if(Build.VERSION.SDK_INT>=33)outgoing.launch(Manifest.permission.POST_NOTIFICATIONS)else context.startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,context.packageName))}
        Choice(v6Text("Isi pemberitahuan","Notification contents"),remember(revision){vm.prefs.getString("capturePrivacy","Generic").orEmpty()},listOf("Generic","Amount & merchant","Full")){vm.prefs.edit().putString("capturePrivacy",it).apply()}
        Toggle(v6Text("Beri tahu setelah tersimpan","Notify after saving"),"",remember(revision){vm.prefs.getBoolean("captureSavedNotifications",true)}){vm.prefs.edit().putBoolean("captureSavedNotifications",it).apply()}
        HorizontalDivider(color=MaterialTheme.colorScheme.outline)
        TextButton({showDiagnostics=!showDiagnostics},Modifier.fillMaxWidth()){Text(v6Text(if(showDiagnostics)"Sembunyikan info latar belakang & data" else "Info latar belakang, diagnostik & pemulihan",if(showDiagnostics)"Hide background & data info" else "Background info, diagnostics & recovery"),fontSize=12.sp)}
        if(showDiagnostics){
            val restricted=remember(revision){context.getSystemService(android.app.ActivityManager::class.java).isBackgroundRestricted}
            val exempt=remember(revision){context.getSystemService(android.os.PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)}
            Caption(if(restricted)v6Text("Android membatasi aktivitas background aplikasi ini.","Android restricts this app’s background activity.")else v6Text("Aktivitas background diizinkan oleh Android.","Android allows background activity."))
            Caption(if(exempt)v6Text("Optimasi baterai dikecualikan oleh pengguna.","Battery optimization was excluded by the user.")else v6Text("Optimasi baterai aktif. Tidak ada polling atau service permanen.","Battery optimization is active. Detection uses no polling or permanent foreground service."))
            val callback=remember(revision){vm.prefs.getLong("captureLastCallbackAt",0)}
            val lastSource=remember(revision){vm.prefs.getString("captureLastSource","").orEmpty()}
            if(callback>0)Caption((if(lastSource.isNotBlank())"$lastSource · " else "")+v6Text("Notifikasi sumber terakhir: ","Last source callback: ")+Instant.ofEpochMilli(callback).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM · HH:mm:ss")))
            val outcome=remember(revision){vm.prefs.getString("captureOutcome","").orEmpty()}
            if(outcome.isNotBlank())Caption(v6Text("Hasil: ","Result: ")+UiCopy.text(outcome))
            val last=remember(revision){vm.prefs.getLong("captureLastEventAt",0)}
            if(last>0)Caption(v6Text("Deteksi terakhir: ","Last detection: ")+Instant.ofEpochMilli(last).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM · HH:mm")))
            V6PreferenceAction(v6Text("Pengaturan aplikasi Android","Android app settings")){context.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:${context.packageName}")))}
            V6PreferenceAction(v6Text("Lupakan pola Smart Auto","Forget Smart Auto patterns"),destructive=true){scope.launch {repo.dao.clearRules()}}
            if(remember(revision){vm.prefs.getLong("captureContentHiddenAt",0)}>0)Caption(v6Text("Android pernah menyembunyikan isi notifikasi sensitif. Catat transaksi tersebut secara manual.","Android concealed sensitive notification content. Record that transaction manually."))
            val failure=remember(revision){vm.prefs.getString("captureError","").orEmpty()};if(failure.isNotBlank()){Caption(v6Text("Pemrosesan perlu diperiksa. Kandidat tersimpan tetap tersedia untuk review.","Processing needs attention. Persisted candidates remain available for review."));TextButton({vm.prefs.edit().remove("captureError").apply()}){Text(v6Text("Tutup pemberitahuan","Dismiss notice"))}}
        }
    }
    if(consent)AlertDialog(onDismissRequest={consent=false},title={Text(v6Text("Akses notifikasi","Notification access"))},text={Text(v6Text("Android memberikan akses luas ke notifikasi. arq. hanya memproses aplikasi yang kamu pilih, menolak OTP/password, dan menyimpan bukti minimum secara lokal. Saldo belum berubah sebelum review kecuali pola Smart Auto yang kamu setujui.","Android grants broad notification access. arq. only processes selected apps, rejects OTP/password content and stores minimal evidence locally. Balances change only after review or your approved Smart Auto rules."))},confirmButton={TextButton({consent=false;vm.prefs.edit().putBoolean("autoCapture",true).apply();CaptureSources.requestAccess(context)}){Text(v6Text("Lanjutkan","Continue"))}},dismissButton={TextButton({consent=false}){Text(v6Text("Batal","Cancel"))}})
    if(smart)AlertDialog(onDismissRequest={smart=false},title={Text("Smart Auto")},text={Text(v6Text("Izinkan penyimpanan otomatis hanya untuk pola yang kamu konfirmasi lewat review. Rekening, nominal, status sukses dan referensi harus jelas. Semua kasus lain tetap direview.","Allow automatic saves only for patterns confirmed through review. Account, amount, success status and reference must be clear. Everything else stays in review."))},confirmButton={TextButton({smart=false;vm.prefs.edit().putString("captureMode","Smart Auto").apply()}){Text(v6Text("Aktifkan","Enable"))}},dismissButton={TextButton({smart=false}){Text(v6Text("Batal","Cancel"))}})
}
