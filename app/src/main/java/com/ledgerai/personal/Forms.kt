package com.ledgerai.personal

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun Form(title:String,dismiss:()->Unit,fullScreen:Boolean=false,actions:(@Composable ()->Unit)?=null,footer:(@Composable ()->Unit)?=null,content:@Composable ColumnScope.()->Unit) {
    val feedback=LocalFormFeedback.current
    LaunchedEffect(Unit){feedback?.clear?.invoke()}
    if(fullScreen){
        Dialog(onDismissRequest=dismiss,properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false)){
            Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
                V6FullForm(title,dismiss,actions,footer){
                    content()
                    feedback?.let {val error by it.error.collectAsState();InlineValidationMessage(error)}
                }
            }
        }
    } else {
        // Material's modal window owns the keyboard and navigation insets. Its content
        // receives an already bounded viewport, so reserve only the visual gap here.
        ModalBottomSheet(
            onDismissRequest=dismiss,
            sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),
            containerColor=MaterialTheme.colorScheme.background,
            shape=RoundedCornerShape(topStart=32.dp,topEnd=32.dp)
        ){
            Column(Modifier.fillMaxWidth().padding(bottom=24.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
                Row(Modifier.padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically){
                    Text(UiCopy.text(title),Modifier.weight(1f),fontSize=23.sp,fontWeight=FontWeight.Bold)
                    IconButton(dismiss){Icon(CoolIcons.Close,UiCopy.key(R.string.ui_close_69a5ee39))}
                }
                Column(Modifier.weight(1f,fill=false).v6FooterFade().verticalScroll(rememberScrollState())
                    .padding(horizontal=24.dp).padding(bottom=48.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
                    content()
                    feedback?.let {val error by it.error.collectAsState();InlineValidationMessage(error)}
                    footer?.invoke()
                }
            }
        }
    }
}
@Composable fun Field(label:String,value:String,onChange:(String)->Unit,single:Boolean=true) {
    if(label.contains("date",true))DateField(label.substringBefore(" ·"),value,onChange)
    else V6EditableField(label,value,onChange,single)
}
@Composable fun V6NumberField(label:String,value:String,onChange:(String)->Unit)=V6EditableField(label,value,onChange,decimalKeyboard=true)
@Composable fun V6PasswordField(label:String,value:String,onChange:(String)->Unit)=V6EditableField(label,value,onChange,password=true)
@Composable private fun V6EditableField(label:String,value:String,onChange:(String)->Unit,single:Boolean=true,password:Boolean=false,decimalKeyboard:Boolean=false){
    val numeric=label.contains("IDR")||label=="Amount"
    androidx.compose.foundation.text.BasicTextField(value,onChange,modifier=Modifier.fillMaxWidth().v6RevealOnFocus(),singleLine=single,maxLines=if(single)1 else 5,textStyle=LocalTextStyle.current.copy(fontSize=13.sp,lineHeight=19.sp,color=MaterialTheme.colorScheme.onSurface,platformStyle=androidx.compose.ui.text.PlatformTextStyle(includeFontPadding=false)),cursorBrush=androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),visualTransformation=when {password->androidx.compose.ui.text.input.PasswordVisualTransformation();numeric->RupiahVisualTransformation;else->androidx.compose.ui.text.input.VisualTransformation.None},keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=when {password->androidx.compose.ui.text.input.KeyboardType.Password;numeric||decimalKeyboard->androidx.compose.ui.text.input.KeyboardType.Decimal;else->androidx.compose.ui.text.input.KeyboardType.Text}),decorationBox={field->
        Surface(shape=RoundedCornerShape(22.dp),color=if(LocalV6InsideMenu.current)MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outline.copy(alpha=.5f))){Column(Modifier.fillMaxWidth().heightIn(min=if(single)61.dp else 92.dp).padding(horizontal=17.dp,vertical=12.dp)){
            Text(UiCopy.text(label),fontSize=10.sp,lineHeight=14.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(5.dp));field()
        }}
    })
}
@Composable fun Choice(label:String,value:String,options:List<String>,change:(String)->Unit) {
    var expanded by remember {mutableStateOf(false)}
    val focus=androidx.compose.ui.platform.LocalFocusManager.current;val keyboard=androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val entity=label in listOf("Account","Akun","Dari","From","To","Ke","Pay from","Savings account","Received into","Existing plan","Bill","Goal","Target goal")
    val display:(String)->String={if(entity)it else UiCopy.text(it)}
    Surface(onClick={focus.clearFocus();keyboard?.hide();expanded=true},modifier=Modifier.fillMaxWidth().heightIn(min=61.dp),shape=RoundedCornerShape(22.dp),color=MaterialTheme.colorScheme.surface){
        Row(Modifier.padding(horizontal=17.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){
            if(label.isNotBlank()){Text(UiCopy.text(label),fontSize=10.sp,lineHeight=14.sp,color=MaterialTheme.colorScheme.onSurfaceVariant);Spacer(Modifier.height(5.dp))}
            Text(display(value).ifBlank {UiCopy.text("Choose")},fontSize=13.sp,lineHeight=19.sp)
        };Icon(CoolIcons.ChevronDown,null,Modifier.size(18.dp))}
    }
    if(expanded)V6OptionPicker(UiCopy.text(label),options,value,display,change){expanded=false}
}
@Composable fun ErrorText(error:String?)=InlineValidationMessage(error)
val LocalTransactionSaving=staticCompositionLocalOf {false}

