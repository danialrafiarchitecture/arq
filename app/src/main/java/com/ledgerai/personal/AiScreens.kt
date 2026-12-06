package com.ledgerai.personal



import androidx.activity.compose.rememberLauncherForActivityResult

import androidx.activity.result.contract.ActivityResultContracts

import androidx.compose.foundation.*

import androidx.compose.foundation.layout.*

import androidx.compose.foundation.shape.*

import androidx.compose.material3.*

import androidx.compose.runtime.*

import androidx.compose.ui.*

import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip

import androidx.compose.ui.graphics.*

import androidx.compose.ui.input.pointer.pointerInput

import androidx.compose.foundation.gestures.detectTapGestures

import androidx.compose.ui.platform.testTag

import androidx.compose.ui.platform.LocalContext

import androidx.compose.ui.platform.LocalSoftwareKeyboardController

import androidx.compose.ui.text.font.FontWeight

import androidx.compose.ui.unit.*

import kotlinx.coroutines.*

import androidx.room.withTransaction

import java.time.LocalDate

import java.time.YearMonth



data class AiChatMessage(val role:String,val text:String,val proposal:AiProposal?=null,val viewPage:String="",val entryId:String="",val id:String=uid(),val createdAt:Long=System.currentTimeMillis(),val trace:AiFeedbackTrace?=null,val navigationTarget:AgentNavigationTarget?=null,val personalized:Boolean=false)



@OptIn(ExperimentalMaterial3Api::class)

