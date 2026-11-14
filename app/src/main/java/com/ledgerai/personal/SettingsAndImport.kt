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

@Composable fun Toggle(title:String,subtitle:String,value:Boolean,set:(Boolean)->Unit) {Row(Modifier.fillMaxWidth().toggleable(value=value,role=Role.Switch,onValueChange=set),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(UiCopy.text(title),fontWeight=FontWeight.Medium);if(subtitle.isNotBlank())Caption(subtitle)};Switch(value,null)}}
@Composable fun SettingsScreen(vm:LedgerViewModel,section:String="Settings") {
    val context=LocalContext.current;val scope=rememberCoroutineScope();val appearance by vm.appearance.collectAsState();val hidden by vm.hidden.collectAsState();val envelope by vm.envelope.collectAsState();val lock by vm.locked.collectAsState()
    var repeatPassword by remember {mutableStateOf("")};var password by remember {mutableStateOf("")};var payload by remember {mutableStateOf<ByteArray?>(null)};var pendingRestore by remember {mutableStateOf<Snapshot?>(null)};var confirmErase by remember {mutableStateOf(false)};var modeDialog by remember {mutableStateOf(false)};var busy by remember {mutableStateOf(false)};var status by remember {mutableStateOf("")};var reminders by remember {mutableStateOf(vm.prefs.getBoolean("reminders",false))}
    fun writeResult(uri:android.net.Uri?) {if(uri!=null)scope.launch {try {withContext(Dispatchers.IO){context.contentResolver.openOutputStream(uri)?.use {it.write(payload?:error("No export data"))}?:error("Cannot write this file")};status="Export saved"}catch(e:Exception){status="Could not save export"}finally{payload=null}}}
    val exportBackup=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){writeResult(it)}
    val exportCsv=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")){writeResult(it)}
    val exportIcs=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/calendar")){writeResult(it)}
    val restore=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)scope.launch {busy=true;try {pendingRestore=withContext(Dispatchers.IO){val data=context.contentResolver.openInputStream(uri)?.use {it.readLimited(20_000_000)}?:error("Cannot open file");Backup.decrypt(data,password)};status="Backup verified. Review before replacing your ledger."}catch(e:Exception){status=e.message?:"Could not read backup"}finally{busy=false}}}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->reminders=granted;vm.prefs.edit().putBoolean("reminders",granted).putLong("remindersEnabledAt",System.currentTimeMillis()).apply();ReminderScheduler.sync(context);if(granted)ReminderScheduler.checkNow(context) else status="Notifications are disabled in Android settings."}
    PageTitle(when(section){"Profile"->v6Text("Profil","Profile");"Appearance"->UiCopy.text("Appearance");"Privacy"->UiCopy.text("Privacy & security");"Reminders"->UiCopy.text("Reminders");"Budget method"->v6Text("Metode budget","Budgeting method");"Backup","Backup create","Backup restore","Export"->v6Text(when(section){"Backup create"->"Backup terenkripsi";"Backup restore"->"Restore backup";"Export"->"Export data";else->"Backup & data"},when(section){"Backup create"->"Encrypted backup";"Backup restore"->"Restore backup";"Export"->"Export data";else->"Backup & data"});"About"->v6Text("Tentang arq.","About arq.");else->UiCopy.text("Settings")},"")
    val profile by vm.profileName.collectAsState();var profileDraft by remember(profile){mutableStateOf(profile)}
    if(section=="Profile")Panel {Text(UiCopy.key(R.string.ui_your_profile_4b99093f),fontWeight=FontWeight.SemiBold);Field(R.string.ui_your_name_82075c47,profileDraft,{profileDraft=it});TextButton({vm.profileName(profileDraft)}){Text(UiCopy.key(R.string.ui_save_name_9caece41))}}
    if(section=="Appearance")Panel {Text(UiCopy.key(R.string.ui_appearance_d58642e8),fontWeight=FontWeight.SemiBold);Choice(R.string.ui_appearance_d58642e8,appearance,listOf("System","Dark","Light")){vm.appearance(it)};Toggle(R.string.ui_hide_overview_balances_b3d4b355,"Mask balances on Home, Transactions and Accounts",hidden){vm.setting("hidden",it)}}
    if(section=="Appearance")Panel {Text(UiCopy.key(R.string.ui_language_fcea3b53),fontWeight=FontWeight.SemiBold);Choice(R.string.ui_language_fcea3b53,if(UiCopy.language=="en")"English"else"Bahasa Indonesia",listOf("English","Bahasa Indonesia")){UiCopy.set(context,if(it=="English")"en"else"id");vm.aiOverviewText.clear()}}
    if(section=="Appearance")Panel {Text(UiCopy.key(R.string.ui_amount_display_b10bdf06),fontWeight=FontWeight.SemiBold);Toggle(R.string.ui_show_amount_decimals_b5648f59,"Tampilkan dua angka desimal; perhitungan tetap presisi",DisplayMoney.decimals){DisplayMoney.decimals=it;vm.prefs.edit().putBoolean("moneyDecimals",it).apply()}}
    if(section=="Local AI")Panel {Text(UiCopy.key(R.string.ui_local_ai_d1c4d455),fontWeight=FontWeight.SemiBold);TextButton({vm.requestedPage.value="Local AI"}){Text(UiCopy.key(R.string.ui_model_skills_82c80d08))}}
    if(section=="Budget method")Panel {Text(UiCopy.key(R.string.ui_your_budgeting_style_0389691c),fontWeight=FontWeight.SemiBold);Toggle(R.string.ui_assign_every_rupiah_b5f081d0,"Allocate only cleared money you have",envelope){modeDialog=true};Caption("${if(envelope)"Envelope budgeting" else "Simple category limits"} is active. Transaction history is kept when you switch.")}
    if(section=="Privacy")Panel {Text(UiCopy.key(R.string.ui_privacy_security_14badf19),fontWeight=FontWeight.SemiBold);Toggle(R.string.ui_device_authentication_fc1661bf,"Biometric or device PIN; locks after 1 minute away",lock){enabled->val can=BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)==BiometricManager.BIOMETRIC_SUCCESS;if(enabled&&!can)status="Set up a screen lock in Android Settings first." else vm.setting("lock",enabled)};Caption(R.string.ui_encrypted_sqlcipher_database_android_keystore_protected_key_no_ccbdef1d);Caption(R.string.ui_gallery_images_stay_in_your_gallery_camera_photos_are_temporar_b86bb7d4)}
    if(section=="Reminders")Panel {Text(UiCopy.key(R.string.ui_reminders_0a629a64),fontWeight=FontWeight.SemiBold);Toggle(R.string.ui_bills_transaction_check_ins_db7a8201,"Bill alerts one day before and on the due date; six-hour check-ins between 06:00 and 22:00",reminders){enabled->if(enabled&&Build.VERSION.SDK_INT>=33&&androidx.core.content.ContextCompat.checkSelfPermission(context,Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)permission.launch(Manifest.permission.POST_NOTIFICATIONS) else {reminders=enabled;vm.prefs.edit().putBoolean("reminders",enabled).putLong("remindersEnabledAt",System.currentTimeMillis()).apply();ReminderScheduler.sync(context);if(enabled)ReminderScheduler.checkNow(context)}};Caption(R.string.ui_bill_alerts_include_the_name_and_amount_after_unlocking_lock_s_114244a3)}
    if(section in listOf("Backup","Backup create","Backup restore","Export"))Panel {Text(UiCopy.key(R.string.ui_backup_export_c05fa47e),fontWeight=FontWeight.SemiBold);Caption(R.string.ui_choose_a_strong_password_for_portable_backups_keep_it_safe_arq_d50ac739);if(section!="Export")OutlinedTextField(password,{password=it},label={Text(UiCopy.key(R.string.ui_backup_password_minimum_10_characters_dd33cd3e))},visualTransformation=PasswordVisualTransformation(),singleLine=true,modifier=Modifier.fillMaxWidth());if(section=="Backup create")OutlinedTextField(repeatPassword,{repeatPassword=it},label={Text(v6Text("Ulangi password","Repeat password"))},visualTransformation=PasswordVisualTransformation(),singleLine=true,modifier=Modifier.fillMaxWidth());if(section in listOf("Backup","Backup create"))Button(onClick={scope.launch {busy=true;try {require(section!="Backup create"||password==repeatPassword){v6Text("Password belum sama","Passwords do not match")};payload=withContext(Dispatchers.Default){Backup.encrypt(Backup.snapshot(vm),password)};exportBackup.launch("arq-${LocalDate.now()}.ledger")}catch(e:Exception){status=e.message.orEmpty()}finally{busy=false}}},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(UiCopy.key(R.string.ui_save_encrypted_backup_27fc261f))};if(section in listOf("Backup","Backup restore"))OutlinedButton({restore.launch(arrayOf("*/*"))},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(UiCopy.key(R.string.ui_restore_a_backup_648a67a5))};if(section in listOf("Backup","Export"))TextButton({payload=Csv.export(vm).toByteArray(Charsets.UTF_8);exportCsv.launch("arq-transactions-${LocalDate.now()}.csv")}){Text(UiCopy.key(R.string.ui_export_transactions_as_csv_f36d5c2e))};if(section in listOf("Backup","Export"))Caption(R.string.ui_csv_is_unencrypted_anyone_with_the_file_can_read_its_financial_0314b63b);if(section in listOf("Backup","Export"))TextButton({payload=CalendarExport.ics(vm.bills.value).toByteArray(Charsets.UTF_8);exportIcs.launch("arq-payment-reminders.ics")}){Text(UiCopy.key(R.string.ui_export_private_calendar_reminders_ics_e4fab037))};if(section in listOf("Backup","Export"))Caption(R.string.ui_ics_includes_next_unpaid_occurrences_with_generic_titles_and_n_0ea776b8)}
    if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(status.isNotBlank())Panel {Text(UiCopy.text(status),fontSize=14.sp)}
    if(section=="About")Panel {Text(UiCopy.key(R.string.ui_about_this_build_aaf9be61),fontWeight=FontWeight.SemiBold);Caption("arq. ${BuildConfig.VERSION_NAME} · Balanced Growth");Caption(R.string.ui_offline_financial_assistant_idr_068d31b9);Caption(R.string.ui_cloud_sync_and_automatic_calendar_synchronization_are_not_avai_7f24a8cd);TextButton({confirmErase=true}){Text(UiCopy.key(R.string.ui_erase_all_local_records_96088702),color=MaterialTheme.colorScheme.error)}}
    if(section=="Privacy"){V6Link(v6Text("Backup & data","Backup & data"),CoolIcons.Shield){vm.requestedPage.value="Backup"};TextButton({confirmErase=true}){Text(v6Text("Hapus data lokal","Erase local data"),color=MaterialTheme.colorScheme.error)}}
    if(section=="Reminders")V6Link(v6Text("Export kalender ICS","Export calendar ICS"),CoolIcons.Calendar){vm.requestedPage.value="Export"}
    if(modeDialog)AlertDialog(onDismissRequest={modeDialog=false},title={Text(UiCopy.key(R.string.ui_switch_budgeting_method_c2bfe9ef))},text={Text(UiCopy.key(R.string.ui_existing_category_allocations_and_transactions_stay_in_place_e_65a2c884))},confirmButton={TextButton({vm.setting("envelope",!envelope);modeDialog=false}){Text(UiCopy.key(R.string.ui_switch_method_777fa52c))}},dismissButton={TextButton({modeDialog=false}){Text(UiCopy.key(R.string.ui_cancel_f3a0284d))}})
    pendingRestore?.let {s->AlertDialog(onDismissRequest={pendingRestore=null},title={Text(UiCopy.key(R.string.ui_replace_your_current_ledger_0e3073b6))},text={Text(UiCopy.text("This backup contains ${s.accounts.size} accounts and ${s.entries.size} transactions. Restoring replaces your current records. Export a backup first if you want to keep them."))},confirmButton={TextButton({vm.run {Backup.restore(vm,s);status="Backup restored"};pendingRestore=null}){Text(UiCopy.key(R.string.ui_replace_restore_9e77be58))}},dismissButton={TextButton({pendingRestore=null}){Text(UiCopy.key(R.string.ui_cancel_f3a0284d))}})}
    if(confirmErase){
        var acknowledged by remember {mutableStateOf(false)}
        Form(v6Text("Hapus data lokal?","Erase local data?"),{confirmErase=false}){
            Text(UiCopy.key(R.string.ui_accounts_transactions_bills_budgets_and_goals_will_be_removed__b05e821e))
            Row(verticalAlignment=Alignment.CenterVertically){Checkbox(acknowledged,{acknowledged=it});Text(v6Text("Saya sudah menyimpan backup","I have saved a backup"),fontSize=12.sp)}
            Button({vm.erase();confirmErase=false},enabled=acknowledged,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.error)){Text(v6Text("Hapus data lokal","Erase local data"))}
            TextButton({confirmErase=false}){Text(UiCopy.text("Cancel"))}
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
    val imagePicker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->if(uri!=null)readImage(uri)}
    val csvPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)scope.launch {busy=true;try {csv=withContext(Dispatchers.IO){val b=context.contentResolver.openInputStream(uri)?.use {it.readLimited(5_000_000)}?:error("Cannot open file");Csv.parse(String(b,Charsets.UTF_8).removePrefix("\uFEFF"))};require(csv.size>1){"CSV needs a header and at least one row"};val headers=csv.first();amountCol=headers.firstOrNull {it.equals("amount",true)}?:headers.first();dateCol=headers.firstOrNull {it.equals("date",true)}?:headers.first();merchantCol=headers.firstOrNull {it.equals("merchant",true)||it.equals("description",true)}?:headers.first();typeCol=headers.firstOrNull {it.equals("type",true)}?:"(none)";status="Map your columns, then review. Amounts without a type use negative = expense, positive = income."}catch(e:Exception){status=e.message?:"Could not read CSV";csv=emptyList()}finally{busy=false}}}
    PageTitle(R.string.ui_a_faster_way_to_enter_53800b09,"Read locally. Review. Save.")
    Panel {TileIcon(ArqIcons.DocumentScanner);Text(UiCopy.key(R.string.ui_from_receipt_to_record_2e470d07),fontSize=22.sp,fontWeight=FontWeight.SemiBold);Caption(R.string.ui_choose_a_receipt_photo_or_banking_screenshot_bundled_ocr_works_4ea92468);SaveButton(R.string.ui_take_a_photo_9f572222){cameraOpen=true};SaveButton(R.string.ui_choose_receipt_or_screenshot_b839547e){imagePicker.launch("image/*")};OutlinedButton({csvPicker.launch(arrayOf("text/*","application/csv","application/octet-stream"))},Modifier.fillMaxWidth()){Text(UiCopy.key(R.string.ui_import_a_csv_statement_0cac949f))}}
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