@Composable fun SaveButton(text:String="Save",save:()->Unit) { Button(save,Modifier.fillMaxWidth().height(52.dp),shape=RoundedCornerShape(50),colors=ButtonDefaults.buttonColors(containerColor=Lavender,contentColor=androidx.compose.ui.graphics.Color(0xFF191C16))) {Text(UiCopy.text(text),fontSize=12.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)} }

@Composable fun TransactionDialog(vm:LedgerViewModel,original:Entry?,dismiss:()->Unit,scan:()->Unit={},typeIt:()->Unit={},onSaved:(Entry)->Unit={},initialType:String="Expense",reviewRequestId:String?=null,reviewProposal:AiProposal?=null,expectedOriginal:Entry?=original,captureId:String?=null,captureCurrency:String="IDR",captureComplete:Boolean=false,captureMetadata:(@Composable ()->Unit)?=null) {
    val scope=rememberCoroutineScope();val context=LocalContext.current
    val captureRepo=remember(vm){CaptureRepository(vm.db)}
    var currency by rememberSaveable {mutableStateOf(captureCurrency)}
    var completion by rememberSaveable {mutableStateOf(captureComplete)}
    LaunchedEffect(captureId, captureComplete) { if (captureId != null && captureComplete) completion = true }
    var rememberPattern by rememberSaveable {mutableStateOf(false)}
    var captureSaving by remember {mutableStateOf(false)}
    val captureError by vm.actionError.collectAsState()
    LaunchedEffect(captureError){if(captureError!=null)captureSaving=false}
    var capturedTime by rememberSaveable {mutableStateOf(java.time.Instant.ofEpochMilli(original?.created?:System.currentTimeMillis()).atZone(java.time.ZoneId.systemDefault()).toLocalTime().withSecond(0).withNano(0).toString())}
    val manualDraftId=rememberSaveable {reviewRequestId?:uid()}; val baseEntry=remember(original?.id){original?:Entry()}
    val reviewedProposal=remember(manualDraftId){reviewProposal};val storedOriginal=remember(manualDraftId){expectedOriginal}
    val goals by vm.goals.collectAsState(); var goalId by remember {mutableStateOf(original?.goalId.orEmpty())}
    val accounts by vm.accounts.collectAsState(); val categories by vm.categories.collectAsState(); val entries by vm.entries.collectAsState()
    val plans by vm.installments.collectAsState();val bills by vm.bills.collectAsState()
    val linkedPlan=original?.let {entry->plans.firstOrNull {it.originEntry==entry.id || (entry.billId.isNotEmpty() && bills.any {b->b.id==entry.billId && b.installmentId==it.id})}}
    var amount by rememberSaveable {mutableStateOf(original?.amount?.let(Money::edit).orEmpty())};var type by rememberSaveable {mutableStateOf(original?.type?:initialType)}
    var account by rememberSaveable {mutableStateOf(original?.account?:vm.prefs.getString("lastAccount",null)?.takeIf {id->accounts.any {it.id==id}}?:accounts.firstOrNull()?.id.orEmpty())}
    var destination by rememberSaveable {mutableStateOf(original?.destination?:accounts.firstOrNull {it.id!=account}?.id.orEmpty())}
    var merchant by rememberSaveable {mutableStateOf(original?.merchant.orEmpty())};var category by rememberSaveable {mutableStateOf(original?.category?:vm.prefs.getString("lastCategory","Food & Dining").orEmpty())}
    var date by rememberSaveable {mutableStateOf(original?.date?:LocalDate.now().toString())};var note by rememberSaveable {mutableStateOf(original?.note.orEmpty())};var splits by rememberSaveable {mutableStateOf(original?.splits.orEmpty())}
    var extra by remember {mutableStateOf(original!=null)};var allow by remember {mutableStateOf(false)};var error by remember {mutableStateOf<String?>(null)};var confirmDelete by remember {mutableStateOf(false)}
    var transferFee by rememberSaveable {mutableStateOf(Money.edit(original?.transferFee?:0))}
    var interestMethod by remember {mutableStateOf(linkedPlan?.interestMethod?:"Monthly flat")};var monthlyRate by remember {mutableStateOf(linkedPlan?.monthlyRate?:"0")}
    var installmentOn by remember {mutableStateOf(linkedPlan!=null)};var term by remember {mutableStateOf(linkedPlan?.months?.toString()?:"3")};var installmentInterest by remember {mutableStateOf(Money.edit(linkedPlan?.interest?:0))}
    var firstDue by remember {mutableStateOf(linkedPlan?.firstDue?:LocalDate.now().plusMonths(1).toString())};var payFrom by remember {mutableStateOf(linkedPlan?.sourceAccount?:accounts.firstOrNull {it.type!="Credit"}?.id.orEmpty())}
    LaunchedEffect(type,categories) {
        if(type in listOf("Income","Expense","Refund")) {
            val options=categories.filter {it.group==if(type=="Income")"Income" else "Expense"}
            category=options.firstOrNull {it.name==Taxonomy.canonical(category)}?.name?:options.firstOrNull()?.name.orEmpty()
        }
    }
    LaunchedEffect(account,date,linkedPlan?.id) {if(linkedPlan==null)accounts.find {it.id==account}?.takeIf {it.type=="Credit" && it.statementDay>0 && it.dueDay>0}?.let {a->runCatching {firstDue=CreditEngine.cycle(LocalDate.parse(date),a.statementDay,a.dueDay).due.toString()}}}
    LaunchedEffect(linkedPlan?.id) {linkedPlan?.let {term=it.months.toString();installmentInterest=Money.edit(it.interest);interestMethod=it.interestMethod;monthlyRate=it.monthlyRate;firstDue=it.firstDue;payFrom=it.sourceAccount;installmentOn=true}}
    val paidLinked=linkedPlan!=null && bills.any {it.installmentId==linkedPlan.id && it.status=="Paid"}
    val canInstallment=!paidLinked && (type=="Borrow" || (type=="Expense" && accounts.find {it.id==account}?.type=="Credit"))
    var splitOpen by remember {mutableStateOf(false)}
    var actionOpen by remember {mutableStateOf(false)}
    var reviewEntry by remember {mutableStateOf<Entry?>(null)}
    var reviewInstallments by remember {mutableStateOf<InstallmentDraft?>(null)}
    var duplicateEntry by remember {mutableStateOf<Entry?>(null)}
    var preparedEntry by remember {mutableStateOf<Entry?>(null)}
    LaunchedEffect(captureId,amount,type,account,destination,merchant,category,date,note,splits,transferFee,currency,completion,capturedTime){
        if(captureId!=null)runCatching {
            val time=java.time.LocalDate.parse(date).atTime(java.time.LocalTime.parse(capturedTime)).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            captureRepo.draft(captureId,baseEntry.copy(amount=runCatching {Money.parse(amount)}.getOrDefault(0),type=type,account=account,destination=destination,merchant=merchant,category=category,date=date,note=note,splits=splits,transferFee=runCatching {Money.parse(transferFee)}.getOrDefault(0),created=time),currency,completion)
        }
    }
    val saveAction:@Composable ()->Unit={SaveButton(v6Text("Review transaksi","Review transaction")) {
        runCatching {
            val e=SavingsTransfers.normalize(baseEntry.copy(type=type,amount=Money.parseRoundedRupiah(amount),account=account,destination=if(type in listOf("Transfer","Savings","Savings withdrawal","Loan payment"))destination else "",goalId=if(type in SavingsTransfers.movementTypes)goalId else "",merchant=merchant.trim(),category=Taxonomy.forEntry(category,type),transferFee=if(type in SavingsTransfers.movementTypes)Money.parseRoundedRupiah(transferFee)else 0,date=LocalDate.parse(date).toString(),note=note,splits=if(type=="Expense")splits else ""),accounts,goals)
            if(captureId!=null){require(currency.uppercase()=="IDR"){"Convert the amount to IDR first"};require(completion){"Confirm that the payment completed"};java.time.LocalTime.parse(capturedTime)}
            Finance.validate(e,accounts)
            reviewInstallments=if(canInstallment&&installmentOn)InstallmentDraft(term.toInt(),Money.parse(installmentInterest),LocalDate.parse(firstDue),payFrom,interestMethod,monthlyRate)else null
            preparedEntry=e;duplicateEntry=if(allow)null else vm.entries.value.firstOrNull {Finance.duplicate(e,it)}
            if(duplicateEntry==null)reviewEntry=e
            error=null
        }.onFailure {error=it.message?:"Check the amount and date"}
    }}
    Form(if(original==null || entries.none {it.id==original.id})if(reviewRequestId==null)"Add transaction"else"Review before saving"else"Transaction details",dismiss,fullScreen=captureId!=null||reviewRequestId==null&&reviewProposal==null,actions={
        if(captureId==null)Box{IconButton({actionOpen=true}){Icon(ArqIcons.MoreVert,UiCopy.text("More options"))};V6DropdownMenu(actionOpen,{actionOpen=false}){
            DropdownMenuItem(text={Text(UiCopy.text("Scan receipt"))},onClick={actionOpen=false;scan()})
            DropdownMenuItem(text={Text("Ask arq.")},onClick={actionOpen=false;typeIt()})
        }}
    },footer={saveAction();if(captureId!=null)TextButton({scope.launch {captureRepo.reject(captureId);CaptureNotifications.cancel(context,captureId);dismiss()}},Modifier.fillMaxWidth()){Text(v6Text("Tolak deteksi","Reject detection"))}}) {
        captureMetadata?.invoke()
        if(captureId!=null){Field(v6Text("Mata uang","Currency"),currency,{currency=it.uppercase()});Field(v6Text("Waktu transaksi · HH:mm","Transaction time · HH:mm"),capturedTime,{capturedTime=it});Toggle(v6Text("Pembayaran sudah selesai","Payment completed"),v6Text("Saya telah memeriksa bukti dan nilai review.","I checked the evidence and reviewed values."),completion){completion=it};Toggle(v6Text("Ingat pola ini untuk Smart Auto","Remember this pattern for Smart Auto"),v6Text("Hanya dipakai setelah kamu mengaktifkan Smart Auto.","Used only after you enable Smart Auto."),rememberPattern){rememberPattern=it}}
        val changeType:(String)->Unit={type=it;if(it=="Income") category="Salary" else if(it in listOf("Expense","Refund") && category in listOf("Salary","Allowance","Freelance","Bonus"))category="Other";if(it=="Savings")destination=accounts.firstOrNull {a->a.type=="Savings"&&a.id!=account}?.id.orEmpty();if(it=="Loan payment")destination=accounts.firstOrNull {a->a.type=="Credit"&&a.id!=account}?.id.orEmpty()}
        if(vm.aiUxV2)QuickTransactionComposer(amount,{amount=it},type,changeType)
        else {
            PillTabs(listOf("Expense","Income","Refund","Transfer","Savings","Savings withdrawal","Loan payment","Borrow","Repay","Lend","Collect"),type,changeType)
            TransactionAmountInput(amount){amount=it}
        }
        Field(if(type in listOf("Borrow","Repay","Lend","Collect")) "Person / lender (same name for repayments)" else "Merchant or description",merchant,{merchant=it})
        AccountSelector(accounts,account,{account=it})
        if(type in listOf("Savings","Savings withdrawal")) Choice(R.string.ui_goal_136c41a3,goals.find {it.id==goalId}?.name?:"None",listOf("None")+goals.map {it.name}) {name->goalId=goals.firstOrNull {it.name==name}?.id.orEmpty();val target=goals.firstOrNull {it.id==goalId}?.account.orEmpty();if(type=="Savings")destination=target else if(target.isNotEmpty())account=target}
        if(type=="Savings" && goalId.isNotEmpty())Caption("To ${accounts.find {it.id==goals.find {g->g.id==goalId}?.account}?.name?:"Set this goal’s savings account in Goals first"}")
        if(type in listOf("Transfer","Savings","Savings withdrawal","Loan payment") && !(type=="Savings"&&goalId.isNotEmpty())) Choice(R.string.ui_to_c484f65b,accounts.find {it.id==destination}?.name.orEmpty(),accounts.filter {it.id!=account && when(type){"Savings"->it.type=="Savings";"Loan payment"->it.type=="Credit";else->true}}.map {it.name}) {n->destination=accounts.first {it.name==n}.id}
        if(type=="Transfer") {
            val boundary=SavingsTransfers.classify(Entry(type=type,account=account,destination=destination),accounts)
            val savingAccount=if(boundary=="Savings")destination else if(boundary=="Savings withdrawal")account else ""
            val choices=goals.filter {it.account==savingAccount&&savingAccount.isNotBlank()}
            if(choices.size>1)Choice(R.string.ui_goal_136c41a3,choices.find {it.id==goalId}?.name?:"None",listOf("None")+choices.map {it.name}){n->goalId=choices.firstOrNull {it.name==n}?.id.orEmpty()}
            if(boundary!="Transfer")Text(UiCopy.text(if(boundary=="Savings")"Savings"else"Savings withdrawal"),style=MaterialTheme.typography.labelMedium)
        }
        if(type in listOf("Expense","Income","Refund"))CategoryPicker(categories,type,category){category=it}
        if(type in SavingsTransfers.movementTypes)Field(R.string.ui_admin_fee_idr_4720131c,transferFee,{transferFee=it})
        if(type in listOf("Borrow","Repay","Lend","Collect")) Caption(R.string.ui_principal_only_record_interest_as_a_separate_expense_use_the_s_de064e1e)
        if(type=="Refund")Caption(R.string.ui_refunds_explicitly_reduce_category_spending_in_reports_budget__86878cab)
        DateField(R.string.ui_date_48d609ff,date){date=it}
        if(canInstallment) {

            Toggle(R.string.ui_pay_in_installments_716326b7,"",installmentOn){installmentOn=it}
            if(installmentOn)InstallmentFields(accounts,term,{term=it},installmentInterest,{installmentInterest=it},firstDue,{firstDue=it},payFrom,{payFrom=it},runCatching {Money.parse(amount)}.getOrDefault(0),interestMethod,{interestMethod=it},monthlyRate,{monthlyRate=it})
            if(linkedPlan!=null && !installmentOn)Caption(R.string.ui_the_existing_plan_remains_to_remove_it_and_its_linked_records__a82f17b2)
        }
        if(paidLinked)TextButton({dismiss();vm.openLoanPlan(linkedPlan!!.id)}){Text(UiCopy.key(R.string.ui_adjust_unpaid_installments_in_loans_e043155c))}
        TextButton({extra=!extra},Modifier.fillMaxWidth()){Text(v6Text("Detail tambahan","Additional details"),Modifier.weight(1f),fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant);Icon(if(extra)CoolIcons.Close else CoolIcons.Add,null,Modifier.size(16.dp))}
        if(extra) {
            Choice("Type",type,listOf("Expense","Income","Transfer","Refund","Savings","Savings withdrawal","Loan payment","Borrow","Repay","Lend","Collect"),changeType)
            if(type=="Expense")V6Link(v6Text("Split kategori","Split categories"),CoolIcons.Shopping){splitOpen=true}
            Field(R.string.ui_notes_aacb9fb1,note,{note=it},false)
            Row(verticalAlignment=Alignment.CenterVertically){Checkbox(allow,{allow=it});Text(UiCopy.key(R.string.ui_allow_a_possible_duplicate_b204fc12),fontSize=11.sp)}
        }
        ErrorText(error)
        if(original!=null && entries.any {it.id==original.id}) {
            if(linkedPlan!=null)Caption(R.string.ui_deleting_this_purchase_also_deletes_its_installment_plan_and_a_07b8912a)
            TextButton({if(linkedPlan!=null){dismiss();vm.openLoanPlan(linkedPlan.id)}else confirmDelete=true}) {Text(UiCopy.text(if(linkedPlan!=null)"Delete through installment plan" else "Delete transaction"),color=MaterialTheme.colorScheme.error)}
        }
    }
    reviewEntry?.let {entry->CompositionLocalProvider(LocalTransactionSaving provides captureSaving){V6TransactionReview(entry,accounts,reviewInstallments,{reviewEntry=null}){
        if(captureSaving)return@V6TransactionReview
        if(captureId!=null)captureSaving=true
        scope.launch {try {
            val saving=if(captureId!=null)entry.copy(created=java.time.LocalDate.parse(entry.date).atTime(java.time.LocalTime.parse(capturedTime)).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli())else entry
            if(captureId!=null)captureRepo.draft(captureId,saving,currency,completion)
            vm.saveReviewed(saving,manualDraftId,allow,reviewInstallments,proposal=reviewedProposal,expectedEntry=storedOriginal){
                vm.prefs.edit().putString("lastAccount",saving.account).putString("lastCategory",saving.category).apply();reviewEntry=null
                if(captureId!=null&&rememberPattern)vm.rememberCapturePattern(captureId)
                onSaved(saving);dismiss()
            }
        }catch(e:kotlinx.coroutines.CancellationException){throw e}catch(e:Exception){captureSaving=false;error=v6Text("Belum tersimpan. Periksa nilai atau coba lagi.","Not saved. Check the values or try again.")}}
    }}}
    duplicateEntry?.let {existing->preparedEntry?.let {entry->V6DuplicateReview(entry,existing,accounts,{duplicateEntry=null},{duplicateEntry=null;dismiss();vm.openEntry(existing.id)},{allow=true;duplicateEntry=null;reviewEntry=entry})}}
    if(splitOpen)V6SplitEditor(splits,runCatching {Money.parse(amount)}.getOrDefault(0),categories.filter {it.group=="Expense"},{splitOpen=false}){splits=it;splitOpen=false}
    if(confirmDelete) AlertDialog(onDismissRequest={confirmDelete=false},title={Text(UiCopy.key(R.string.ui_delete_this_transaction_62758352))},text={Text(UiCopy.key(R.string.ui_the_balance_will_update_you_can_undo_from_transactions_15a29805))},confirmButton={TextButton({vm.delete(original!!,dismiss);confirmDelete=false}){Text(UiCopy.key(R.string.ui_delete_f7083080))}},dismissButton={TextButton({confirmDelete=false}){Text(UiCopy.key(R.string.ui_keep_a1c8b839))}})
}