@Composable fun AskArq(vm:LedgerViewModel,page:String,startCamera:Boolean=false,rootNavigation:((String)->Unit)?=null,access:AskArqAccess=AskArqAccess.FULL,sharedDock:Boolean=false,initialTranscript:String?=null,autoSubmitTranscript:Boolean=false,initialPhotoUri:android.net.Uri?=null,initialOcrOverride:String?=null,dismiss:()->Unit) {
    val accountsList by vm.accounts.collectAsState()
    var voiceState by remember {mutableStateOf(VoiceCaptureUiState())}
    var consumedWidgetTranscript by androidx.compose.runtime.saveable.rememberSaveable(initialTranscript) {mutableStateOf(false)}
    var consumedWidgetPhoto by androidx.compose.runtime.saveable.rememberSaveable(initialPhotoUri?.toString()) {mutableStateOf(false)}

    val quickOnly=access==AskArqAccess.WIDGET

    val context=LocalContext.current;val scope=rememberCoroutineScope();val keyboard=LocalSoftwareKeyboardController.current

    val messages by vm.aiChat.collectAsState();val appliedRequests by vm.aiAppliedDrafts.collectAsState();val status by vm.ai.status.collectAsState();val busy by vm.ai.busy.collectAsState()

    var input by androidx.compose.runtime.saveable.rememberSaveable {mutableStateOf("")};val working by vm.aiWorking.collectAsState();var error by remember {mutableStateOf("")};var draft by remember {mutableStateOf<AiProposal?>(null)}

    var camera by androidx.compose.runtime.saveable.rememberSaveable {mutableStateOf(startCamera)};var modelSettings by remember {mutableStateOf(false)};var previewText by remember {mutableStateOf("")};val requestError by vm.aiRequestError.collectAsState()
    var attachmentOpen by remember {mutableStateOf(false)}
    var attachedImport by remember {mutableStateOf(false)}
    var historyOpen by remember {mutableStateOf(false)}
    val sessions by vm.aiSessions.collectAsState()
    var sessionReady by remember {mutableStateOf(!vm.aiUxV2)}
    LaunchedEffect(Unit){if(vm.aiUxV2){runCatching {vm.openChatSession(ensureOpen=true)}.onSuccess {sessionReady=true}.onFailure {error=UiCopy.key(R.string.ui_chat_could_not_be_saved_17f45f1e)}}}
    fun closeChat(){vm.closeChatSession();dismiss()}
    V6ChatHistory(historyOpen,{historyOpen=false},{vm.clearAiChat();historyOpen=false;input=""},sessions,working,{session->
        historyOpen=false;input="";scope.launch {sessionReady=false;runCatching {vm.openChatSession(session.id)}.onSuccess {sessionReady=true}.onFailure {error=UiCopy.key(R.string.ui_chat_could_not_be_saved_17f45f1e)}}
    },{ids,done->vm.deleteChatSessions(ids,done)})

    var inputSource by androidx.compose.runtime.saveable.rememberSaveable {mutableStateOf(InputSource.TEXT)}
    val pendingTranscript by vm.aiTranscriptDraft.collectAsState()
    LaunchedEffect(pendingTranscript){pendingTranscript?.let {input=it;inputSource=InputSource.VOICE;vm.aiTranscriptDraft.value=null}}
    fun ask(text:String,image:ByteArray?=null,audio:ByteArray?=null,displayText:String=text,source:InputSource=if(image!=null)InputSource.PHOTO else inputSource) {

        if(working || !sessionReady || text.isBlank())return

        val personalized=vm.memoryAccessible() && source!=InputSource.PHOTO
        val kind=when(source){InputSource.PHOTO->"photo";InputSource.VOICE->"audio";else->"text"}
        inputSource=InputSource.TEXT
        voiceState=VoiceCaptureUiState()

        keyboard?.hide();vm.aiChat.value=(vm.aiChat.value+AiChatMessage("You",displayText,personalized=personalized,trace=AiFeedbackTrace.capture(vm,page,kind,"input"))).takeLast(24);input="";error=""

        vm.launchAiRequest(captureFailure=true,startImmediately=audio!=null) {

            try {

                val actualText=if(audio!=null)vm.ai.transcribe(audio)else text

                if(audio!=null)vm.aiChat.value=vm.aiChat.value.dropLast(1)+vm.aiChat.value.last().copy(text=actualText)

                val normalized=AgentInput(vm.activeChatSessionId,source=source,rawUserText=if(source==InputSource.PHOTO)displayText else actualText,processingText=actualText,locale=UiCopy.language)
                val result=AgentOrchestrator.respondInput(vm,page,normalized,image){previewText=""}
                if(normalized.sessionId!=vm.activeChatSessionId || personalized && !vm.memoryAccessible())return@launchAiRequest

                if(result.action=="draft_cancel") {

                    vm.aiChat.value=vm.aiChat.value.map {if(it.proposal?.requestId==result.targetId)it.copy(proposal=null,text="Draft dibatalkan")else it}+AiChatMessage("arq.",result.reply,trace=AiFeedbackTrace.capture(vm,page,kind))

                    return@launchAiRequest

                }

                if(result.action=="navigate"){
                    val target=result.navigationTarget
                    if(target!=null){
                        if(vm.openAgentTarget(target)){if(!quickOnly) closeChat()}
                        else vm.aiChat.value=(vm.aiChat.value+AiChatMessage("arq.",v6Text("Catatan ini tidak tersedia di sini.","This record is unavailable here."))).takeLast(24)
                        return@launchAiRequest
                    }
                    if(quickOnly){
                        if(result.targetId=="Transactions"&&result.type in listOf("Expense","Income","Transfer","Savings","Refund"))vm.requestedTransactionType.value=result.type
                        else vm.aiChat.value=(vm.aiChat.value+AiChatMessage("arq.",v6Text("Kamu bisa bertanya, scan, dan menyimpan transaksi setelah review di sini. Buka aplikasi utama untuk menu lainnya.","You can ask, scan, and save reviewed transactions here. Open the main app for other menus."))).takeLast(24)
                    }
                    else {vm.aiChat.value=(vm.aiChat.value+AiChatMessage("arq.","Membuka ${result.targetId}",viewPage=result.targetId,trace=AiFeedbackTrace.capture(vm,page,kind))).takeLast(24);vm.requestedTransactionType.value=result.type.takeIf {it in listOf("Expense","Income","Transfer","Savings","Refund")};vm.requestedPage.value=result.targetId;closeChat()}
                    return@launchAiRequest
                }

                val proposal=result.let {if(it.action=="transaction")it.copy(requestId=it.requestId.ifBlank {if(image!=null)java.util.UUID.nameUUIDFromBytes(image).toString()else uid()})else it}

                val permission=when(proposal.action){"transaction","reward_received"->"aiCapture";"transaction_edit","transaction_delete","bill_new","bill_edit","bill_settle","loan_edit","budget","budget_plan","goal","rule"->"aiEdits";else->"aiInsights"}

                require(vm.prefs.getBoolean(permission,true)){"Enable this skill in AI Settings"}

                val response=if(proposal.action=="answer")proposal.reply.ifBlank {"Try asking about this month's spending."}else if(proposal.reply.trim().endsWith('?'))proposal.reply else if(proposal.action=="transaction")""else proposal.reply.ifBlank {v6Text("Perubahan siap dicek.","Ready for review.")}

                if(proposal.action in setOf("transaction","budget_plan")&&proposal.requestId.isNotBlank()) {
                    if(proposal.action=="budget_plan" && proposal.budgetPlan!=null) {
                        BudgetPlanRepository(vm.db).stage(proposal.requestId,proposal.budgetPlan,vm.envelope.value)
                        vm.aiConversation.budgetReviewId=proposal.requestId
                    }
                    vm.aiChat.value=vm.aiChat.value.map {old->if(old.proposal?.requestId==proposal.requestId)old.copy(proposal=null,text=v6Text("Draft diperbarui di bawah","Draft updated below"))else old}
                }

                vm.aiChat.value=(vm.aiChat.value+AiChatMessage("arq.",response,proposal.takeIf {it.action!="answer"},viewPage=if(proposal.action=="answer")proposal.viewPageForTools else "",trace=AiFeedbackTrace.capture(vm,page,kind),navigationTarget=proposal.navigationTarget,personalized=personalized)).takeLast(24)

            } finally {previewText=""}

        }

    }

    suspend fun readPhoto(uri:android.net.Uri,ocrOverride:String?=null) {

        try {

            if(vm.ai.model.multimodal&&vm.ai.installed()){
                val bytes=ReceiptInput.imageBytes(context,uri)
                val prompt=if(ocrOverride.isNullOrBlank())"Analyze this receipt image directly. Prepare a transaction draft; unknown fields stay empty for review." else "Analyze this receipt image directly using the user-verified OCR text as reference. Unknown fields stay empty for review.\nVERIFIED OCR: ${ocrOverride.take(2000)}"
                ask(prompt,bytes,displayText=UiCopy.key(R.string.ui_receipt_photo_ebba685e),source=InputSource.PHOTO)
            }

            else {
                val text=ocrOverride?.takeIf {it.isNotBlank()}?:ReceiptInput.ocr(context,uri)
                if(vm.ai.installed()) {
                    ask(text,displayText=UiCopy.key(R.string.ui_receipt_photo_ebba685e),source=InputSource.PHOTO)
                } else {
                    val parsed=ReceiptParser.parse(text,"",vm.rules.value)
                    val proposal=AiProposal(action="transaction",type="Expense",amount=if(parsed.amount>0L)Money.edit(parsed.amount)else "",merchant=parsed.merchant,category=parsed.category,date=parsed.date,requestId=uid(),reply=v6Text("Periksa nominal, akun pembayaran, kategori, dan tanggal sebelum menyimpan.","Check amount, funding account, category, and date before saving."))
                    vm.aiChat.value=(vm.aiChat.value+AiChatMessage("You",UiCopy.key(R.string.ui_receipt_photo_ebba685e))+AiChatMessage("arq.",v6Text("Teks struk dibaca offline via OCR (model AI belum terpasang). Periksa draft di bawah.","Receipt read offline via OCR (AI model not installed). Review the draft below."),proposal=proposal)).takeLast(24)
                }
            }

        } finally {TemporaryMedia.deleteCapture(context,uri)}

    }

    LaunchedEffect(sessionReady,working,initialTranscript,initialPhotoUri) {
        if(!sessionReady || working)return@LaunchedEffect
        val text=initialTranscript?.trim().orEmpty()
        if(text.isNotBlank() && !consumedWidgetTranscript) {
            consumedWidgetTranscript=true
            if(autoSubmitTranscript)ask(text,source=InputSource.VOICE) else {input=text;inputSource=InputSource.VOICE}
            return@LaunchedEffect
        }
        val uri=initialPhotoUri
        if(uri!=null && !consumedWidgetPhoto) {
            consumedWidgetPhoto=true
            runCatching {readPhoto(uri,initialOcrOverride)}.onFailure {error=it.message?:v6Text("Foto belum terbaca","Could not read receipt photo")}
        }
    }

    val photo=rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()){uri->if(uri!=null)scope.launch {

        try {readPhoto(uri)}catch(e:Exception){error=e.message?:"Foto belum terbaca"}

    }}

    DisposableEffect(Unit){vm.aiChatActive.value=true;onDispose {vm.aiChatActive.value=false}}

    androidx.activity.compose.BackHandler {closeChat()}

        val overlayBlur by androidx.compose.animation.core.animateDpAsState(if(historyOpen||attachmentOpen)5.dp else 0.dp,androidx.compose.animation.core.tween(if(LocalV6ReduceMotion.current)0 else 280,easing=V6Ease),label="Ask overlay blur")
        Surface(Modifier.fillMaxSize().blur(overlayBlur).testTag("ask-arq-fullscreen").pointerInput(Unit){detectTapGestures(onTap={})},color=MaterialTheme.colorScheme.background) {

        Box(Modifier.fillMaxSize()) {

        V6AskAurora(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(480.dp))
        V6EdgeFade(true,Modifier.align(Alignment.TopCenter).fillMaxWidth().height(WindowInsets.statusBars.asPaddingValues().calculateTopPadding()+98.dp))

        Column(Modifier.widthIn(max=720.dp).fillMaxHeight().fillMaxWidth().align(Alignment.TopCenter).statusBarsPadding().padding(bottom=v6BottomClearance()),verticalArrangement=Arrangement.Top) {

            Row(Modifier.fillMaxWidth().padding(horizontal=24.dp).padding(top=26.dp).height(52.dp),verticalAlignment=Alignment.CenterVertically){
                IconButton({keyboard?.hide();historyOpen=true},enabled=!working){Icon(ArqIcons.Menu,UiCopy.key(R.string.ui_chat_history_4eb5e2b6))}
                Spacer(Modifier.weight(1f))
                if(messages.isNotEmpty())Text("Ask arq.",fontSize=17.sp,fontWeight=FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                if(!quickOnly)IconButton({modelSettings=true}){Icon(CoolIcons.Settings,UiCopy.key(R.string.ui_local_ai_d1c4d455))}
                if(rootNavigation==null)IconButton({closeChat()}){Icon(CoolIcons.Close,UiCopy.key(R.string.ui_close_ask_arq_a9c746ef))}
            }

            val scroll=androidx.compose.foundation.lazy.rememberLazyListState();LaunchedEffect(messages.size,working){if(messages.isNotEmpty())scroll.animateScrollToItem(messages.size.coerceAtMost(scroll.layoutInfo.totalItemsCount-1).coerceAtLeast(0))}

            androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(1f).v6FooterFade().padding(horizontal=24.dp).testTag(if(sessionReady)"ask-chat-scroll"else"ask-chat-opening"),state=scroll,contentPadding=PaddingValues(top=24.dp,bottom=48.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {

                item {

                if(sessionReady&&messages.isEmpty()&&!working)V6AskLanding {input=it}

                }

                items(
                    count=if(sessionReady)messages.size else 0,
                    key={index->messages[index].id},
                    contentType={index->messages[index].role}
                ) {index->
                    val message=messages[index]
                    val isUser=message.role=="You"
                    val dark=MaterialTheme.colorScheme.background==Color.Black
                    if(isUser){
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){
                            Surface(
                                shape=RoundedCornerShape(22.dp,22.dp,6.dp,22.dp),
                                color=if(dark)Color(0xFF1F211C) else MaterialTheme.colorScheme.surfaceVariant,
                                border=BorderStroke(.5.dp,if(dark)Color.White.copy(alpha=.07f) else MaterialTheme.colorScheme.outline.copy(alpha=.65f)),
                                modifier=Modifier.widthIn(max=310.dp)
                            ){
                                Column(Modifier.padding(horizontal=16.dp,vertical=12.dp)){
                                    if(message.text.isNotBlank())ArqChatText(message.text)
                                }
                            }
                        }
                    } else {
                        Column(Modifier.fillMaxWidth().padding(vertical=4.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
                                Image(androidx.compose.ui.res.painterResource(R.drawable.arq_mark),"arq.",Modifier.size(16.dp))
                                Text("arq.",fontSize=12.sp,letterSpacing=.3.sp,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.primary)
                            }
                            if(message.text.isNotBlank())ArqChatText(DisplayMoney.prose(UiCopy.text(message.text)))
                            if(message.viewPage.isNotBlank()&&(!quickOnly||message.entryId.isNotBlank()))TextButton({
                                val target=message.navigationTarget
                                if(target!=null) scope.launch { if(vm.openAgentTarget(target))closeChat() else error=v6Text("Catatan sudah tidak tersedia.","This record is no longer available.") }
                                else {if(message.entryId.isNotBlank())vm.openEntry(message.entryId)else vm.requestedPage.value=message.viewPage;if(!quickOnly)closeChat()}
                            },contentPadding=PaddingValues(horizontal=8.dp,vertical=2.dp)){Text(UiCopy.key(R.string.ui_view_eb22309a))}
                            message.proposal?.let {p->
                                Surface(
                                    shape=RoundedCornerShape(22.dp),
                                    color=MaterialTheme.colorScheme.surface,
                                    border=BorderStroke(.5.dp,if(dark)Color.White.copy(alpha=.08f) else MaterialTheme.colorScheme.outline.copy(alpha=.7f)),
                                    modifier=Modifier.fillMaxWidth()
                                ){
                                    Box(Modifier.padding(14.dp)){
                                        if(p.requestId.isNotBlank()&&p.requestId in appliedRequests)Text(UiCopy.key(R.string.ui_saved_b9cffa9b),color=MaterialTheme.colorScheme.primary)
                                        else if(p.action=="transaction")InlineTransactionDraft(vm,p)
                                        else if(p.action=="bill_settle")BillPaymentReview(vm,p,{},inline=true)
                                        else TextButton({draft=p}){Text(UiCopy.text(if(p.action=="search")"Lihat transaksi"else"Lihat perubahan"))}
                                    }
                                }
                            }
                            if(!message.personalized)AiFeedbackButtons(vm,AiFeedbackRecord.capture(messages,index))
                        }
                    }







                }

                item {if(working)V6ThinkingIndicator {vm.cancelAiRequest()}

                if(error.isNotBlank())ErrorText(error);if(requestError.isNotBlank())ErrorText(requestError)}

            }

            Column(Modifier.fillMaxWidth().padding(horizontal=24.dp)){
                V6VoiceStatusBar(voiceState)
                V6AskComposer(input,{input=it},{attachmentOpen=true},{camera=true},{ask(input)},{vm.cancelAiRequest()},working){
                    AiVoiceInput(!working,nativeAudio=vm.ai.model.multimodal,coordinator=vm.asr,accounts=accountsList,onText={voiceState=VoiceCaptureUiState();input=it;inputSource=InputSource.VOICE},onAudio={bytes->vm.launchAiRequest {vm.aiTranscriptDraft.value=vm.ai.transcribe(bytes)}},onError={error=it},onUiStateChanged={voiceState=it})
                }
            }
            Spacer(Modifier.height(16.dp))
            if(!quickOnly&&WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current)==0)if(sharedDock)Spacer(Modifier.height(64.dp))else Box(Modifier.fillMaxWidth().padding(horizontal=16.dp).testTag("ask-footer-dock"),contentAlignment=Alignment.Center){V6Dock("Assistant"){route->if(route!="Assistant"){closeChat();if(rootNavigation!=null)rootNavigation(route)else vm.requestedPage.value=route}}}

        }

    }

    }

    if(attachmentOpen)Form(v6Text("Tambahkan","Attach"),{attachmentOpen=false}){
        V6Link(v6Text("Gambar","Image"),ArqIcons.PhotoLibrary){attachmentOpen=false;photo.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))}
        V6Link(v6Text("Scan struk","Scan receipt"),CoolIcons.Camera){attachmentOpen=false;camera=true}
        V6Link(v6Text("CSV, Excel atau PDF","CSV, Excel or PDF"),CoolIcons.File){attachmentOpen=false;if(quickOnly)attachedImport=true else {vm.requestedPage.value="Import";closeChat()}}
    }
    if(attachedImport)Form(v6Text("Impor ke Ask arq.","Import into Ask arq."),{attachedImport=false},fullScreen=true){SmartImportScreen(vm)}
    if(camera)ReceiptCamera(dismiss={camera=false},onCapturedWithOcr={uri,editedOcr->camera=false;scope.launch {try {readPhoto(uri,editedOcr)}catch(e:Exception){error=e.message.orEmpty()}}},captured={uri->camera=false;scope.launch {try {readPhoto(uri)}catch(e:Exception){error=e.message.orEmpty()}}})

    if(modelSettings)Form(R.string.ui_local_ai_d1c4d455,{modelSettings=false}){V6AiSettingsHome(vm){route->modelSettings=false;vm.requestedPage.value=route;closeChat()}}

    draft?.let {AiActionReview(vm,it){draft=null}}

}



