package com.ledgerai.personal

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.biometric.BiometricManager
import androidx.room.withTransaction
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable fun Toggle(title:String,subtitle:String,value:Boolean,set:(Boolean)->Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min=56.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).toggleable(value=value,role=Role.Switch,onValueChange=set).padding(horizontal=2.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){Text(UiCopy.text(title),fontSize=14.sp,lineHeight=20.sp,fontWeight=FontWeight.Medium);if(subtitle.isNotBlank())Text(UiCopy.text(subtitle),fontSize=11.sp,lineHeight=16.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
        Switch(value,null,colors=SwitchDefaults.colors(checkedThumbColor=androidx.compose.ui.graphics.Color(0xFF191A18),checkedTrackColor=Lavender,uncheckedThumbColor=MaterialTheme.colorScheme.onSurfaceVariant,uncheckedTrackColor=MaterialTheme.colorScheme.surfaceVariant))
    }
}
@Composable fun SettingsScreen(vm:LedgerViewModel,section:String="Settings") {
    val context=LocalContext.current;val scope=rememberCoroutineScope()
    val envelope by vm.envelope.collectAsState();val lock by vm.locked.collectAsState()
    var password by remember {mutableStateOf("")};var repeated by remember {mutableStateOf("")}
    var payload by remember {mutableStateOf<ByteArray?>(null)};var restoreDraft by remember {mutableStateOf<Snapshot?>(null)}
    var erase by remember {mutableStateOf(false)};var budgetDraft by remember {mutableStateOf<Boolean?>(null)}
    var busy by remember {mutableStateOf(false)};var status by remember {mutableStateOf("")}
    var reminders by remember {mutableStateOf(vm.prefs.getBoolean("reminders",false))}
    var calSync by remember {mutableStateOf(AndroidCalendarSync.isEnabled(context))}
    var calDetails by remember {mutableStateOf(AndroidCalendarSync.showDetails(context))}
    var calPerm by remember {mutableStateOf(AndroidCalendarSync.hasPermission(context))}
    val bills by vm.bills.collectAsState()
    val accountsList by vm.accounts.collectAsState()
    val calendarPermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){grants->
        val ok=grants[Manifest.permission.READ_CALENDAR]==true && grants[Manifest.permission.WRITE_CALENDAR]==true
        calPerm=ok
        if(ok){
            calSync=true
            vm.prefs.edit().putBoolean(AndroidCalendarSync.PREF_ENABLED,true).apply()
            scope.launch {
                val res=AndroidCalendarSync.syncNow(context,bills,calDetails,UiCopy.language)
                status=if(res.ok)v6Text("${res.syncedCount} jadwal disinkronkan ke kalender \"arq.\"","${res.syncedCount} events synced to \"arq.\" calendar")else res.message
            }
        } else {
            calSync=false
            vm.prefs.edit().putBoolean(AndroidCalendarSync.PREF_ENABLED,false).apply()
            status=v6Text("Izinkan akses kalender di pengaturan Android.","Allow calendar access in Android settings.")
        }
    }
    fun write(uri:android.net.Uri?){if(uri!=null)scope.launch {
        try {withContext(Dispatchers.IO){context.contentResolver.openOutputStream(uri)?.use {it.write(payload?:error("No export data"))}?:error("Cannot write this file")};status=v6Text("Ekspor tersimpan","Export saved")}
        catch(e:Exception){status=v6Text("Ekspor belum tersimpan. Pilih lokasi lain.","Export could not be saved. Choose another location.")}finally{payload=null}
    }}
    val backupFile=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){write(it)}
    val csvFile=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")){write(it)}
    val calendarFile=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/calendar")){write(it)}
    val openBackup=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)scope.launch {
        busy=true;try {restoreDraft=withContext(Dispatchers.IO){val data=context.contentResolver.openInputStream(uri)?.use {it.readLimited(20_000_000)}?:error("Cannot open file");Backup.decrypt(data,password)}}catch(e:Exception){status=e.message?:v6Text("Backup belum bisa dibaca","Could not read backup")}finally{busy=false}
    }}
    val notificationPermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->
        reminders=granted;vm.prefs.edit().putBoolean("reminders",granted).putLong("remindersEnabledAt",System.currentTimeMillis()).apply();ReminderScheduler.sync(context)
        if(granted)ReminderScheduler.checkNow(context)else status=v6Text("Izinkan notifikasi melalui pengaturan Android.","Allow notifications in Android settings.")
    }
    PageTitle(if(V6Preferences.contains(section)&&section!="Settings")V6Preferences.page(section).title else v6Text("Pengaturan","Settings"),"")
    when(section){
        "Profile"->{
            val name by vm.profileName.collectAsState();var draft by remember(name){mutableStateOf(name)}
            val initials=draft.trim().split(Regex("\\s+")).filter {it.isNotBlank()}.take(2).joinToString(""){it.first().uppercase()}.ifBlank {"A"}
            val hour=java.time.LocalTime.now().hour
            val greeting=v6Text(if(hour<12)"Selamat pagi"else if(hour<18)"Selamat siang"else"Selamat malam",if(hour<12)"Good morning"else if(hour<18)"Good afternoon"else"Good evening")
            V6PreferenceGroup(v6Text("Pratinjau identitas","Identity preview")){
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
                    Box(Modifier.size(52.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Lavender.copy(alpha=.18f)),contentAlignment=Alignment.Center){
                        Text(initials,fontSize=18.sp,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary)
                    }
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                        Text(if(draft.isBlank())"$greeting." else "$greeting, ${draft.trim()}.",fontSize=16.sp,fontWeight=FontWeight.SemiBold)
                        Text(v6Text("Profil lokal · terenkripsi di perangkat","Local profile · encrypted on device"),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            V6PreferenceGroup(v6Text("Nama panggilan","Display name"),v6Text("Digunakan di sapaan Wallet dan ringkasan personal.","Used in Wallet greetings and personal summaries.")){
                Field(R.string.ui_your_name_82075c47,draft,{draft=it})
                V6PreferenceAction(v6Text("Simpan nama","Save name")){vm.profileName(draft);status=v6Text("Nama profil diperbarui.","Profile name updated.")}
            }
            V6PreferenceGroup(v6Text("Ringkasan akun","Account summary")){
                V6PreferenceInfo(v6Text("Mata uang utama","Primary currency"),"IDR (Rupiah)")
                HorizontalDivider(color=MaterialTheme.colorScheme.outline)
                V6PreferenceInfo(v6Text("Rekening tercatat","Tracked accounts"),accountsList.size.toString())
                HorizontalDivider(color=MaterialTheme.colorScheme.outline)
                V6Link(v6Text("Bahasa & tampilan","Language & appearance"),CoolIcons.Sun,if(UiCopy.language=="en")"English" else "Bahasa Indonesia"){vm.requestedPage.value="Appearance"}
            }
        }
        "Budget method"->V6PreferenceGroup(v6Text("Metode alokasi","Allocation method"),v6Text("Riwayat transaksi tetap tersimpan saat metode diganti.","Changing the method keeps your transaction history.")){
            Choice(v6Text("Metode aktif","Current method"),if(envelope)v6Text("Anggaran amplop","Envelope budgeting")else v6Text("Batas kategori","Category limits"),listOf(v6Text("Batas kategori","Category limits"),v6Text("Anggaran amplop","Envelope budgeting"))){budgetDraft=it==v6Text("Anggaran amplop","Envelope budgeting")}
            Caption(if(envelope)v6Text("Alokasikan hanya uang yang sudah tersedia.","Allocate only money you already have.")else v6Text("Tetapkan batas pengeluaran tiap kategori.","Set a spending limit for each category."))
        }
        "Privacy"->{
            V6PreferenceGroup(v6Text("Keamanan","Security")){
                Toggle(v6Text("Kunci aplikasi","App lock"),v6Text("Biometrik atau PIN · terkunci setelah 1 menit ditinggal","Biometric or PIN · locks after 1 minute away"),lock){enabled->
                    val available=BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)==BiometricManager.BIOMETRIC_SUCCESS
                    if(enabled&&!available)status=v6Text("Atur kunci layar di Android terlebih dahulu.","Set up an Android screen lock first.")else vm.setting("lock",enabled)
                }
            }
            V6PreferenceGroup(v6Text("Data lokal","Local data"),v6Text("Database terenkripsi. Foto kamera bersifat sementara; gambar galeri tetap di galeri.","The database is encrypted. Camera captures are temporary; gallery images stay in your gallery.")){
                V6Link(v6Text("Backup & ekspor","Backup & export"),CoolIcons.Shield){vm.requestedPage.value="Backup"}
                HorizontalDivider(color=MaterialTheme.colorScheme.outline)
                V6Link(v6Text("Hapus data lokal","Erase local data"),CoolIcons.Trash){erase=true}
            }
        }
        "Reminders"->{
            V6PreferenceGroup(v6Text("Notifikasi pengingat","Reminder notifications")){
                Toggle(v6Text("Pengingat tagihan","Bill reminders"),v6Text("Sehari sebelum dan saat jatuh tempo","The day before and on the due date"),reminders){enabled->
                    if(enabled&&Build.VERSION.SDK_INT>=33&&androidx.core.content.ContextCompat.checkSelfPermission(context,Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else {reminders=enabled;vm.prefs.edit().putBoolean("reminders",enabled).putLong("remindersEnabledAt",System.currentTimeMillis()).apply();ReminderScheduler.sync(context);if(enabled)ReminderScheduler.checkNow(context)}
                }
            }
            V6PreferenceGroup(v6Text("Kalender bawaan HP","Built-in phone calendar"),v6Text("Sinkronisasi satu arah ke kalender khusus \"arq.\". Secara default judul tidak menampilkan nominal.","One-way sync to a dedicated \"arq.\" calendar. Titles omit amounts by default for privacy.")){
                Toggle(v6Text("Sinkronkan ke kalender HP","Sync to phone calendar"),v6Text("Otomatis perbarui jadwal tagihan aktif","Automatically keep active bills in sync"),calSync&&calPerm){enabled->
                    if(enabled){
                        if(AndroidCalendarSync.hasPermission(context)){
                            calPerm=true;calSync=true
                            vm.prefs.edit().putBoolean(AndroidCalendarSync.PREF_ENABLED,true).apply()
                            scope.launch {
                                val res=AndroidCalendarSync.syncNow(context,bills,calDetails,UiCopy.language)
                                status=if(res.ok)v6Text("${res.syncedCount} jadwal disinkronkan","${res.syncedCount} events synced")else res.message
                            }
                        } else {
                            calendarPermission.launch(arrayOf(Manifest.permission.READ_CALENDAR,Manifest.permission.WRITE_CALENDAR))
                        }
                    } else {
                        calSync=false
                        vm.prefs.edit().putBoolean(AndroidCalendarSync.PREF_ENABLED,false).apply()
                        scope.launch { AndroidCalendarSync.clearSyncedEvents(context); status=v6Text("Sinkronisasi kalender dimatikan.","Calendar sync turned off.") }
                    }
                }
                HorizontalDivider(color=MaterialTheme.colorScheme.outline)
                Toggle(v6Text("Tampilkan nama & nominal","Show name & amount"),v6Text("Nonaktif = judul generik aman privasi","Off = privacy-safe generic title"),calDetails){show->
                    calDetails=show
                    vm.prefs.edit().putBoolean(AndroidCalendarSync.PREF_SHOW_DETAILS,show).apply()
                    if(calSync&&calPerm)scope.launch { AndroidCalendarSync.syncNow(context,bills,show,UiCopy.language) }
                }
                if(calSync&&calPerm){
                    HorizontalDivider(color=MaterialTheme.colorScheme.outline)
                    V6PreferenceAction(v6Text("Sinkronkan sekarang","Sync now")){scope.launch {
                        val res=AndroidCalendarSync.syncNow(context,bills,calDetails,UiCopy.language)
                        status=if(res.ok)v6Text("${res.syncedCount} jadwal tersinkron","${res.syncedCount} events synced")else res.message
                    }}
                }
            }
            V6PreferenceGroup(v6Text("Jadwal & ekspor manual","Schedule & manual export")){
                Caption(v6Text("Pemeriksaan notifikasi berjalan setiap 6 jam, pukul 06.00–22.00.","Notification check-ins run every 6 hours between 06:00 and 22:00."))
                HorizontalDivider(color=MaterialTheme.colorScheme.outline)
                V6Link(v6Text("Ekspor file kalender · ICS","Export calendar file · ICS"),CoolIcons.Calendar){vm.requestedPage.value="Export"}
            }
        }
        "Backup create"->V6PreferenceGroup(description=v6Text("Simpan password dengan aman. Password diperlukan untuk restore.","Keep the password safe. You need it to restore this backup.")){
            V6PasswordField(v6Text("Password · minimal 10 karakter","Password · at least 10 characters"),password){password=it}
            V6PasswordField(v6Text("Ulangi password","Repeat password"),repeated){repeated=it}
            V6PreferenceAction(v6Text("Simpan backup terenkripsi","Save encrypted backup"),!busy){scope.launch {
                busy=true;try {require(password==repeated){v6Text("Password belum sama","Passwords do not match")};payload=withContext(Dispatchers.Default){Backup.encrypt(Backup.snapshot(vm),password)};backupFile.launch("arq-${LocalDate.now()}.ledger")}catch(e:Exception){status=e.message.orEmpty()}finally{busy=false}
            }}
        }
        "Backup restore"->V6PreferenceGroup(description=v6Text("Backup diperiksa terlebih dahulu. Penggantian data tetap membutuhkan konfirmasi.","The backup is verified first. Replacing records requires confirmation.")){
            V6PasswordField(v6Text("Password backup","Backup password"),password){password=it}
            V6PreferenceAction(v6Text("Pilih file backup","Choose backup file"),!busy){openBackup.launch(arrayOf("*/*"))}
        }
        "Export"->V6PreferenceGroup {
            V6Link(v6Text("Transaksi · CSV","Transactions · CSV"),CoolIcons.File,subtitle=v6Text("File tidak terenkripsi","Unencrypted file")){payload=Csv.export(vm).toByteArray(Charsets.UTF_8);csvFile.launch("arq-transactions-${LocalDate.now()}.csv")}
            HorizontalDivider(color=MaterialTheme.colorScheme.outline)
            V6Link(v6Text("Pengingat kalender · ICS","Calendar reminders · ICS"),CoolIcons.Calendar,subtitle=v6Text("Judul generik, tanpa nominal","Generic titles, no amounts")){payload=CalendarExport.ics(vm.bills.value).toByteArray(Charsets.UTF_8);calendarFile.launch("arq-payment-reminders.ics")}
        }
        "About"->V6PreferenceGroup(v6Text("Tentang aplikasi","About application")){
            V6PreferenceInfo(v6Text("Versi","Version"),"arq. v.${BuildConfig.VERSION_NAME}")
            HorizontalDivider(color=MaterialTheme.colorScheme.outline)
            Caption(v6Text("Asisten keuangan offline · IDR. Semua catatan dan model AI lokal berjalan privat di perangkat tanpa cloud.","Offline financial assistant · IDR. All ledger records and local AI run privately on your device without cloud sync."))
        }
    }
    if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
    if(status.isNotBlank())V6PreferenceGroup {Caption(status)}
    budgetDraft?.let {next->Form(v6Text("Ganti metode anggaran?","Change budgeting method?"),{budgetDraft=null}){
        Caption(v6Text("Transaksi dan alokasi kategori yang sudah ada tetap tersimpan.","Existing transactions and category allocations are kept."))
        V6PreferenceAction(v6Text("Ganti metode","Change method")){vm.setting("envelope",next);budgetDraft=null}
        TextButton({budgetDraft=null},Modifier.fillMaxWidth()){Text(UiCopy.text("Cancel"))}
    }}
    restoreDraft?.let {draft->Form(v6Text("Restore backup?","Restore backup?"),{restoreDraft=null}){
        Caption(v6Text("${draft.accounts.size} akun · ${draft.entries.size} transaksi. Restore mengganti catatan saat ini. Simpan backup dulu untuk mempertahankannya.","${draft.accounts.size} accounts · ${draft.entries.size} transactions. Restoring replaces current records. Save a backup first to keep them."))
        V6PreferenceAction(v6Text("Ganti & restore","Replace & restore"),destructive=true){vm.run {Backup.restore(vm,draft);status=v6Text("Backup berhasil direstore","Backup restored")};restoreDraft=null}
        TextButton({restoreDraft=null},Modifier.fillMaxWidth()){Text(UiCopy.text("Cancel"))}
    }}
    if(erase){var acknowledged by remember {mutableStateOf(false)}
        Form(v6Text("Hapus data lokal?","Erase local data?"),{erase=false}){
            Caption(UiCopy.key(R.string.ui_accounts_transactions_bills_budgets_and_goals_will_be_removed__b05e821e))
            Toggle(v6Text("Backup sudah disimpan","I have saved a backup"),"",acknowledged){acknowledged=it}
            V6PreferenceAction(v6Text("Hapus data lokal","Erase local data"),enabled=acknowledged,destructive=true){vm.erase();erase=false}
            TextButton({erase=false},Modifier.fillMaxWidth()){Text(UiCopy.text("Cancel"))}
        }
    }
}

@Composable fun ImportScreen(vm:LedgerViewModel,review:(Entry)->Unit,startCamera:Boolean=false) {
    val context=LocalContext.current;val scope=rememberCoroutineScope();val accounts by vm.accounts.collectAsState();val rules by vm.rules.collectAsState();var status by remember {mutableStateOf("")};var busy by remember {mutableStateOf(false)};var raw by remember {mutableStateOf("")};var csv by remember {mutableStateOf<List<List<String>>>(emptyList())};var importRows by remember {mutableStateOf<List<Entry>>(emptyList())};var selected by remember {mutableStateOf<Set<String>>(emptySet())}
    var amountCol by remember {mutableStateOf("")};var dateCol by remember {mutableStateOf("")};var merchantCol by remember {mutableStateOf("")};var typeCol by remember {mutableStateOf("(none)")};var accountName by remember {mutableStateOf(accounts.firstOrNull()?.name.orEmpty())};var previewPage by remember {mutableIntStateOf(0)}
    fun readImage(uri:android.net.Uri) {
        busy=true;status="Reading text on your device…"
        scope.launch {
            try {
                val image=withContext(Dispatchers.IO){InputImage.fromFilePath(context,uri)}
                val recognizer=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                recognizer.process(image).addOnSuccessListener {result->raw=result.text;status=if(raw.isBlank())"No readable text. Try a clearer image or enter manually." else "Text extracted. Review all amounts and details.";busy=false;recognizer.close()}.addOnFailureListener {status="Couldn't read this image. Try a clearer photo.";busy=false;recognizer.close()}
            }catch(e:Exception){status="Couldn't open this image.";busy=false}
        }
    }
    var cameraOpen by remember {mutableStateOf(startCamera)}
    if(cameraOpen) ReceiptCamera({cameraOpen=false}) {uri->cameraOpen=false;readImage(uri)}
    val imagePicker=rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()){uri->if(uri!=null)readImage(uri)}
    val csvPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)scope.launch {busy=true;try {csv=withContext(Dispatchers.IO){val b=context.contentResolver.openInputStream(uri)?.use {it.readLimited(5_000_000)}?:error("Cannot open file");Csv.parse(String(b,Charsets.UTF_8).removePrefix("\uFEFF"))};require(csv.size>1){"CSV needs a header and at least one row"};val headers=csv.first();amountCol=headers.firstOrNull {it.equals("amount",true)}?:headers.first();dateCol=headers.firstOrNull {it.equals("date",true)}?:headers.first();merchantCol=headers.firstOrNull {it.equals("merchant",true)||it.equals("description",true)}?:headers.first();typeCol=headers.firstOrNull {it.equals("type",true)}?:"(none)";status="Map your columns, then review. Amounts without a type use negative = expense, positive = income."}catch(e:Exception){status=e.message?:"Could not read CSV";csv=emptyList()}finally{busy=false}}}
    PageTitle(R.string.ui_a_faster_way_to_enter_53800b09,"Read locally. Review. Save.")
    Panel {TileIcon(ArqIcons.DocumentScanner);Text(UiCopy.key(R.string.ui_from_receipt_to_record_2e470d07),fontSize=22.sp,fontWeight=FontWeight.SemiBold);Caption(R.string.ui_choose_a_receipt_photo_or_banking_screenshot_bundled_ocr_works_4ea92468);SaveButton(R.string.ui_take_a_photo_9f572222){cameraOpen=true};SaveButton(R.string.ui_choose_receipt_or_screenshot_b839547e){imagePicker.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))};OutlinedButton({csvPicker.launch(arrayOf("text/*","application/csv","application/octet-stream"))},Modifier.fillMaxWidth()){Text(UiCopy.key(R.string.ui_import_a_csv_statement_0cac949f))}}
    if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(status.isNotBlank())Caption(status)
    if(raw.isNotBlank())Panel {Text(UiCopy.key(R.string.ui_extracted_text_review_required_16e02e22),fontWeight=FontWeight.SemiBold);Field(R.string.ui_recognized_text_c72bc9c8,raw,{raw=it},false);SaveButton(R.string.ui_review_transaction_details_59ff5f60){
        review(ReceiptParser.parse(raw,accounts.first().id,rules))
    };Caption(R.string.ui_no_confidence_percentage_is_invented_the_total_is_a_heuristic__455dbf33)}
    if(csv.isNotEmpty())Panel {Text(UiCopy.key(R.string.ui_map_csv_columns_ec0de244),fontWeight=FontWeight.SemiBold);Choice(R.string.ui_date_48d609ff,dateCol,csv.first()){dateCol=it};Choice(R.string.ui_amount_b132b75c,amountCol,csv.first()){amountCol=it};Choice(R.string.ui_merchant_277f45b0,merchantCol,csv.first()){merchantCol=it};Choice(R.string.ui_type_0150b119,typeCol,listOf("(none)")+csv.first()){typeCol=it};Choice(R.string.ui_account_9a4a5c23,accountName,accounts.map {it.name}){accountName=it};Caption(R.string.ui_use_yyyy_mm_dd_dates_and_review_transfer_destinations_separate_171a9fec);SaveButton(R.string.ui_preview_import_9e373ca0) {runCatching {
        val header=csv.first()
        val account=accounts.first {it.name==accountName}
        val candidates=csv.drop(1).map { row ->
            fun cell(name:String):String { return row.getOrElse(header.indexOf(name)){""}.trim().removePrefix("'") }
            val n=cell(amountCol)
            val type=if(typeCol=="(none)") {if(n.startsWith('-')) "Expense" else "Income"} else cell(typeCol).replaceFirstChar {it.uppercase()}
            require(type in listOf("Expense","Income")) {"Only Expense and Income can be imported here. Transfers and principal movements need manual review."}
            Entry(type=type,amount=Money.parse(n.removePrefix("-").removePrefix("+")),account=account.id,date=LocalDate.parse(cell(dateCol)).toString(),merchant=cell(merchantCol),category=if(type=="Income")"Other" else Finance.category(cell(merchantCol),rules),method="statement_import").also {Finance.validate(it,accounts)}
        }
        val accepted=mutableListOf<Entry>();var duplicates=0;candidates.forEach {e->if(vm.entries.value.any {Finance.duplicate(e,it)}||accepted.any {Finance.duplicate(e,it)})duplicates++ else accepted.add(e)};importRows=accepted;previewPage=0;selected=accepted.take(200).map {it.id}.toSet();status="${candidates.size} rows found · ${accepted.size} new · $duplicates possible duplicates excluded"
    }.onFailure {status="Import needs correction: ${it.message}"}}}
    if(importRows.isNotEmpty())Panel {
        val shown=importRows.drop(previewPage*200).take(200)
        Text(UiCopy.text("Confirm ${selected.size} transactions"),fontWeight=FontWeight.SemiBold)
        Caption("Review page ${previewPage+1} of ${(importRows.size+199)/200}; only reviewed pages can be selected.")
        Row {TextButton({selected=selected+shown.map {it.id}}){Text(UiCopy.key(R.string.ui_select_shown_9b683eb0))};TextButton({selected=selected-shown.map {it.id}.toSet()}){Text(UiCopy.key(R.string.ui_deselect_shown_f142908e))}}
        shown.forEach {e->Row(verticalAlignment=Alignment.CenterVertically){Checkbox(e.id in selected,{yes->selected=if(yes)selected+e.id else selected-e.id});Column(Modifier.weight(1f)){Text(e.merchant,fontSize=14.sp);Caption("${e.date} · ${e.type} · ${DisplayMoney.format(e.amount)}")}}}
        if(importRows.size>200)Row {TextButton({previewPage--},enabled=previewPage>0){Text(UiCopy.key(R.string.ui_previous_8abd1cfc))};TextButton({previewPage++},enabled=(previewPage+1)*200<importRows.size){Text(UiCopy.key(R.string.ui_next_bdef65ae))}}
        SaveButton(R.string.ui_import_selected_records_c3197b07){vm.run {vm.db.withTransaction {importRows.filter {it.id in selected}.forEach {Finance.validate(it,accounts);require(vm.entries.value.none {old->Finance.duplicate(it,old)}) {"Ledger changed: preview this import again"};vm.db.ledger().put(it)}};status="Imported ${selected.size} records";importRows=emptyList();csv=emptyList()}}
    }
}