@Composable fun AccountDialog(vm:LedgerViewModel,dismiss:()->Unit,original:Account?=null) {
    val reviewId=remember {uid()};val baseAccount=remember(original?.id){original?:Account()}
    var name by remember {mutableStateOf(original?.name.orEmpty())};var type by remember {mutableStateOf(original?.type?:"Bank")};var opening by remember {mutableStateOf(original?.opening?.let {Money.edit(kotlin.math.abs(it))}?:"0")};var error by remember {mutableStateOf<String?>(null)}
    var provider by remember {mutableStateOf(original?.provider.orEmpty())};var limit by remember {mutableStateOf(original?.creditLimit?.let(Money::edit)?:"0")};var kind by remember {mutableStateOf(original?.loanKind?:"Credit card")};var statement by remember {mutableStateOf(original?.statementDay?.takeIf {it>0}?.toString().orEmpty())};var due by remember {mutableStateOf(original?.dueDay?.takeIf {it>0}?.toString().orEmpty())}
    var more by remember {mutableStateOf(false)}
    var monthly by remember {mutableStateOf(original?.monthlyEnabled?:false)}
    var interest by remember {mutableStateOf(original?.annualRate?:"0")}
    var interestMode by remember {mutableStateOf(original?.interestMode?:"Daily annual")}
    var interestStart by remember {mutableStateOf(original?.interestStart?.takeIf {it.isNotBlank()}?:LocalDate.now().toString())}
    var included by remember {mutableStateOf(original?.included?:true)}
    var tax by remember {mutableStateOf(((original?.interestTaxBps?:0)/100.0).toString())}
    var admin by remember {mutableStateOf(original?.adminFee?.let(Money::edit)?:"0")}
    var card by remember {mutableStateOf(original?.cardFee?.let(Money::edit)?:"0")}
    var posting by remember {mutableStateOf(original?.nextPosting?.takeIf {it.isNotBlank()}?:LocalDate.now().plusMonths(1).withDayOfMonth(1).toString())}
    var icon by remember {mutableStateOf(original?.icon.orEmpty())}
    val saveAction:@Composable ()->Unit={SaveButton(if(original==null)"Create account" else "Save account") {runCatching {
            require(name.isNotBlank()){ "Enter a name" };val statementDay=if(statement.isBlank())0 else statement.toInt();val dueDay=if(due.isBlank())0 else due.toInt();require(statementDay in 0..31 && dueDay in 0..31){"Use days between 1 and 31"}
            vm.saveReviewed(baseAccount.copy(name=name.trim(),type=type,icon=icon,opening=original?.opening?:(Money.parseRoundedRupiah(opening)*(if(type=="Credit")-1 else 1)),provider=provider,creditLimit=Money.parseRoundedRupiah(limit),loanKind=kind,statementDay=statementDay,dueDay=dueDay,monthlyEnabled=monthly && type in listOf("Bank","E-wallet","Savings"),included=included,annualRate=CreditEngine.rate(interest).toPlainString(),interestStart=LocalDate.parse(interestStart).toString(),interestMode=interestMode,monthlyInterest=original?.monthlyInterest?:0,interestTaxBps=tax.replace(',','.').toBigDecimal().multiply(100.toBigDecimal()).intValueExact(),adminFee=Money.parseRoundedRupiah(admin),cardFee=Money.parseRoundedRupiah(card),nextPosting=posting,postingDay=if(original?.nextPosting==posting)original.postingDay else LocalDate.parse(posting).dayOfMonth),reviewId,dismiss)
        }.onFailure {error=it.message}}}
    Form(if(original==null)"New account" else "Edit account",dismiss,fullScreen=true,footer=saveAction) {
        val previewBalance=original?.let {Finance.balance(it,vm.entries.value)}?:runCatching {Money.parseRoundedRupiah(opening)*(if(type=="Credit")-1 else 1)}.getOrDefault(0L)
        ArqPhysicalBankCard(baseAccount.copy(name=name.ifBlank {v6Text("Nama rekening","Account name")},type=type,provider=provider,icon=icon,creditLimit=runCatching {Money.parseRoundedRupiah(limit)}.getOrDefault(0L)),previewBalance,hidden=false,compact=true)
        Caption(v6Text("Pilih bank / e-wallet (opsional)","Choose bank / e-wallet (optional)"))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            BankCardCatalog.bankPresets.forEach {(bankName,bankType)->
                val active=provider.equals(bankName,true) || (provider.isBlank() && name.contains(bankName,true))
                FilterChip(selected=active,onClick={
                    provider=bankName
                    if(original==null){
                        type=bankType
                        if(name.isBlank())name=bankName
                    }
                },label={Text(bankName,fontSize=11.sp)})
            }
        }
        Caption(v6Text("Tema kartu ATM","Card finish"))
        val selectedStyleId=BankCardCatalog.decodeCustomStyle(icon)?:"auto"
        val selectedNetwork=BankCardCatalog.decodeNetwork(icon)
        val selectedLogoTone=BankCardCatalog.decodeLogoTone(icon)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
            FilterChip(selected=selectedStyleId=="auto",onClick={icon=BankCardCatalog.encodeCardMeta("auto",selectedNetwork,selectedLogoTone)},label={Text(v6Text("Otomatis","Auto"),fontSize=11.sp)})
            BankCardCatalog.customStyles.forEach {style->
                val chosen=selectedStyleId==style.id
                Surface(
                    onClick={icon=BankCardCatalog.encodeCardMeta(style.id,selectedNetwork,selectedLogoTone)},
                    shape=androidx.compose.foundation.shape.CircleShape,
                    color=style.startColor,
                    border=BorderStroke(if(chosen)2.dp else 0.75.dp,if(chosen)Lavender else MaterialTheme.colorScheme.outline),
                    modifier=Modifier.size(32.dp)
                ){}
            }
        }
        Caption(v6Text("Logo jaringan kartu","Card network"))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
            CardNetwork.entries.forEach {network->
                FilterChip(
                    selected=selectedNetwork==network,
                    onClick={icon=BankCardCatalog.encodeCardMeta(selectedStyleId,network,selectedLogoTone)},
                    label={Text(v6Text(network.labelId,network.labelEn),fontSize=11.sp)}
                )
            }
        }
        Caption(v6Text("Gaya logo","Logo style"))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
            CardLogoTone.entries.forEach {tone->
                FilterChip(
                    selected=selectedLogoTone==tone,
                    onClick={icon=BankCardCatalog.encodeCardMeta(selectedStyleId,selectedNetwork,tone)},
                    label={Text(v6Text(tone.labelId,tone.labelEn),fontSize=11.sp)}
                )
            }
        }
        Field(R.string.ui_account_name_26dceabe,name,{name=it});Choice(R.string.ui_type_0150b119,type,listOf("Bank","Cash","E-wallet","Savings","Credit","Investment","Other")){type=it}
        if(original==null)Field(if(type=="Credit") "Outstanding debt · IDR" else "Opening balance · IDR",opening,{opening=it})else {
            Caption(R.string.ui_use_reconcile_balance_to_correct_an_existing_balance_b67f6830)
        }
        if(type=="Credit") {
            Field(R.string.ui_provider_6aa77fbe,provider,{provider=it});Choice(R.string.ui_loan_type_7392509f,kind,listOf("Credit card","PayLater","Personal loan","Installment","Other")){kind=it}
            Field(R.string.ui_credit_spending_limit_idr_05705520,limit,{limit=it})
            Caption(R.string.ui_credit_is_a_liability_never_an_asset_purchases_count_as_spendi_b221dd19)
        } else Caption(R.string.ui_start_with_today_s_cleared_balance_record_future_income_when_r_7a0ab23b)
        TextButton({more=!more}){Text(UiCopy.text(if(more)"Fewer details" else "More Details"),fontSize=12.sp)}

        if(more)Toggle(R.string.ui_include_in_net_worth_f1259220,"Controls dashboard totals",included){included=it}
        if(more && type=="Credit") {Field(R.string.ui_statement_day_1_31_804dd4ca,statement,{statement=it});Field(R.string.ui_payment_due_day_1_31_685d4cd8,due,{due=it});Caption(R.string.ui_purchases_follow_this_statement_cycle_due_dates_are_the_first__05e2b493)}
        if(more && type in listOf("Bank","E-wallet","Savings")) {
            Toggle(R.string.ui_monthly_interest_fees_9c235ba6,"Daily-balance interest and monthly account charges",monthly){monthly=it}
            if(monthly) {
                if(interestMode=="Legacy fixed") {Caption("Existing fixed interest: ${DisplayMoney.format(original?.monthlyInterest?:0)} monthly. Kept until you convert it.");TextButton({interestMode="Daily annual"}){Text(UiCopy.key(R.string.ui_use_annual_percentage_bde8235f))}}
                else {Field(R.string.ui_annual_savings_interest_a06f7d11,interest,{interest=it});DateField(R.string.ui_interest_period_starts_7e7a3c8e,interestStart){interestStart=it}}
                Field(R.string.ui_interest_tax_dea78c8f,tax,{tax=it})
                Field(R.string.ui_monthly_admin_fee_idr_9769aa2e,admin,{admin=it});Field(R.string.ui_monthly_card_fee_idr_351fce13,card,{card=it})
                DateField(R.string.ui_next_posting_date_f006819e,posting){posting=it}
                Caption(R.string.ui_interest_sums_daily_closing_balance_annual_rate_365_366_in_lea_c744b082)
            }
        }
        ErrorText(error);
    }
}