@Composable fun AiActionReview(vm:LedgerViewModel,p:AiProposal,dismiss:()->Unit) {
    key(p){AiActionReviewContent(vm,p,dismiss)}
}

@Composable private fun AiActionReviewContent(vm:LedgerViewModel,p:AiProposal,dismiss:()->Unit) {
    val reviewRequest=remember(p){p.requestId.ifBlank {uid()}}

    val accounts by vm.accounts.collectAsState();val bills by vm.bills.collectAsState();val plans by vm.installments.collectAsState();val rewards by vm.rewards.collectAsState()

    val entries by vm.entries.collectAsState();val hidden by vm.hidden.collectAsState()

    val actionError by vm.actionError.collectAsState();LaunchedEffect(p){vm.actionError.value=null};actionError?.takeUnless {vm.aiUxV2}?.let {problem->AlertDialog(onDismissRequest={vm.actionError.value=null},title={Text(UiCopy.key(R.string.ui_check_your_review_3dad957a))},text={Text(problem)},confirmButton={TextButton({vm.actionError.value=null}){Text(UiCopy.key(R.string.ui_continue_editing_061dbc3d))}})}

    when(p.action) {

        "transaction"->AiTransactionReview(vm,p,dismiss)

        "transaction_edit"->{val original=entries.firstOrNull {it.id==p.targetId};val plan=plans.firstOrNull {it.originEntry==p.targetId||bills.any {b->b.id==original?.billId&&b.installmentId==it.id}}

            if(plan!=null)Form(R.string.ui_linked_installment_595a2178,dismiss){Text(plan.name);SaveButton(R.string.ui_open_payment_plan_999c215b){vm.openLoanPlan(plan.id);dismiss()}}

            else if(original!=null)TransactionDialog(vm,original.copy(type=p.type,amount=if(p.amount.isBlank())original.amount else runCatching {Money.parse(p.amount)}.getOrDefault(original.amount),merchant=p.merchant.ifBlank {original.merchant},account=AiSkills.account(p.account,accounts)?.id?:original.account,destination=p.destination.ifBlank {original.destination},date=p.date.ifBlank {original.date},transferFee=runCatching {Money.parse(p.fee)}.getOrDefault(original.transferFee),category=p.category.ifBlank {original.category}),dismiss,onSaved={updated->vm.aiConversation.saved(updated,accounts);vm.aiLastEntryId=updated.id;vm.aiChat.value=(vm.aiChat.value+AiChatMessage("arq.","Updated · ${updated.merchant}",viewPage="Transactions",entryId=updated.id)).takeLast(24)},reviewRequestId=reviewRequest,reviewProposal=p,expectedOriginal=original)

            else Form(R.string.ui_transaction_unavailable_e205a3de,dismiss){Text(UiCopy.key(R.string.ui_this_record_was_removed_refresh_your_request_7774059e))}}

        "transaction_delete"->{val original=entries.firstOrNull {it.id==p.targetId};val plan=plans.firstOrNull {it.originEntry==p.targetId||bills.any {b->b.id==original?.billId&&b.installmentId==it.id}}

            Form(if(plan!=null)"Linked installment"else"Delete transaction",dismiss){if(original!=null){EntryRow(original,accounts,hidden){};if(plan!=null)SaveButton(R.string.ui_open_payment_plan_999c215b){vm.openLoanPlan(plan.id);dismiss()}else SaveButton(R.string.ui_confirm_deletion_6adcbfc2){vm.deleteReviewed(original,reviewRequest){vm.aiLastEntryId="";vm.aiChat.value=vm.aiChat.value+AiChatMessage("arq.","Transaction deleted",viewPage="Transactions");dismiss()}}}else Text(UiCopy.key(R.string.ui_this_record_was_removed_b74c2f73))}}



        "loan_edit"->{val plan=plans.firstOrNull {it.id==p.targetId}
            if(plan!=null) {
                val result=runCatching {PlanReviewBinding.prepare(p,plan,accounts,bills)}
                val review=result.getOrNull()
                if(review!=null)InstallmentDialog(vm,review.plan,dismiss,reviewRequestId=reviewRequest,firstUnpaidDue=review.firstUnpaidDue,retainAmounts=review.retainAmounts)
                else Form("Edit payment plan",dismiss){ErrorText(result.exceptionOrNull()?.message);SaveButton(R.string.ui_open_payment_plan_999c215b){vm.openLoanPlan(plan.id);dismiss()}}
            } else Form(R.string.ui_choose_a_plan_8f55eca5,dismiss){plans.filter {it.status=="Active"}.forEach {row->TextButton({dismiss();vm.openLoanPlan(row.id)}){Text(row.name)}}}}

        "bill_edit"->AiBillReview(vm,p,dismiss)

        "bill_new"->AiNewBillReview(vm,p,dismiss)
        "bill_settle"->BillPaymentReview(vm,p,dismiss)

        "reward_received"->{val reward=rewards.firstOrNull {it.id==p.targetId && it.status=="Pending"};if(reward!=null)RewardReview(vm,reward,dismiss,p)else Form(R.string.ui_pending_cashback_3d2e6326,dismiss){rewards.filter {it.status=="Pending"}.forEach {row->Text("${row.merchant} · ${DisplayMoney.format(row.amount)}")};Caption(R.string.ui_specify_which_reward_has_arrived_e5a6ecff)}}

        "budget_plan"->p.budgetPlan?.let {BudgetPlanReview(vm,p.requestId,it,dismiss)}

        "budget"->{val month=runCatching {YearMonth.parse(p.date.take(7)).toString()}.getOrDefault(vm.aiPeriod("Monthly Budgets").toString());BudgetDialog(vm,vm.budgets.value.firstOrNull {it.category==p.category&&it.month==month}?.copy(amount=runCatching {Money.parse(p.amount)}.getOrDefault(0))?:Budget(id=reviewRequest,category=p.category,month=month,amount=runCatching {Money.parse(p.amount)}.getOrDefault(0)),dismiss,reviewRequestId=reviewRequest)}

        "goal"->GoalDialog(vm,(vm.goals.value.firstOrNull {it.id==p.targetId}?:Goal(id=reviewRequest,name=p.merchant)).let {if(p.amount.isBlank())it else it.copy(target=runCatching {Money.parse(p.amount)}.getOrDefault(0))},dismiss,reviewRequestId=reviewRequest)

        "rule"->Form(R.string.ui_review_merchant_rule_6629020c,dismiss){Text("${p.merchant} → ${p.category}");SaveButton(R.string.ui_apply_f5d5c12a){vm.saveReviewed(Rule(id=vm.rules.value.firstOrNull {Taxonomy.normalized(it.contains)==Taxonomy.normalized(p.merchant)}?.id?:reviewRequest,contains=p.merchant,category=Taxonomy.canonical(p.category)),reviewRequest,dismiss)}}

        "search"->Form(R.string.ui_matching_transactions_b22a0063,dismiss){val matches=FinancialAgent.search(entries,p.query);val rows=matches.take(30);Caption("${matches.size} matching transactions");rows.forEach {row->EntryRow(row,accounts,hidden){dismiss();vm.openEntry(row.id)}};if(rows.isEmpty())Caption(R.string.ui_no_matching_records_edae9d99)}

        else->Form(R.string.ui_review_11cd067b,dismiss){Text(p.reply)}

    }

}



