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

@Composable fun Toggle(title:String,subtitle:String,value:Boolean,set:(Boolean)->Unit) {Row(Modifier.fillMaxWidth().toggleable(value=value,role=Role.Switch,onValueChange=set),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(UiCopy.text(title),fontWeight=FontWeight.Medium);Caption(subtitle)};Switch(value,null)}}
@Composable fun SettingsScreen(vm:LedgerViewModel) {
    val context=LocalContext.current;val scope=rememberCoroutineScope();val appearance by vm.appearance.collectAsState();val hidden by vm.hidden.collectAsState();val envelope by vm.envelope.collectAsState();val lock by vm.locked.collectAsState()
    var password by remember {mutableStateOf("")};var payload by remember {mutableStateOf<ByteArray?>(null)};var pendingRestore by remember {mutableStateOf<Snapshot?>(null)};var confirmErase by remember {mutableStateOf(false)};var modeDialog by remember {mutableStateOf(false)};var busy by remember {mutableStateOf(false)};var status by remember {mutableStateOf("")};var reminders by remember {mutableStateOf(vm.prefs.getBoolean("reminders",false))}
    fun writeResult(uri:android.net.Uri?) {if(uri!=null)scope.launch {try {withContext(Dispatchers.IO){context.contentResolver.openOutputStream(uri)?.use {it.write(payload?:error("No export data"))}?:error("Cannot write this file")};status="Export saved"}catch(e:Exception){status="Could not save export"}finally{payload=null}}}
    val exportBackup=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){writeResult(it)}
    val exportCsv=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")){writeResult(it)}
    val exportIcs=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/calendar")){writeResult(it)}
    val restore=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)scope.launch {busy=true;try {pendingRestore=withContext(Dispatchers.IO){val data=context.contentResolver.openInputStream(uri)?.use {it.readLimited(20_000_000)}?:error("Cannot open file");Backup.decrypt(data,password)};status="Backup verified. Review before replacing your ledger."}catch(e:Exception){status=e.message?:"Could not read backup"}finally{busy=false}}}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->reminders=granted;vm.prefs.edit().putBoolean("reminders",granted).putLong("remindersEnabledAt",System.currentTimeMillis()).apply();ReminderScheduler.sync(context);if(granted)ReminderScheduler.checkNow(context) else status="Notifications are disabled in Android settings."}
    PageTitle("Make yourself at home","Appearance, privacy & data ownership")
    val profile by vm.profileName.collectAsState();var profileDraft by remember(profile){mutableStateOf(profile)}
    Panel {Text(UiCopy.text("Your profile"),fontWeight=FontWeight.SemiBold);Field("Your name",profileDraft,{profileDraft=it});TextButton({vm.profileName(profileDraft)}){Text(UiCopy.text("Save name"))}}
    Panel {Text(UiCopy.text("Appearance"),fontWeight=FontWeight.SemiBold);Choice("Appearance",appearance,listOf("System","Dark","Light")){vm.appearance(it)};Toggle("Hide overview balances","Mask balances on Home, Transactions and Accounts",hidden){vm.setting("hidden",it)}}
    Panel {Text(UiCopy.text("Language"),fontWeight=FontWeight.SemiBold);Choice("Language",if(UiCopy.language=="en")"English"else"Bahasa Indonesia",listOf("English","Bahasa Indonesia")){UiCopy.set(context,if(it=="English")"en"else"id");vm.aiOverviewText.clear()}}
    Panel {Text(UiCopy.text("Tampilan nominal"),fontWeight=FontWeight.SemiBold);Toggle("Tampilkan desimal nominal","Tampilkan dua angka desimal; perhitungan tetap presisi",DisplayMoney.decimals){DisplayMoney.decimals=it;vm.prefs.edit().putBoolean("moneyDecimals",it).apply()}}
    Panel {Text(UiCopy.text("Local AI"),fontWeight=FontWeight.SemiBold);TextButton({vm.requestedPage.value="Local AI"}){Text(UiCopy.text("Model & skills"))}}
    Panel {Text(UiCopy.text("Your budgeting style"),fontWeight=FontWeight.SemiBold);Toggle("Assign every rupiah","Allocate only cleared money you have",envelope){modeDialog=true};Caption("${if(envelope)"Envelope budgeting" else "Simple category limits"} is active. Transaction history is kept when you switch.")}
    Panel {Text(UiCopy.text("Privacy & security"),fontWeight=FontWeight.SemiBold);Toggle("Device authentication","Biometric or device PIN; locks after 1 minute away",lock){enabled->val can=BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)==BiometricManager.BIOMETRIC_SUCCESS;if(enabled&&!can)status="Set up a screen lock in Android Settings first." else vm.setting("lock",enabled)};Caption("Encrypted SQLCipher database · Android Keystore protected key · No account · financial data stays local");Caption("Gallery images stay in your gallery. Camera photos are temporary and removed after processing.")}
    Panel {Text(UiCopy.text("Reminders"),fontWeight=FontWeight.SemiBold);Toggle("Bills & transaction check-ins","Bill alerts one day before and on the due date; six-hour check-ins between 06:00 and 22:00",reminders){enabled->if(enabled&&Build.VERSION.SDK_INT>=33&&androidx.core.content.ContextCompat.checkSelfPermission(context,Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)permission.launch(Manifest.permission.POST_NOTIFICATIONS) else {reminders=enabled;vm.prefs.edit().putBoolean("reminders",enabled).putLong("remindersEnabledAt",System.currentTimeMillis()).apply();ReminderScheduler.sync(context);if(enabled)ReminderScheduler.checkNow(context)}};Caption("Bill alerts include the name and amount after unlocking. Lock-screen previews stay private. Android battery controls can delay delivery.")}
    Panel {Text(UiCopy.text("Backup & export"),fontWeight=FontWeight.SemiBold);Caption("Choose a strong password for portable backups. Keep it safe: arq. cannot recover it.");OutlinedTextField(password,{password=it},label={Text(UiCopy.text("Backup password · minimum 10 characters"))},visualTransformation=PasswordVisualTransformation(),singleLine=true,modifier=Modifier.fillMaxWidth());Button(onClick={scope.launch {busy=true;try {payload=withContext(Dispatchers.Default){Backup.encrypt(Backup.snapshot(vm),password)};exportBackup.launch("arq-${LocalDate.now()}.ledger")}catch(e:Exception){status=e.message.orEmpty()}finally{busy=false}}},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(UiCopy.text("Save encrypted backup"))};OutlinedButton({restore.launch(arrayOf("*/*"))},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(UiCopy.text("Restore a backup"))};TextButton({payload=Csv.export(vm).toByteArray(Charsets.UTF_8);exportCsv.launch("arq-transactions-${LocalDate.now()}.csv")}){Text(UiCopy.text("Export transactions as CSV"))};Caption("CSV is unencrypted. Anyone with the file can read its financial information.");TextButton({payload=CalendarExport.ics(vm.bills.value).toByteArray(Charsets.UTF_8);exportIcs.launch("arq-payment-reminders.ics")}){Text(UiCopy.text("Export private calendar reminders (.ics)"))};Caption("ICS includes next unpaid occurrences with generic titles and no amounts. Your chosen calendar may sync exported reminders.")}
    if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(status.isNotBlank())Panel {Text(UiCopy.text(status),fontSize=14.sp)}
    Panel {Text(UiCopy.text("About this build"),fontWeight=FontWeight.SemiBold);Caption("arq. ${BuildConfig.VERSION_NAME} · Balanced Growth");Caption("Offline financial assistant · IDR");Caption("Cloud AI, PDF/bank-format import, automatic calendar synchronization, custom recurrence and advanced category editing are not included in this build.");TextButton({confirmErase=true}){Text(UiCopy.text("Erase all local records"),color=MaterialTheme.colorScheme.error)}}
    if(modeDialog)AlertDialog(onDismissRequest={modeDialog=false},title={Text(UiCopy.text("Switch budgeting method?"))},text={Text(UiCopy.text("Existing category allocations and transactions stay in place. Envelope mode checks new allocations against current cleared funds; existing over-allocation is shown as a negative available-to-assign amount."))},confirmButton={TextButton({vm.setting("envelope",!envelope);modeDialog=false}){Text(UiCopy.text("Switch method"))}},dismissButton={TextButton({modeDialog=false}){Text(UiCopy.text("Cancel"))}})
    pendingRestore?.let {s->AlertDialog(onDismissRequest={pendingRestore=null},title={Text(UiCopy.text("Replace your current ledger?"))},text={Text(UiCopy.text("This backup contains ${s.accounts.size} accounts and ${s.entries.size} transactions. Restoring replaces your current records. Export a backup first if you want to keep them."))},confirmButton={TextButton({vm.run {Backup.restore(vm,s);status="Backup restored"};pendingRestore=null}){Text(UiCopy.text("Replace & restore"))}},dismissButton={TextButton({pendingRestore=null}){Text(UiCopy.text("Cancel"))}})}
    if(confirmErase)AlertDialog(onDismissRequest={confirmErase=false},title={Text(UiCopy.text("Erase local financial records?"))},text={Text(UiCopy.text("Accounts, transactions, bills, budgets and goals will be removed. Export a backup first. This cannot be undone."))},confirmButton={TextButton({vm.erase();confirmErase=false}){Text(UiCopy.text("Erase records"))}},dismissButton={TextButton({confirmErase=false}){Text(UiCopy.text("Keep records"))}})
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
    val imagePicker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->if(uri!=null)readImage(uri)}
    val csvPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)scope.launch {busy=true;try {csv=withContext(Dispatchers.IO){val b=context.contentResolver.openInputStream(uri)?.use {it.readLimited(5_000_000)}?:error("Cannot open file");Csv.parse(String(b,Charsets.UTF_8).removePrefix("\uFEFF"))};require(csv.size>1){"CSV needs a header and at least one row"};val headers=csv.first();amountCol=headers.firstOrNull {it.equals("amount",true)}?:headers.first();dateCol=headers.firstOrNull {it.equals("date",true)}?:headers.first();merchantCol=headers.firstOrNull {it.equals("merchant",true)||it.equals("description",true)}?:headers.first();typeCol=headers.firstOrNull {it.equals("type",true)}?:"(none)";status="Map your columns, then review. Amounts without a type use negative = expense, positive = income."}catch(e:Exception){status=e.message?:"Could not read CSV";csv=emptyList()}finally{busy=false}}}
    PageTitle("A faster way to enter","Read locally. Review. Save.")
    Panel {TileIcon(ArqIcons.DocumentScanner);Text(UiCopy.text("From receipt to record"),fontSize=22.sp,fontWeight=FontWeight.SemiBold);Caption("Choose a receipt photo or banking screenshot. Bundled OCR works without a network connection.");SaveButton("Take a photo"){cameraOpen=true};SaveButton("Choose receipt or screenshot"){imagePicker.launch("image/*")};OutlinedButton({csvPicker.launch(arrayOf("text/*","application/csv","application/octet-stream"))},Modifier.fillMaxWidth()){Text(UiCopy.text("Import a CSV statement"))}}
    if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(status.isNotBlank())Caption(status)
    if(raw.isNotBlank())Panel {Text(UiCopy.text("Extracted text · review required"),fontWeight=FontWeight.SemiBold);Field("Recognized text",raw,{raw=it},false);SaveButton("Review transaction details"){
        review(ReceiptParser.parse(raw,accounts.first().id,rules))
    };Caption("No confidence percentage is invented. The total is a heuristic suggestion; date defaults to today and must be checked.")}
    if(csv.isNotEmpty())Panel {Text(UiCopy.text("Map CSV columns"),fontWeight=FontWeight.SemiBold);Choice("Date",dateCol,csv.first()){dateCol=it};Choice("Amount",amountCol,csv.first()){amountCol=it};Choice("Merchant",merchantCol,csv.first()){merchantCol=it};Choice("Type",typeCol,listOf("(none)")+csv.first()){typeCol=it};Choice("Account",accountName,accounts.map {it.name}){accountName=it};Caption("Dates must use YYYY-MM-DD. IDR amounts support 15.000 or 15,000. Transfers require destination review and are rejected from this simple importer.");SaveButton("Preview import") {runCatching {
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
        Row {TextButton({selected=selected+shown.map {it.id}}){Text(UiCopy.text("Select shown"))};TextButton({selected=selected-shown.map {it.id}.toSet()}){Text(UiCopy.text("Deselect shown"))}}
        shown.forEach {e->Row(verticalAlignment=Alignment.CenterVertically){Checkbox(e.id in selected,{yes->selected=if(yes)selected+e.id else selected-e.id});Column(Modifier.weight(1f)){Text(e.merchant,fontSize=14.sp);Caption("${e.date} · ${e.type} · ${DisplayMoney.format(e.amount)}")}}}
        if(importRows.size>200)Row {TextButton({previewPage--},enabled=previewPage>0){Text(UiCopy.text("Previous"))};TextButton({previewPage++},enabled=(previewPage+1)*200<importRows.size){Text(UiCopy.text("Next"))}}
        SaveButton("Import selected records"){vm.run {vm.db.withTransaction {importRows.filter {it.id in selected}.forEach {Finance.validate(it,accounts);require(vm.entries.value.none {old->Finance.duplicate(it,old)}) {"Ledger changed: preview this import again"};vm.db.ledger().put(it)}};status="Imported ${selected.size} records";importRows=emptyList();csv=emptyList()}}
    }
}