@Composable fun BudgetDialog(vm:LedgerViewModel,original:Budget?,dismiss:()->Unit,initialMonth:java.time.YearMonth=java.time.YearMonth.now(),reviewRequestId:String?=null) {
    val reviewId=remember {reviewRequestId?:uid()};val baseBudget=remember(original?.id){original?:Budget()}
    val cats by vm.categories.collectAsState()
    var category by remember {mutableStateOf(original?.category?:"Food & Dining")}
    var amount by remember {mutableStateOf(original?.amount?.let(Money::edit).orEmpty())}
    var month by remember {mutableStateOf(java.time.YearMonth.parse(original?.month?:initialMonth.toString()))}
    var rollover by remember {mutableStateOf(original?.rollover?:false)};var error by remember {mutableStateOf<String?>(null)}
    val saveAction:@Composable ()->Unit={SaveButton {runCatching {vm.saveReviewed(baseBudget.copy(category=category,amount=Money.parseRoundedRupiah(amount),rollover=rollover,month=month.toString()),reviewId,dismiss)}.onFailure {error=it.message}}}
    Form(if(original==null) "Create a budget" else "Adjust budget",dismiss,fullScreen=true,footer=saveAction) {
        Caption(R.string.ui_allocation_month_450f9c80)
        MonthPicker(month,(-6L..0L).map {java.time.YearMonth.now().plusMonths(it)}){month=it}
        Choice(R.string.ui_category_ef14a663,category,cats.filter {it.group=="Expense"}.map {it.name}){category=it}
        Field(R.string.ui_assigned_idr_b142a9b7,amount,{amount=it})
        if(original?.adjustment!=null && original.adjustment!=0L)Caption("Allocation moves this month: ${DisplayMoney.format(original.adjustment)}. These are separate from the amount above.")
        Row(verticalAlignment=Alignment.CenterVertically){Switch(rollover,{rollover=it});Spacer(Modifier.width(12.dp));Text(UiCopy.key(R.string.ui_roll_remaining_money_forward_7a306853))}
        Caption(R.string.ui_this_allocation_belongs_to_the_selected_month_rollover_carries_a5e85d6c)
        Caption(R.string.ui_budgets_track_gross_expenses_returned_money_does_not_increase__4e749ca8)
        ErrorText(error)

        if(original!=null)TextButton({vm.remove(original);dismiss()}){Text(UiCopy.key(R.string.ui_remove_this_month_s_allocation_ea6227cb))}
    }
}
@Composable fun GoalDialog(vm:LedgerViewModel,original:Goal?,dismiss:()->Unit,reviewRequestId:String?=null) {
    val reviewId=remember {reviewRequestId?:uid()};val baseGoal=remember(original?.id){original?:Goal()}
    val accounts by vm.accounts.collectAsState();val savings=accounts.filter {it.type=="Savings"}
    var account by remember {mutableStateOf(original?.account.orEmpty())}
    var name by remember {mutableStateOf(original?.name.orEmpty())};var target by remember {mutableStateOf(original?.target?.let(Money::edit).orEmpty())};var saved by remember {mutableStateOf(original?.saved?.let(Money::edit)?:"0")};var due by remember {mutableStateOf(original?.due?:LocalDate.now().plusYears(1).toString())};var error by remember {mutableStateOf<String?>(null)}
    val saveAction:@Composable ()->Unit={SaveButton {runCatching {require(account.isNotEmpty()){ "Choose a savings account" };vm.saveReviewed(baseGoal.copy(name=name,account=account,target=Money.parseRoundedRupiah(target),saved=Money.parseRoundedRupiah(saved),due=LocalDate.parse(due).toString()),reviewId,dismiss)}.onFailure {error=it.message}}}
    Form(if(original==null)"A new goal" else "Update goal",dismiss,fullScreen=true,footer=saveAction) {
        Field(R.string.ui_what_are_you_saving_for_7ad39613,name,{name=it});Choice(R.string.ui_savings_account_cfd2a733,accounts.find {it.id==account}?.name?:"Choose",savings.map {it.name}){n->account=savings.first {it.name==n}.id}
        Caption(if(savings.isEmpty())"Create a Savings account in Accounts first." else "Choosing this goal in a Savings transaction automatically selects this destination account. Changing it affects future contributions only.")
        Field(R.string.ui_target_idr_4d49bf15,target,{target=it});Field(R.string.ui_starting_amount_idr_6babf89d,saved,{saved=it});DateField(R.string.ui_target_date_ed3b93eb,due){due=it}
        Caption(R.string.ui_starting_amount_preserves_your_existing_progress_new_linked_sa_9c5f5a84)
        ErrorText(error);
        if(original!=null)TextButton({vm.remove(original);dismiss()}){Text(UiCopy.key(R.string.ui_remove_goal_0080f06e))}
    }
}