@Composable fun AiNewBillReview(vm:LedgerViewModel,p:AiProposal,dismiss:()->Unit) {

    val accounts by vm.accounts.collectAsState();val categories by vm.categories.collectAsState()

    var name by remember {mutableStateOf(p.merchant)};var amount by remember {mutableStateOf(p.amount)};var account by remember {mutableStateOf(p.account)};var due by remember {mutableStateOf(p.date)};var recurrence by remember {mutableStateOf(p.type.takeIf {it in listOf("Once","Monthly","Yearly","Weekly")}?:"Once")};var category by remember {mutableStateOf(p.category)};var error by remember {mutableStateOf<String?>(null)};val id=remember(p.requestId,account){if(p.externalId.isBlank())p.requestId.ifBlank {uid()}else java.util.UUID.nameUUIDFromBytes("bill|$account|${p.externalId}".toByteArray()).toString()}

    var repeatDay by remember {mutableStateOf((p.recurrenceDay?:runCatching {LocalDate.parse(due).dayOfMonth}.getOrNull())?.toString().orEmpty())}
    Form(R.string.ui_review_bill_b0f9d59b,dismiss){Field(R.string.ui_service_7917bc47,name,{name=it});Field(R.string.ui_amount_idr_a68fbf3c,amount,{amount=it});DateField(R.string.ui_due_date_316bb368,due){due=it;repeatDay=LocalDate.parse(it).dayOfMonth.toString()};Choice(R.string.ui_repeats_f221e3f5,recurrence,listOf("Once","Monthly","Yearly","Weekly")){recurrence=it};if(recurrence=="Monthly")Field(R.string.ui_monthly_due_day_fd09f315,repeatDay,{repeatDay=it;it.toIntOrNull()?.takeIf {day->day in 1..31}?.let {day->if(due.isBlank())due=ExplicitFinancialTerms.nextDue(day,LocalDate.now()).toString()else {val m=YearMonth.from(LocalDate.parse(due));due=m.atDay(minOf(day,m.lengthOfMonth())).toString()}}});Choice(R.string.ui_pay_from_8da1cae8,accounts.firstOrNull {it.id==account}?.name.orEmpty(),accounts.map {it.name}){n->account=accounts.first {it.name==n}.id};Choice(R.string.ui_category_ef14a663,category,categories.filter {it.group=="Expense"}.map {it.name}){category=it};ErrorText(error);SaveButton(R.string.ui_apply_f5d5c12a){runCatching {require(due.isNotBlank()){"Choose a due date"};val bill=Bill(id=id,name=name,amount=Money.parse(amount),account=account,due=LocalDate.parse(due).toString(),category=category,recurrence=recurrence,anchor=if(recurrence=="Monthly")repeatDay.toInt().also {require(it in 1..31)}else LocalDate.parse(due).dayOfMonth);require(vm.templates.value.none {it.id==id}&&vm.bills.value.none {it.id==id||it.name.equals(name,true)&&it.account==account&&it.due==due}){"A matching bill exists"};vm.saveReviewed(bill,p.requestId.ifBlank {"bill-import-$id"}){vm.aiChat.value=(vm.aiChat.value+AiChatMessage("arq.","Bill added · ${bill.name}",viewPage="Bills")).takeLast(24);dismiss()}}.onFailure {error=it.message}}}

}



@Composable fun LegacyRewardsScreen(vm:LedgerViewModel) {

    val rewards by vm.rewards.collectAsState();val sources by vm.entries.collectAsState();val available=rewards.filter {it.status=="Pending"&&sources.any {entry->entry.id==it.entryId}};var selected by remember {mutableStateOf<PendingReward?>(null)};val hidden by vm.hidden.collectAsState()

    PageTitle(R.string.ui_cashback_6533695a,"Pending rewards")

    available.forEach {reward->Surface(onClick={selected=reward},shape=RoundedCornerShape(24.dp),color=MaterialTheme.colorScheme.surface){Row(Modifier.fillMaxWidth().padding(18.dp)){Text(reward.merchant,Modifier.weight(1f));Text(visibleMoney(hidden,reward.amount))}}}

    if(available.isEmpty())Caption(R.string.ui_no_pending_cashback_5b7eb98e)

    selected?.let {RewardReview(vm,it,{selected=null})}

}