@Composable fun BillDialog(vm:LedgerViewModel,dismiss:()->Unit,original:Bill?=null) {
    val reviewId=remember {uid()};val baseBill=remember(original?.id){original?:Bill()}
    if(original?.installmentId?.isNotEmpty()==true){InstallmentBillDialog(vm,original,dismiss);return}
    val hidden by vm.hidden.collectAsState()
    if(original?.status=="Paid"){Form(R.string.ui_paid_bill_868fe5cc,dismiss){Text(original.name);Text(visibleMoney(hidden,original.amount));Caption("Paid amount for ${original.due} is preserved. Edit an upcoming bill to change future prices.")};return}
    val accounts by vm.accounts.collectAsState();val cats by vm.categories.collectAsState();val context=androidx.compose.ui.platform.LocalContext.current
    var name by remember {mutableStateOf(original?.name.orEmpty())};var plan by remember {mutableStateOf(original?.plan.orEmpty())};var amount by remember {mutableStateOf(original?.amount?.let(Money::edit).orEmpty())};var account by remember {mutableStateOf(original?.account?:accounts.firstOrNull()?.id.orEmpty())};var category by remember {mutableStateOf(original?.category?:"Utilities & Bills")};var due by remember {mutableStateOf(original?.due?:LocalDate.now().plusDays(1).toString())};var recurrence by remember {mutableStateOf(if(original?.templateId?.isNotEmpty()==true)BillOccurrences.recurrence(vm.templates.value.firstOrNull {it.id==original.templateId},original.due) else original?.recurrence?:"Monthly")};var error by remember {mutableStateOf<String?>(null)};var actions by remember {mutableStateOf(false)};var confirmPay by remember {mutableStateOf(false)};var confirmErase by remember {mutableStateOf(false)}
    val saveAction:@Composable ()->Unit={SaveButton(R.string.ui_save_bill_11135eb2){runCatching {val date=LocalDate.parse(due);vm.saveReviewed(baseBill.copy(name=name,plan=plan,amount=Money.parseRoundedRupiah(amount),account=account,category=category,due=date.toString(),recurrence=recurrence,anchor=if(original!=null&&original.due==due)original.anchor else date.dayOfMonth),reviewId,dismiss)}.onFailure {error=it.message}}}
    Form(if(original==null)"Plan a payment" else "Edit bill",dismiss,fullScreen=true,footer=saveAction) {
        Field(R.string.ui_service_provider_62181892,name,{name=it});Field(R.string.ui_subscription_plan_df3551bc,plan,{plan=it});Field(R.string.ui_amount_idr_a68fbf3c,amount,{amount=it});DateField(R.string.ui_due_date_316bb368,due){due=it}
        Choice(R.string.ui_repeats_f221e3f5,recurrence,listOf("Once","Weekly","Monthly","Yearly")){recurrence=it};Choice(R.string.ui_pay_from_8da1cae8,accounts.find {it.id==account}?.name?:"Choose",accounts.filter {original?.loanAccount.isNullOrEmpty() || it.type!="Credit"}.map {it.name}){n->account=accounts.first {it.name==n}.id};Choice(R.string.ui_category_ef14a663,category,cats.map {it.name}){category=it}
        Caption(if(original?.loanAccount.isNullOrEmpty())"A bill becomes an expense only when you record payment." else "This bill repays recorded loan principal; it does not create a second expense.")
        if(original?.templateId?.isNotEmpty()==true)Caption(R.string.ui_changes_apply_from_this_bill_onward_earlier_paid_amounts_stay__f4691edb)
        ErrorText(error);
        if(original!=null) {
            if(original.status=="Active")OutlinedButton({confirmPay=true},Modifier.fillMaxWidth()){Text(UiCopy.key(R.string.ui_record_payment_1b53bbaf))}
            TextButton({if(original.loanAccount.isNotEmpty()){dismiss();vm.openLoans()}else confirmErase=true}){Text(UiCopy.text(if(original.loanAccount.isNotEmpty())"Manage / delete in Loans" else "Delete bill schedule"))}
            TextButton({actions=!actions}){Text(UiCopy.text(if(actions)"Hide bill actions" else "More bill actions"))}
            if(actions){if(original.status=="Active"){TextButton({vm.skip(original);dismiss()}){Text(UiCopy.key(R.string.ui_skip_this_occurrence_996f8765))};TextButton({vm.save(original.copy(status="Paused"),dismiss)}){Text(UiCopy.key(R.string.ui_pause_schedule_f70ebe03))}}else if(original.status=="Paused")TextButton({vm.save(original.copy(status="Active"),dismiss)}){Text(UiCopy.key(R.string.ui_resume_schedule_a4aa918a))};TextButton({CalendarExport.insert(context,original)}){Text(UiCopy.key(R.string.ui_add_to_calendar_d2a24a03))}}
        }
    }
    if(confirmErase && original!=null)AlertDialog(onDismissRequest={confirmErase=false},title={Text(UiCopy.key(R.string.ui_delete_bill_schedule_93928dab))},text={Text(UiCopy.key(R.string.ui_remove_this_schedule_and_its_unpaid_bills_paid_records_remain__8cd6e42b))},confirmButton={TextButton({vm.deleteBill(original,dismiss);confirmErase=false}){Text(UiCopy.key(R.string.ui_delete_f7083080))}},dismissButton={TextButton({confirmErase=false}){Text(UiCopy.key(R.string.ui_cancel_f3a0284d))}})
    if(confirmPay && original!=null)AlertDialog(onDismissRequest={confirmPay=false},title={Text(UiCopy.key(R.string.ui_record_payment_878e43d6))},text={Text(UiCopy.text("Record ${visibleMoney(hidden,original.amount)} using the saved bill details. Save any edits before paying."))},confirmButton={TextButton({vm.pay(original);confirmPay=false;dismiss()}){Text(UiCopy.key(R.string.ui_confirm_payment_bd6ba5d6))}},dismissButton={TextButton({confirmPay=false}){Text(UiCopy.key(R.string.ui_cancel_f3a0284d))}})
}