@Composable fun AiTransactionReview(vm:LedgerViewModel,p:AiProposal,dismiss:()->Unit,inline:Boolean=false) {

    val accounts by vm.accounts.collectAsState();val categories by vm.categories.collectAsState();val keyboard=LocalSoftwareKeyboardController.current

    val proposed=remember(p){runCatching {AiSkills.entry(p,accounts,vm.rules.value)}.getOrDefault(Entry(account="",amount=0,merchant=p.merchant,method="ai_review"))}

    var type by remember {mutableStateOf(proposed.type)};var amount by remember {mutableStateOf(if(proposed.amount>0)Money.edit(proposed.amount)else "")};var merchant by remember {mutableStateOf(proposed.merchant)};var account by remember {mutableStateOf(proposed.account)};var destination by remember {mutableStateOf(proposed.destination)};var category by remember {mutableStateOf(proposed.category)};var date by remember {mutableStateOf(proposed.date)}

    var rememberCategory by remember {mutableStateOf(false)}

    var splits by remember {mutableStateOf(p.splits)};var splitDetails by remember {mutableStateOf(p.splits.isNotEmpty())}

    var term by remember {mutableStateOf(p.months.coerceAtLeast(1).toString())};var method by remember {mutableStateOf(p.interestMethod.takeIf {it in CreditEngine.methods}.orEmpty())};var rate by remember {mutableStateOf(p.rate.ifBlank {"0"})};var interest by remember {mutableStateOf("0")};var source by remember {mutableStateOf("")};var cashback by remember {mutableStateOf(p.cashbackPercent)};var fee by remember {mutableStateOf(p.fee)};var installmentOn by remember {mutableStateOf(p.months>0)};var error by remember {mutableStateOf<String?>(null)};var saving by remember {mutableStateOf(false)}

    val loan=accounts.firstOrNull {it.id==account && it.type=="Credit"}

    var firstDue by remember(account,date){mutableStateOf(runCatching {loan?.let {CreditEngine.cycle(LocalDate.parse(date),it.statementDay,it.dueDay).due}?:LocalDate.parse(date).plusMonths(1)}.getOrDefault(LocalDate.now().plusMonths(1)).toString())}

    var details by remember {mutableStateOf(!inline||amount.isBlank()||account.isBlank()||merchant.isBlank()||(type in SavingsTransfers.movementTypes&&destination.isBlank()))}

    val goals by vm.goals.collectAsState()

    val savingsType=SavingsTransfers.classify(proposed.copy(type=type,account=account,destination=destination),accounts)

    val savingsAccount=if(savingsType=="Savings")destination else if(savingsType=="Savings withdrawal")account else ""

    val matchingGoals=goals.filter {savingsAccount.isNotBlank()&&it.account==savingsAccount}

    var selectedGoal by remember(savingsAccount){mutableStateOf(matchingGoals.singleOrNull()?.id.orEmpty())}

    val content:@Composable ColumnScope.()->Unit = {

        if(inline)Caption(R.string.ui_draft_not_saved_c98d69fc)

        if(p.reply.trim().endsWith('?'))Caption(p.reply)

        if(!inline||details)Choice(R.string.ui_type_0150b119,type,listOf("Expense","Income","Refund","Transfer","Savings","Savings withdrawal","Borrow","Repay","Lend","Collect")){type=it}

        if(inline&&type in listOf("Expense","Income","Refund"))Caption(UiCopy.text(category))

        if(inline)Text(UiCopy.text(when(savingsType){"Transfer"->"Transfer";"Income"->"Pemasukan";"Savings"->"Tabungan";"Savings withdrawal"->"Penarikan tabungan";else->"Pengeluaran"}),style=MaterialTheme.typography.titleMedium)

        if(inline&&!details) {
            Text(merchant,fontSize=18.sp,fontWeight=FontWeight.Bold)
            Text(runCatching {DisplayMoney.format(Money.parse(amount))}.getOrDefault("—"),fontSize=30.sp,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary)
            Caption(accounts.firstOrNull {it.id==account}?.name.orEmpty()+(if(type in SavingsTransfers.movementTypes)" → "+accounts.firstOrNull {it.id==destination}?.name.orEmpty()else "")+" · "+date)
        } else {
            Field(R.string.ui_transaction_name_7e8a4e72,merchant,{merchant=it});Field(R.string.ui_amount_idr_a68fbf3c,amount,{amount=it});Choice(if(type=="Transfer")"Dari"else"Akun",accounts.firstOrNull {it.id==account}?.name.orEmpty(),accounts.map {it.name}){name->account=accounts.first {it.name==name}.id}
        }

        if(!inline||details)DateField(R.string.ui_date_48d609ff,date){date=it}

        if(type in SavingsTransfers.movementTypes){if(!inline||details){Choice(R.string.ui_to_c484f65b,accounts.firstOrNull {it.id==destination}?.name.orEmpty(),accounts.filter {it.id!=account}.map {it.name}){name->destination=accounts.first {it.name==name}.id};Field(R.string.ui_admin_fee_idr_4720131c,fee,{fee=it})}else if(runCatching {Money.parse(fee)>0}.getOrDefault(false))Caption(UiCopy.key(R.string.ui_admin_fee_922f94ea)+" "+DisplayMoney.format(Money.parse(fee)))}

        if(matchingGoals.size>1)Choice(R.string.ui_worth_saving_for_929a6497,matchingGoals.firstOrNull {it.id==selectedGoal}?.name.orEmpty(),matchingGoals.map {it.name}){name->selectedGoal=matchingGoals.first {it.name==name}.id}

        if(!inline||details)Choice(R.string.ui_category_ef14a663,category,categories.filter {it.group==if(type=="Income")"Income"else"Expense"}.map {it.name}){category=it}

        if((!inline||details||p.months>0||cashback!="0")&&(type=="Expense" || type=="Borrow")) {

            if(loan!=null || type=="Borrow"){Row(verticalAlignment=Alignment.CenterVertically){Text(UiCopy.key(R.string.ui_installments_429aac03),Modifier.weight(1f));Switch(installmentOn,{installmentOn=it})};if(installmentOn)InstallmentFields(accounts,term,{term=it},interest,{interest=it},firstDue,{firstDue=it},source,{source=it},runCatching {Money.parse(amount)}.getOrDefault(0),method,{method=it},rate,{rate=it})}

            if(type=="Expense"){Field(R.string.ui_pending_cashback_a8844f57,cashback,{cashback=it});val estimate=runCatching {AiSkills.reward(Money.parse(amount),cashback)}.getOrDefault(0);if(estimate>0)Caption("${DisplayMoney.format(estimate)} · pending")}

        }

        if((!inline||details)&&type=="Expense") {Row(verticalAlignment=Alignment.CenterVertically){Checkbox(rememberCategory,{rememberCategory=it});Text(UiCopy.key(R.string.ui_remember_merchant_category_27a99d08))};TextButton({splitDetails=!splitDetails}){Text(UiCopy.text(if(splitDetails)"Hide category splits"else"Category splits"))};if(splitDetails){splits.forEachIndexed {index,row->Choice("Category ${index+1}",row.category,categories.filter {it.group=="Expense"}.map {it.name}){name->splits=splits.mapIndexed {i,item->if(i==index)item.copy(category=name)else item}};Field("Split amount ${index+1} · IDR",row.amount,{value->splits=splits.mapIndexed {i,item->if(i==index)item.copy(amount=value)else item}});TextButton({splits=splits.filterIndexed {i,_->i!=index}}){Text(UiCopy.key(R.string.ui_remove_split_b9855193))}};if(splits.size<12)TextButton({splits=splits+AiSplit(category)}){Text(UiCopy.key(R.string.ui_add_split_f3cec34c))}}}

        if(inline)TextButton({details=!details}){Text(UiCopy.text(if(details)"Ringkas"else"Sesuaikan"))};ErrorText(error)

        Button(onClick={runCatching {val finalId=if(p.externalId.isBlank())proposed.id else java.util.UUID.nameUUIDFromBytes("transaction|$account|${p.externalId}".toByteArray()).toString();require((p.externalId.isBlank()&&p.requestId.isBlank())||vm.entries.value.none {it.id==finalId}){"This imported reference already exists"};val entry=proposed.copy(id=finalId,type=type,amount=Money.parse(amount),merchant=merchant.trim(),account=account,destination=if(type in SavingsTransfers.movementTypes)destination else "",goalId=selectedGoal,category=category,date=date,transferFee=if(type in SavingsTransfers.movementTypes)Money.parse(fee)else 0,splits=if(type=="Expense")splits.joinToString(";"){"${it.category}|${it.amount}"}else "");require(splits.all {part->categories.any {it.name==part.category}}){"Choose existing split categories"};Finance.validate(entry,accounts);if(entry.type in listOf("Expense","Income","Refund"))require(categories.any {it.name==entry.category}){"Choose an existing category"};val draft=if(installmentOn && (loan!=null||type=="Borrow"))InstallmentDraft(term.toInt(),Money.parse(interest),LocalDate.parse(firstDue),source,method,rate)else null;val reward=if(type=="Expense")AiSkills.reward(entry.amount,cashback)else 0;saving=true;vm.saveReviewed(entry,p.requestId.ifBlank {entry.id},installment=draft,pendingCashback=reward,rememberCategory=rememberCategory,proposal=p){keyboard?.hide();vm.aiConversation.saved(entry,accounts);vm.aiLastEntryId=entry.id;vm.aiAppliedDrafts.value=vm.aiAppliedDrafts.value+entry.id;vm.aiChat.value=(vm.aiChat.value+AiChatMessage("arq.","Tersimpan · ${entry.merchant.ifBlank {entry.type}}",viewPage="Transactions",entryId=entry.id)).takeLast(24);dismiss()}}.onFailure {error=it.message}},enabled=!saving,modifier=Modifier.fillMaxWidth(),shape=CircleShape){Text(UiCopy.text(if(saving)"Menyimpan…"else if(inline)"Simpan transaksi"else"Apply"))}

        val message by vm.message.collectAsState();LaunchedEffect(message){if(saving && message!=null){saving=false;if(inline||!vm.aiUxV2)error=message;vm.message.value=null}}

    }

    AdaptiveReviewSheet(UiCopy.original(R.string.ui_review_with_arq_7894bbf5),dismiss,inline,content)

}



@Composable fun InlineTransactionDraft(vm:LedgerViewModel,p:AiProposal) {

    val applied by vm.aiAppliedDrafts.collectAsState();val entries by vm.entries.collectAsState();var dismissed by remember(p.requestId){mutableStateOf(false)}

    if(dismissed||p.requestId in applied||p.requestId.isNotBlank()&&entries.any {it.id==p.requestId})Text(UiCopy.key(R.string.ui_saved_b9cffa9b),color=MaterialTheme.colorScheme.primary)

    else key(p) { AiTransactionReview(vm,p,{dismissed=true},inline=true) }

}



@Composable fun AiBillReview(vm:LedgerViewModel,p:AiProposal,dismiss:()->Unit) {
    val reviewRequest=remember(p){p.requestId.ifBlank {uid()}}
    val bills by vm.bills.collectAsState();val accounts by vm.accounts.collectAsState();val categories by vm.categories.collectAsState()
    var target by remember(p){mutableStateOf(p.targetId)}
    // Capture once per selected review, including the first asynchronous database load.
    // A later payment/edit must invalidate this review rather than silently rebase it.
    var original by remember(p,target){mutableStateOf(bills.firstOrNull {it.id==target})}
    LaunchedEffect(p,target,bills){if(original==null)original=bills.firstOrNull {it.id==target}}
    var amount by remember(p){mutableStateOf(p.amount)}
    var account by remember(p){mutableStateOf(p.account)}
    var category by remember(p){mutableStateOf(p.category)}
    val dueProposed=p.changedFields?.contains("date")?:(p.date.isNotBlank()&&p.date!=p.effectiveFrom)
    var due by remember(p){mutableStateOf(p.date)}
    var effective by remember(p,target){mutableStateOf(p.effectiveFrom.ifBlank {original?.due?:LocalDate.now().toString()})}
    var error by remember(p){mutableStateOf<String?>(null)}
    Form(R.string.ui_review_bill_change_406422df,dismiss) {
        val candidates=bills.filter {it.status=="Active"&&it.installmentId.isBlank()&&it.loanAccount.isBlank()}
        Choice(R.string.ui_bill_e3b8ed79,original?.let {"${it.name} · ${it.due}"}.orEmpty(),candidates.map {"${it.name} · ${it.due}"}) {label->
            val chosen=candidates.filter {"${it.name} · ${it.due}"==label}.singleOrNull()
            if(chosen!=null)target=chosen.id else error="Choose a bill"
        }
        if(p.amount.isNotBlank())Field(R.string.ui_new_amount_idr_fed83635,amount,{amount=it})
        if(p.account.isNotBlank())AccountSelector(accounts,account,{account=it},R.string.ui_pay_from_8da1cae8)
        if(p.category.isNotBlank())CategoryPicker(categories,"Expense",category,{category=it})
        if(dueProposed)DateField(R.string.ui_due_date_316bb368,due){due=it}
        DateField(R.string.ui_effective_from_9e474237,effective){effective=it}
        if(p.amount.isNotBlank())original?.let {row->Text(UiCopy.text("${DisplayMoney.format(row.amount)} → ${runCatching {DisplayMoney.format(Money.parse(amount))}.getOrDefault("—")}"))}
        Caption(R.string.ui_past_paid_bills_stay_unchanged_5aa10057)
        ErrorText(error)
        SaveButton(R.string.ui_apply_f5d5c12a) {
            runCatching {
                val bill=original?:error("Choose a bill")
                val fields=buildList {if(amount.isNotBlank())add("amount");if(account.isNotBlank())add("source");if(category.isNotBlank())add("category");if(dueProposed)add("date");add("effectiveFrom")}
                val proposal=p.copy(targetId=bill.id,amount=amount,account=account,category=category,date=if(dueProposed)due else "",effectiveFrom=effective,changedFields=fields)
                val edit=BillReviewBinding.prepare(proposal,bill,accounts,categories)
                vm.applyReviewedBillEdit(bill,edit,reviewRequest,dismiss)
            }.onFailure {error=it.message}
        }
    }
}

@Composable fun RewardReview(vm:LedgerViewModel,reward:PendingReward,dismiss:()->Unit,p:AiProposal=AiProposal()) {

    val accounts by vm.accounts.collectAsState();var account by remember {mutableStateOf(AiSkills.account(p.account,accounts)?.id.orEmpty())};var amount by remember {mutableStateOf(p.amount.ifBlank {Money.edit(reward.amount)})};var date by remember {mutableStateOf(p.date.ifBlank {LocalDate.now().toString()})};var error by remember {mutableStateOf<String?>(null)}

    Form(UiCopy.original(R.string.ui_cashback_received_d8dfe1ec),dismiss,fullScreen=true){Text(reward.merchant,fontWeight=FontWeight.Bold);Field(R.string.ui_amount_idr_a68fbf3c,amount,{amount=it});Choice(R.string.ui_received_into_9a8fdffd,accounts.firstOrNull {it.id==account}?.name.orEmpty(),accounts.filter {it.type!="Credit"}.map {it.name}){name->account=accounts.first {it.name==name}.id};DateField(R.string.ui_received_date_c7ffef9c,date){date=it};ErrorText(error);SaveButton(R.string.ui_apply_f5d5c12a){runCatching {vm.receiveReward(reward,account,Money.parse(amount),date,dismiss)}.onFailure {error=it.message}}}

}



@Composable fun AiSettings(vm:LedgerViewModel,section:String="All") {
    val context = LocalContext.current
    val deviceRamGb = remember(context) { LocalAi.deviceRamGb(context) }
    val status by vm.ai.status.collectAsState();val progress by vm.ai.progress.collectAsState()
    val engineBusy by vm.ai.busy.collectAsState();val requestWorking by vm.aiWorking.collectAsState();val busy=engineBusy||requestWorking
    val scope=rememberCoroutineScope();var wifi by remember {mutableStateOf(true)};var error by remember {mutableStateOf<String?>(null)}
    var model by remember {mutableStateOf(vm.ai.model)};var remove by remember {mutableStateOf(false)}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)scope.launch {error=null;runCatching {vm.ai.import(uri)}.onFailure {error=it.message}}}
    LaunchedEffect(Unit){while(true){vm.ai.refresh();delay(1500)}}
    LaunchedEffect(status,busy){if(!busy)model=vm.ai.model}
    PageTitle(if(V6Preferences.contains(section))V6Preferences.page(section).title else V6Preferences.page("Local AI").title,"")
    when(section){
        "All","AI install"->{
            val dark = MaterialTheme.colorScheme.background == Color.Black
            val positiveInk = if (dark) Mint else MaterialTheme.colorScheme.secondary
            val warningInk = if (dark) Coral else MaterialTheme.colorScheme.error
            val activeInstalled = vm.ai.installed(model)
            val downloadingId = vm.ai.downloadingModelId()
            val isDownloading = downloadingId != null
            val activeSizeGb = String.format(java.util.Locale.US, "%.2f GB", model.size / 1_000_000_000.0)
            V6PreferenceGroup(v6Text("Model Gemma 4 di perangkat","On-device Gemma 4 models")){
                if (deviceRamGb > 0) {
                    Caption(v6Text("RAM perangkat: ~$deviceRamGb GB","Device RAM: ~$deviceRamGb GB"))
                } else {
                    Caption(v6Text("RAM perangkat: tidak terdeteksi","Device RAM: unavailable"))
                }
                AiModels.all.forEach { pack ->
                    val selected = pack.id == model.id
                    val packInstalled = vm.ai.installed(pack)
                    val packDownloading = downloadingId == pack.id
                    val lowRam = deviceRamGb > 0 && deviceRamGb < pack.minRamGb
                    val sizeGb = String.format(java.util.Locale.US, "%.2f GB", pack.size / 1_000_000_000.0)
                    val contextLabel = "${pack.context / 1024}K"
                    val stateLabel = when {
                        packDownloading -> v6Text("Mengunduh", "Downloading")
                        packInstalled && selected -> v6Text("Aktif · Terpasang", "Active · Installed")
                        packInstalled -> v6Text("Terpasang", "Installed")
                        selected -> v6Text("Dipilih", "Selected")
                        else -> v6Text("Belum terpasang", "Not installed")
                    }
                    Surface(
                        onClick = {
                            if (!busy) {
                                scope.launch {
                                    error = null
                                    runCatching {
                                        vm.ai.select(pack)
                                        model = vm.ai.model
                                        vm.aiOverviewText.clear()
                                    }.onFailure { error = it.message }
                                }
                            }
                        },
                        enabled = !busy,
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(if (selected) 1.2.dp else .6.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = .7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text("${pack.name} (${pack.tier.substringBefore(" ·")})", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    Text(pack.tier, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = if (packInstalled) Mint.copy(alpha = .18f) else if (selected) Lavender.copy(alpha = .18f) else MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        stateLabel,
                                        Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (packInstalled) positiveInk else if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                v6Text("$sizeGb · Konteks $contextLabel · Multimodal (Teks · Foto · Audio)", "$sizeGb · $contextLabel context · Multimodal (Text · Photo · Audio)"),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val ramLine = v6Text("Min. RAM ${pack.minRamGb} GB · Rekomendasi ${pack.recommendedRamGb} GB", "Min. ${pack.minRamGb} GB RAM · Recommended ${pack.recommendedRamGb} GB")
                            if (lowRam) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Coral.copy(alpha = .12f),
                                    border = BorderStroke(.6.dp, Color(0xFFF5A623).copy(alpha = .65f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        v6Text(
                                            "Peringatan RAM rendah (~$deviceRamGb GB < ${pack.minRamGb} GB): ${pack.name} berisiko OOM / force close di perangkat ini. Disarankan memakai Gemma 4 E2B.",
                                            "Low RAM warning (~$deviceRamGb GB < ${pack.minRamGb} GB): ${pack.name} risks OOM crashes on this device. Gemma 4 E2B is recommended."
                                        ),
                                        Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp,
                                        color = warningInk
                                    )
                                }
                            } else {
                                Text(
                                    if (deviceRamGb > 0) v6Text("Kompatibel dengan perangkat (~$deviceRamGb GB) · $ramLine", "Compatible with device (~$deviceRamGb GB) · $ramLine") else ramLine,
                                    fontSize = 11.sp,
                                    color = if (deviceRamGb > 0) positiveInk else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                Caption(when {
                    busy -> v6Text("Sedang digunakan · ${model.name}", "In use · ${model.name}")
                    isDownloading -> v6Text("Mengunduh ${AiModels.get(downloadingId).name}… ${(progress * 100).toInt()}%", "Downloading ${AiModels.get(downloadingId).name}… ${(progress * 100).toInt()}%")
                    activeInstalled -> v6Text("${model.name} siap digunakan secara offline", "${model.name} ready for offline use")
                    else -> v6Text("${model.name} belum terpasang", "${model.name} not installed")
                })
            }
            if(!activeInstalled)V6PreferenceGroup(v6Text("Pemasangan · ${model.name}","Installation · ${model.name}")){
                Caption(v6Text("$activeSizeGb (${model.size/1_000_000} MB) · offline setelah terpasang","$activeSizeGb (${model.size/1_000_000} MB) · offline once installed"))
                Toggle(v6Text("Unduh hanya lewat Wi-Fi","Download over Wi-Fi only"),"",wifi){wifi=it}
                V6PreferenceAction(v6Text("Unduh ${model.name}","Download ${model.name}"),!busy && !isDownloading){error=null;runCatching {vm.ai.startDownload(wifi)}.onFailure {error=it.message}}
            }
            V6PreferenceGroup(v6Text("File model · ${model.name}","Model file · ${model.name}")){
                V6PreferenceAction(v6Text("Impor ${model.name} terverifikasi","Import verified ${model.name}"),!busy && !isDownloading){error=null;picker.launch(arrayOf("*/*"))}
                TextButton({remove=true},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(v6Text("Hapus ${model.name} / batalkan unduhan","Remove ${model.name} / cancel download"),color=MaterialTheme.colorScheme.error)}
            }
            if(isDownloading || (progress>0&&!activeInstalled))LinearProgressIndicator(progress={progress},modifier=Modifier.fillMaxWidth())
        }
        "AI preferences"->{
            var backend by remember {mutableStateOf(vm.prefs.getString("aiBackend","GPU")?:"GPU")}
            var thinking by remember {mutableStateOf(vm.prefs.getBoolean("aiThinking",true))}
            V6PreferenceGroup(v6Text("Kinerja","Performance")){
                Choice(v6Text("Akselerasi","Acceleration"),backend,listOf("GPU","CPU")){if(!busy){backend=it;vm.prefs.edit().putString("aiBackend",it).apply();vm.run {vm.ai.release()}}}
                Toggle(v6Text("Analisis mendalam","Deeper reasoning"),v6Text("Luangkan waktu lebih untuk permintaan rumit","Spend more time on complex requests"),thinking){if(!busy){thinking=it;vm.prefs.edit().putBoolean("aiThinking",it).apply()}}
                if(thinking){var profile by remember {mutableStateOf(AiReasoningProfile.from(vm.prefs.getString("aiReasoningProfile",null)))}
                    Choice(v6Text("Kedalaman analisis","Analysis depth"),profile.label,AiReasoningProfile.entries.map {it.label}){label->if(!busy){profile=AiReasoningProfile.entries.first {it.label==label};vm.prefs.edit().putString("aiReasoningProfile",profile.name).apply()}}
                }
            }
            V6PreferenceGroup(v6Text("Suara & transkripsi offline","Offline voice & speech")){
                val asrStatus by vm.asr.modelManager.status.collectAsState()
                val asrProgress by vm.asr.modelManager.progress.collectAsState()
                val asrDownloading by vm.asr.modelManager.downloading.collectAsState()
                var asrPack by remember {mutableStateOf(vm.asr.modelManager.selectedPack)}
                var asrWifi by remember {mutableStateOf(true)}
                var modeLabel by remember {mutableStateOf(vm.asr.engineMode())}
                var langTag by remember {mutableStateOf(vm.asr.voiceLanguage())}
                val langOptions=listOf("auto" to v6Text("Otomatis (ID + EN)","Auto (ID + EN)"),"id-ID" to "Bahasa Indonesia","en-US" to "English")
                val modeOptions=listOf(
                    AsrEngineMode.AUTO to v6Text("Otomatis (Offline ASR -> Gemma -> Perangkat)","Auto (Offline ASR -> Gemma -> On-device)"),
                    AsrEngineMode.SHERPA to v6Text("Model suara lokal (Qwen3 / Whisper)","Offline ASR pack (Qwen3 / Whisper)"),
                    AsrEngineMode.GEMMA to v6Text("Audio lokal ${model.name}","${model.name} audio"),
                    AsrEngineMode.ANDROID to v6Text("Suara on-device Android","Android on-device speech")
                )
                Choice(v6Text("Paket model suara","Voice model pack"),asrPack.label,AsrModels.all.map {it.label}){chosen->
                    val next=AsrModels.all.first {it.label==chosen}
                    vm.asr.modelManager.select(next)
                    asrPack=vm.asr.modelManager.selectedPack
                }
                Caption("$asrStatus · ${asrPack.sizeMb} MB · ${asrPack.license}")
                if(!vm.asr.modelManager.installed(asrPack)){
                    Toggle(v6Text("Unduh hanya lewat Wi-Fi","Download voice pack over Wi-Fi only"),"",asrWifi){asrWifi=it}
                    V6PreferenceAction(v6Text(if(asrDownloading)"Batalkan unduhan suara" else "Unduh ${asrPack.name}","Cancel voice download".takeIf {asrDownloading}?:"Download ${asrPack.name}")){
                        if(asrDownloading)vm.asr.modelManager.cancelDownload() else vm.asr.modelManager.startDownload(scope,asrWifi,asrPack)
                    }
                    if(asrDownloading && asrProgress>0f)LinearProgressIndicator(progress={asrProgress},modifier=Modifier.fillMaxWidth())
                } else {
                    V6PreferenceAction(v6Text("Hapus model suara","Remove voice pack"),!asrDownloading,destructive=true){scope.launch {vm.asr.modelManager.remove(asrPack)}}
                }
                Choice(v6Text("Mesin transkripsi","Speech engine"),modeOptions.first {it.first==modeLabel}.second,modeOptions.map {it.second}){chosen->
                    val next=modeOptions.first {it.second==chosen}.first
                    modeLabel=next;vm.asr.setEngineMode(next)
                }
                Choice(v6Text("Bahasa bicara utama","Primary spoken language"),langOptions.first {it.first==langTag}.second,langOptions.map {it.second}){chosen->
                    val next=langOptions.first {it.second==chosen}.first
                    langTag=next;vm.asr.setVoiceLanguage(next)
                }
            }
            V6MenuGroup {V6Link(V6Preferences.page("AI advanced").title,CoolIcons.Controls){vm.requestedPage.value="AI advanced"}}
            if(busy)Caption(v6Text("Tunggu proses AI selesai untuk mengubah kinerja.","Wait for the current request before changing performance."))
        }
        "AI advanced"->AiAdvancedSettings(vm,busy)
        "AI capabilities"->{
            V6PreferenceGroup(v6Text("Tugas yang diizinkan","Allowed tasks")){
                listOf("aiCapture" to v6Text("Catat & cashback","Capture & cashback"),"aiEdits" to v6Text("Edit dengan review","Reviewed edits"),"aiInsights" to v6Text("Insight & pencarian","Insights & search"),"aiImports" to v6Text("Impor dokumen","Document imports")).forEachIndexed {index,(key,label)->
                    var enabled by remember {mutableStateOf(vm.prefs.getBoolean(key,true))}
                    Toggle(label,"",enabled){enabled=it;vm.prefs.edit().putBoolean(key,it).apply()}
                    if(index<3)HorizontalDivider(color=MaterialTheme.colorScheme.outline)
                }
            }
            V6PreferenceGroup(v6Text("Analisis","Analysis")){
                var automatic by remember {mutableStateOf(vm.prefs.getBoolean("aiAutomaticInsights",true))}
                Toggle(v6Text("Insight otomatis","Automatic insights"),v6Text("Gunakan model lokal untuk ringkasan catatan","Use the local model for record summaries"),automatic){automatic=it;vm.prefs.edit().putBoolean("aiAutomaticInsights",it).apply()}
            }
        }
        "AI benchmark"->AiBenchmarkSettings(vm)
        "AI feedback"->AiFeedbackSettings(vm)
    }
    if(remove)Form(v6Text("Hapus ${model.name}?","Remove ${model.name}?"),{remove=false}){
        Caption(v6Text("Catatan keuangan tetap tersimpan. Pasang ulang model untuk memakai AI.","Financial records are kept. Reinstall the model to use AI."))
        V6PreferenceAction(v6Text("Hapus ${model.name}","Remove ${model.name}"),enabled=!busy,destructive=true){remove=false;scope.launch {vm.ai.remove(model)}}
        TextButton({remove=false},Modifier.fillMaxWidth()){Text(UiCopy.text("Cancel"))}
    }
    ErrorText(error)
}

@Composable private fun AiAdvancedSettings(vm:LedgerViewModel,busy:Boolean) {

    val defaults=remember {AiModelOptions.read(vm.prefs)}

    var tokens by remember {mutableStateOf(defaults.tokens.toString())};var topK by remember {mutableStateOf(defaults.topK.toString())};var topP by remember {mutableStateOf(defaults.topP.toFloat().toString())};var temperature by remember {mutableStateOf(defaults.temperature.toFloat().toString())};var instruction by remember {mutableStateOf(defaults.userInstruction)};var error by remember {mutableStateOf<String?>(null)}

    V6PreferenceGroup(v6Text("Parameter model","Model parameters")){
        val contextOptions = if (vm.ai.model.context >= 32768) listOf("4096","8192","16384","32768") else listOf("4096","8192","16384")
        Choice(v6Text("Kapasitas konteks","Context capacity"),tokens,contextOptions){tokens=it}
        Caption(v6Text("Konteks lebih besar memakai lebih banyak RAM.","A larger context uses more RAM."))
        V6NumberField("Top K · 1–100",topK){topK=it}
        V6NumberField("Top P · 0.05–1",topP){topP=it}
        V6NumberField(v6Text("Temperatur · 0–2","Temperature · 0–2"),temperature){temperature=it}
    }
    V6PreferenceGroup(v6Text("Instruksi tambahan","Additional instructions"),v6Text("Mengatur gaya jawaban. Review dan validasi keuangan tetap berlaku.","Changes response style. Financial review and validation still apply.")){
        Field(v6Text("Instruksi","Instructions"),instruction,{instruction=it.take(1500)},single=false)
    }
    ErrorText(error)
    V6PreferenceAction(v6Text("Simpan pengaturan","Save settings"),!busy){runCatching {
        val k=topK.toInt();val p=topP.replace(',','.').toFloat();val t=temperature.replace(',','.').toFloat()
        require(k in 1..100&&p in .05f..1f&&t in 0f..2f){v6Text("Periksa rentang parameter model.","Check the model parameter ranges.")}
        vm.prefs.edit().putInt("aiTokens",tokens.toInt()).putInt("aiTopK",k).putFloat("aiTopP",p).putFloat("aiTemperature",t).putString("aiUserInstruction",instruction).apply();vm.aiOverviewText.clear();vm.message.value=v6Text("Pengaturan AI disimpan","AI settings saved");error=null
    }.onFailure {error=it.message}}
    TextButton({tokens="8192";topK="64";topP="0.95";temperature="0.7";instruction="";error=null},Modifier.fillMaxWidth()){Text(v6Text("Isi nilai rekomendasi","Fill recommended values"))}

}



@Composable private fun ArqChatText(text:String) {

    val styled=androidx.compose.ui.text.buildAnnotatedString {

        var start=0

        Regex("\\*\\*(.+?)\\*\\*").findAll(text).forEach {m->append(text.substring(start,m.range.first));pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight=FontWeight.SemiBold));append(m.groupValues[1]);pop();start=m.range.last+1}

        append(text.substring(start))

    }

    Text(styled)

}
