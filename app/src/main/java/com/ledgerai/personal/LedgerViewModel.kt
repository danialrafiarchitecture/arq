package com.ledgerai.personal

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.YearMonth

class LedgerViewModel(app:Application):AndroidViewModel(app) {
    /** Per-activity entry point only; never persisted as an authentication preference. */
    internal var quickAskOnly=false
    @Volatile internal var memoryAuthenticated=false
    val ai=LocalAi(app)
    internal val asr=AsrCoordinator(app,ai)
    val aiConversation=AgentConversation()
    val aiUxV2=app.getSharedPreferences("settings",0).getBoolean("arqAgentV2Enabled",app.getSharedPreferences("settings",0).getBoolean("agentUxV2",BuildConfig.ARQ_AGENT_V2_DEFAULT))
    @Volatile private var aiSessionId=uid()
    private var aiSessionOpen=false
    @Volatile private var aiSessionEpoch=0L
    val activeChatSessionId:String get()=aiSessionId
    private val aiSessionMutex=Mutex()
    val aiSessions=MutableStateFlow<List<ChatSession>>(emptyList())
    val aiChat=MutableStateFlow(if(aiUxV2)emptyList()else AiChatJournal.read(app))
    val aiTranscriptDraft=MutableStateFlow<String?>(null)
    private fun accessibleSessions(rows:List<ChatSession>)=if(!quickAskOnly)rows else rows.filterNot { chat->chat.messages.any { it.personalized } }
    private suspend fun persistChat() {
        val id=aiSessionId;val rows=aiChat.value;val epoch=aiSessionEpoch
        val latestReview=rows.asReversed().mapNotNull {it.proposal}.firstOrNull {it.requestId.isNotBlank()}
        val context=ActiveTaskContext(schemaVersion=3,scenarioQuestion=aiConversation.scenarioQuestion,savingsQuestion=aiConversation.savingsQuestion,budgetReviewId=aiConversation.budgetReviewId,screen=aiConversation.screen,period=aiConversation.period,financialReferent=aiConversation.financialReferent,lastSavedEntryId=aiLastEntryId,replyLanguage=aiConversation.replyLanguage,lastReadArguments=aiConversation.lastReadArguments(),pendingRequestId=latestReview?.takeIf {it.requestId !in aiAppliedDrafts.value}?.requestId,activeTopic=aiConversation.activeTopic,activePeriod=aiConversation.activePeriod,lastDomains=aiConversation.lastDomains,sessionEpoch=aiSessionEpoch)
        withContext(Dispatchers.IO) {
            aiSessionMutex.withLock {
                if(aiUxV2&&(id!=aiSessionId||epoch!=aiSessionEpoch))return@withLock
                if(aiUxV2)aiSessions.value=accessibleSessions(SqlChatSessions(getApplication(),db).save(id,rows,context))
                else AiChatJournal.save(getApplication(),rows)
            }
        }
    }
    internal suspend fun persistPendingReview()=persistChat()
    suspend fun openChatSession(resume:String?=null,ensureOpen:Boolean=false) {
        if(!aiUxV2)return
        if(ensureOpen&&aiSessionOpen)return
        cancelAiRequest();aiRequestJob?.join()
        persistChat()
        val history=withContext(Dispatchers.IO){aiSessionMutex.withLock {SqlChatSessions(getApplication(),db).load()}}
        val visibleHistory=accessibleSessions(history)
        val selected=visibleHistory.firstOrNull {it.id==resume}
        aiSessionEpoch++;aiSessionId=selected?.id?:uid();aiChat.value=selected?.messages?:emptyList()
        aiTranscriptDraft.value=null
        aiConversation.clear();aiLastEntryId="";aiRequestError.value=""
        val committed=withContext(Dispatchers.IO){db.agentState().committedRequests(aiChat.value.mapNotNull {it.proposal?.requestId}).toSet()}
        aiChat.value.filter { row -> !row.personalized || row.role=="You" && prefs.getBoolean("personalMemory",false) && !MemoryLanguage.recall(row.text) && !MemoryLanguage.forget(row.text) && MemoryLanguage.candidates(row.text).isEmpty() }.forEach {row->if(row.role=="You")aiConversation.detectLanguage(row.text,UiCopy.language);aiConversation.append(listOf(if(row.role=="You")com.google.ai.edge.litertlm.Message.user(row.text)else com.google.ai.edge.litertlm.Message.model(row.text+row.proposal?.let {proposal->"\nREVIEW PROPOSAL (${if(proposal.requestId in committed)"already committed; do not repeat"else"not saved; review required"}): "+com.google.gson.Gson().toJson(proposal)}.orEmpty())))}
        selected?.let {session->withContext(Dispatchers.IO){SqlChatSessions(getApplication(),db).context(session.id)}?.let {context->aiConversation.restore(context);aiLastEntryId=context.lastSavedEntryId}}
        aiSessions.value=visibleHistory;aiSessionOpen=true
    }
    fun closeChatSession() {if(aiUxV2){aiSessionOpen=false;val closingJob=aiRequestJob;cancelAiRequest();viewModelScope.launch {closingJob?.join();runCatching {persistChat()}.onFailure {message.value=UiCopy.key(R.string.ui_chat_could_not_be_saved_17f45f1e)}}}}
    internal suspend fun closeQuickChat(){
        aiSessionOpen=false;cancelAiRequest();aiRequestJob?.join()
        withContext(NonCancellable){persistChat()}
    }
    fun deleteChatSession(id:String)=deleteChatSessions(setOf(id))
    fun deleteChatSessions(ids:Set<String>,done:(Boolean)->Unit={}) {viewModelScope.launch {
        try {
            if(aiSessionId in ids){
                cancelAiRequest();aiRequestJob?.join()
                if(aiSessionId in ids){aiSessionEpoch++;aiSessionId=uid();aiChat.value=emptyList();aiConversation.clear();aiLastEntryId="";aiTranscriptDraft.value=null;aiRequestError.value=""}
            }
            aiSessions.value=withContext(Dispatchers.IO){aiSessionMutex.withLock {accessibleSessions(SqlChatSessions(getApplication(),db).delete(ids))}}
            done(true)
        }catch(e:CancellationException){throw e}catch(e:Exception){done(false)}
    }}

    val aiWorking=MutableStateFlow(false)
    val aiForeground=MutableStateFlow(false)
    val aiRequestError=MutableStateFlow("")
    val aiFeedback=MutableStateFlow(AiFeedbackSummary())
    private val aiFeedbackMutex=Mutex()
    fun rateAiResponse(record:AiFeedbackRecord,rating:Int){viewModelScope.launch {aiFeedbackMutex.withLock {try {aiFeedback.value=withContext(Dispatchers.IO){AiFeedbackLog.rate(getApplication(),record,rating)}}catch(e:Exception){message.value="Penilaian belum tersimpan. Coba lagi."}}}}
    fun annotateAiResponse(record:AiFeedbackRecord,note:String,expected:String,onDone:(Boolean)->Unit){viewModelScope.launch {aiFeedbackMutex.withLock {try {aiFeedback.value=withContext(Dispatchers.IO){AiFeedbackLog.annotate(getApplication(),record,note,expected)}
                if(memoryAccessible() && prefs.getBoolean("memoryBehavior",false))memoryStore().feedback("length:"+record.id,activeChatSessionId,note)
                onDone(true)}catch(e:Exception){message.value="Catatan feedback belum tersimpan. Coba lagi.";onDone(false)}}}}
    fun clearAiFeedback(){viewModelScope.launch {aiFeedbackMutex.withLock {try {withContext(Dispatchers.IO){AiFeedbackLog.clear(getApplication())};aiFeedback.value=AiFeedbackSummary();message.value="Log AI dihapus"}catch(e:Exception){message.value="Log belum bisa dihapus"}}}}
    private var aiRequestJob:Job?=null
    fun cancelAiRequest(){ai.cancel();ai.endActivity();aiRequestJob?.cancel()}
    fun clearAiChat(){if(aiUxV2)deleteChatSession(aiSessionId)else {cancelAiRequest();aiChat.value=emptyList();aiConversation.clear();aiLastEntryId="";AiChatJournal.save(getApplication(),emptyList())}}
    private var startInferenceLease: (() -> Unit)? = null
    internal fun ensureInferenceLease() { startInferenceLease?.invoke() }
    fun launchAiRequest(captureFailure:Boolean=false,startImmediately:Boolean=true,action:suspend ()->Unit) {
        if(aiWorking.value)return
        aiWorking.value=true;aiRequestError.value=""
        ai.beginRequestTiming();ai.recordToolExecution(emptyList())
        val requestUserId=aiChat.value.lastOrNull {it.role=="You"}?.id
        aiRequestJob=viewModelScope.launch {
            var lease=0L
            startInferenceLease={ if(lease==0L) lease=AiTaskService.begin(getApplication(),quickAskOnly,v6Text("Ask arq. berpikir","Ask arq. thinking")){cancelAiRequest()} }
            try {
                if(startImmediately) ensureInferenceLease()
                withTimeout(AiTaskService.LIMIT_MS){action()}
            }
            catch(e:CancellationException){aiRequestError.value=if(e is TimeoutCancellationException)"Proses terlalu lama dan dihentikan. Coba pecah permintaannya."else if(e.message?.contains("panas")==true)e.message.orEmpty()else "Proses dihentikan. Catatanmu belum diubah.";if(captureFailure)recordAiFailure(requestUserId)}
            catch(e:Exception){aiRequestError.value=e.message?.takeIf {it.contains("panas")||it.contains("Pasang")||it.contains("konteks")||it.contains("Tunggu")}.orEmpty().ifBlank {"AI belum menyelesaikan pesan ini. Catatanmu belum diubah."};android.util.Log.w("ArqAgent","Request failed",e);if(captureFailure)recordAiFailure(requestUserId)}
            finally {
                withContext(NonCancellable) {
                    try {
                        runCatching {persistChat()}.onFailure {message.value=UiCopy.key(R.string.ui_chat_could_not_be_saved_17f45f1e)}
                        if(lease!=0L)AiTaskService.finish(getApplication(),lease)
                        if(!aiForeground.value)ai.release()
                    } finally {startInferenceLease=null;aiWorking.value=false}
                }
            }
        }
    }
    private fun recordAiFailure(requestUserId:String?){val user=aiChat.value.lastOrNull {it.role=="You"};if(user!=null&&user.id==requestUserId)aiChat.value=(aiChat.value+AiChatMessage("arq.",aiRequestError.value,trace=AiFeedbackTrace.capture(this,user.trace?.page.orEmpty(),user.trace?.inputKind?:"text","error"))).takeLast(24);aiRequestError.value=""}
    var aiLastEntryId:String=""
    val aiPeriods=MutableStateFlow<Map<String,java.time.YearMonth>>(emptyMap())
    val aiChatActive=MutableStateFlow(false)
    val aiOverviewText=linkedMapOf<String,String>()
    val aiAppliedDrafts=MutableStateFlow<Set<String>>(emptySet())
    val aiInsightCache=linkedMapOf<String,List<String>>()
    fun aiPeriod(page:String)=aiPeriods.value[page]?:if(page=="Insight")insightMonth.value else java.time.YearMonth.now()
    fun aiPeriod(page:String,month:java.time.YearMonth){aiPeriods.value=aiPeriods.value+mapOf(page to month)}
    suspend fun financialSnapshot(includeAgentFacts:Boolean=false):FinancialSnapshot=db.withTransaction {
        val accounts=dao.currentAccounts();val goals=dao.currentGoals()
        val facts = if (includeAgentFacts) {
            val inbox = db.capture()
            AgentSupplement(dao.currentRewards(),
                if (quickAskOnly) emptyList() else inbox.page(12,0).map { AgentNoticeFact(it.id,it.category,it.state) },
                if (quickAskOnly) 0 else inbox.unreadCount(),if (quickAskOnly) 0 else inbox.unreadCaptures(),
                !quickAskOnly && prefs.getBoolean("autoCapture",false))
        } else null
        FinancialSnapshot(accounts,dao.currentEntries().map {SavingsTransfers.normalize(it,accounts,goals)},dao.currentBills(),dao.currentBudgets(),goals,dao.currentInstallments(),templates=dao.currentTemplates(),supplement=facts)
    }
    val insightMonth=MutableStateFlow(YearMonth.now())
    val reportPreferences by lazy { MutableStateFlow(ReportPreferences.decode(prefs.getString("financialReportPreferences",null))) }
    fun saveReportPreferences(settings:ReportPreferences) {
        prefs.edit().putString("financialReportPreferences",com.google.gson.Gson().toJson(settings)).apply()
        reportPreferences.value = settings
    }
    val actionError=MutableStateFlow<String?>(null)
    val requestedNotice=MutableStateFlow<String?>(null)
    val db=(app as LedgerApplication).db
    private val dao=db.ledger()
    val accounts=dao.accounts().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val entries=combine(dao.entries(),dao.accounts(),dao.goals()){rows,accounts,goals->rows.map {SavingsTransfers.normalize(it,accounts,goals)}}.flowOn(Dispatchers.Default).stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    data class EntryIndex(val byMonth:Map<String,List<Entry>> = emptyMap()) {
        val months:List<YearMonth> get()=byMonth.keys.map(YearMonth::parse).sortedDescending()
        fun month(value:YearMonth):List<Entry> = byMonth[value.toString()].orEmpty()
    }
    val entryIndex=entries.map {EntryIndex(it.groupBy {entry->entry.date.take(7)})}
        .flowOn(Dispatchers.Default).stateIn(viewModelScope,SharingStarted.Eagerly,EntryIndex())
    val budgets=dao.budgets().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val budgetPlans = db.budgetPlans().observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val goals=dao.goals().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val bills=dao.bills().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val rules=dao.rules().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val categories=dao.categories().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val categoryRecords=dao.categoryRecords().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val installments=dao.installments().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val allocations=dao.allocations().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val templates=dao.templates().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val rewards=dao.rewards().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val histories=dao.histories().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    data class HomeMetrics(
        val ready:Boolean=false,
        val balances:Map<String,Long> = emptyMap(),
        val previousBalances:Map<String,Long> = emptyMap(),
        val income:Long=0,
        val expense:Long=0,
        val savings:Long=0,
        val loan:Long=0,
        val budgets:List<Finance.BudgetMonth> = emptyList()
    )
    val homeMetrics=combine(accounts,entries,budgets) {allAccounts,allEntries,allBudgets ->
        val today=LocalDate.now()
        val balances=Finance.balances(allAccounts,allEntries,today)
        HomeMetrics(
            ready=true,
            balances=balances,
            previousBalances=Finance.balances(allAccounts,allEntries,today.minusMonths(1)),
            income=Finance.total(allEntries,"Income"),
            expense=Finance.total(allEntries,"Expense"),
            savings=Finance.total(allEntries,"Savings"),
            loan=allAccounts.filter {it.type=="Credit"}.sumOf {(-(balances[it.id]?:it.opening)).coerceAtLeast(0)}+allEntries.sumOf {when(it.type){"Borrow"->it.amount;"Repay"->-it.amount;else->0L}},
            budgets=Finance.budgetMonths(allBudgets,allEntries,YearMonth.now())
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope,SharingStarted.Eagerly,HomeMetrics())
    val insightTab=MutableStateFlow("Overview")
    val message=MutableStateFlow<String?>(null)
    val ready=MutableStateFlow(false)
    val prefs=app.getSharedPreferences("settings",0)
    val appearance=MutableStateFlow(prefs.getString("appearance",if(prefs.contains("dark")) {if(prefs.getBoolean("dark",true)) "Dark" else "Light"} else "System") ?: "System")
    fun appearance(value:String) { prefs.edit().putString("appearance",value).apply(); appearance.value=value }
    val dark=MutableStateFlow(prefs.getBoolean("dark",true))
    val hidden=MutableStateFlow(true)
    val profileName=MutableStateFlow(prefs.getString("profileName","Dani")?:"Dani")
    fun profileName(value:String){profileName.value=value.trim();prefs.edit().putString("profileName",value.trim()).apply()}
    val naturalDraft=MutableStateFlow("")
    val envelope=MutableStateFlow(prefs.getBoolean("envelope",false))
    val locked=MutableStateFlow(prefs.getBoolean("lock",false))
    var lastDeleted:Entry?=null
    init {
        UiCopy.initialize(app)
        viewModelScope.launch {db.agentState().commitKeys().collect {keys->aiAppliedDrafts.value=keys.toSet()}}

        viewModelScope.launch {
            aiFeedbackMutex.withLock {runCatching {aiFeedback.value=withContext(Dispatchers.IO){AiFeedbackLog.summary(getApplication())}}}
            aiChat.collect {rows->aiFeedbackMutex.withLock {
                try {aiFeedback.value=withContext(Dispatchers.IO){rows.forEachIndexed {index,row->if(row.role=="arq." && !row.personalized)AiFeedbackLog.capture(getApplication(),AiFeedbackRecord.capture(rows,index))};AiFeedbackLog.summary(getApplication())}}
                catch(e:Exception){android.util.Log.w("ArqFeedback","Feedback log could not be persisted");message.value="Log AI belum tersimpan. Periksa ruang penyimpanan."}
            }}
        }
        if(aiChat.value.isNotEmpty())viewModelScope.launch {runCatching {persistChat()}}
        viewModelScope.launch {aiChat.drop(1).debounce(300).collect {messages->runCatching {persistChat()}.onFailure {message.value=UiCopy.key(R.string.ui_chat_could_not_be_saved_17f45f1e)}}}
        val restored=aiChat.value
        restored.forEach {message->aiConversation.append(listOf(if(message.role=="You")com.google.ai.edge.litertlm.Message.user(message.text)else com.google.ai.edge.litertlm.Message.model(message.text+message.proposal?.let {"\nDraft belum tersimpan: "+com.google.gson.Gson().toJson(it)}.orEmpty())))}
        viewModelScope.launch {
        runCatching { db.withTransaction {Taxonomy.initialize(dao)}; accounts.filter { true }.first(); ready.value=true }
            .onFailure { message.value="Could not open your encrypted database. Your files have been preserved." }
        if(ready.value)runCatching { DailyMaintenance.run(app,db) }.onFailure { message.value="Scheduled updates will retry later." }
    } }
    fun setting(name:String,value:Boolean) { prefs.edit().putBoolean(name,value).apply(); when(name) { "dark"->dark.value=value; "hidden"->hidden.value=value; "envelope"->envelope.value=value; "lock"->locked.value=value } }
    fun run(action:suspend ()->Unit) { actionError.value=null;viewModelScope.launch { try { action() } catch(e:kotlinx.coroutines.CancellationException){throw e} catch(e:Exception) { val error=e.message ?: "Couldn't save. Please try again.";message.value=error;actionError.value=error } } }
    fun save(entry:Entry,allowDuplicate:Boolean=false,installment:InstallmentDraft?=null,pendingCashback:Long=0,rememberCategory:Boolean=false,reviewed:ReviewedWrite?=null,onDone:()->Unit={})=run {
        val entry=SavingsTransfers.normalize(entry,accounts.value,goals.value)
        reviewed?.verify(entry,installment,pendingCashback,rememberCategory)
        if(reviewed?.draftKey!=null) {
            require(reviewed.draftKey.startsWith("$aiSessionId|")){"The conversation changed. Review it again."}
            val current=aiChat.value.asReversed().mapNotNull {it.proposal}.firstOrNull {it.requestId==reviewed.requestId}
            require(current!=null&&com.google.gson.Gson().toJson(current)==reviewed.draftPayload){"The draft changed. Review it again."}
        }
        if(reviewed!=null)db.agentState().commit(reviewed.requestId)?.let {commit->
            reviewed.matches(commit)
            require(dao.entry(commit.entityId)?.takeUnless {it.deleted}?.copy(created=0)==entry.copy(created=0)) {"The previously saved record changed or was removed."}
            onDone();return@run
        }
        require(pendingCashback in 0..Money.MAX)
        Finance.validate(entry,accounts.value)
        if(entry.type in listOf("Borrow","Repay","Lend","Collect")) {
            require(entry.merchant.isNotBlank()) { "Enter the person or lender name" }
            require(accounts.value.first {it.id==entry.account}.type!="Credit") { "Record loan principal against a cash, bank or wallet account" }
            if(entry.type in listOf("Repay","Collect")) {
                val related=entries.value.filter {it.id!=entry.id && it.merchant.trim().equals(entry.merchant.trim(),true)}
                val available=if(entry.type=="Repay") related.sumOf {when(it.type){"Borrow"->it.amount;"Repay"->-it.amount;else->0L}} else related.sumOf {when(it.type){"Lend"->it.amount;"Collect"->-it.amount;else->0L}}
                require(entry.amount<=available) { "Principal payment exceeds the recorded outstanding amount for this person" }
            }
        }
        require(allowDuplicate || entries.value.none { Finance.duplicate(entry,it) }) { "Possible duplicate: same date, account, amount and merchant. Edit the existing entry or explicitly allow duplicate." }
        if(entry.goalId.isNotEmpty()) {
            val goal=goals.value.firstOrNull {it.id==entry.goalId}?:error("Choose an existing goal")
            if(entry.type=="Savings" && entries.value.none {it.id==entry.id})require(goal.account.isNotEmpty() && entry.destination==goal.account){"Set the goal's savings account first"}
            if(entry.type=="Savings withdrawal" && entries.value.none {it.id==entry.id})require(goal.account.isNotEmpty() && entry.account==goal.account){"Choose the goal linked to this savings account"}
        }
        if(entry.type=="Loan payment") {
            val loan=accounts.value.first {it.id==entry.destination}
            require(entry.amount<=(-Finance.balance(loan,entries.value.filter {it.id!=entry.id})).coerceAtLeast(0)) { "Payment exceeds outstanding loan" }
        }
        if(reviewed!=null&&installment==null&&pendingCashback==0L&&!rememberCategory&&CaptureTransactionWriter.supports(db,entry)) {
            CaptureTransactionWriter.commit(db,entry,reviewed,allowDuplicate)
            message.value="Transaction saved";if(reviewed.requestId.startsWith("capture:"))runCatching {CaptureNotifications.publish(getApplication(),reviewed.requestId.removePrefix("capture:"))};onDone();return@run
        }
        db.withTransaction {
            val before=dao.currentEntries()
            if(reviewed!=null)db.agentState().commit(reviewed.requestId)?.let {commit->
                reviewed.matches(commit)
                require(dao.entry(commit.entityId)?.takeUnless {it.deleted}?.copy(created=0)==entry.copy(created=0)) {"The previously saved record changed or was removed."}
                return@withTransaction
            }
            if(reviewed?.draftKey!=null)reviewed.verifyDraft(db.agentState().draft(reviewed.draftKey))
            reviewed?.expectedEntry?.let {expected->require(dao.entry(expected.id)==expected){"This transaction changed. Reopen its review."}}
            require(allowDuplicate || before.none {Finance.duplicate(entry,it)}) { "Possible duplicate. Review before saving again." }
            val after=before.filter {it.id!=entry.id}+entry
            goals.value.forEach {g->require(SavingsTransfers.goalSaved(g,after,goals.value,LocalDate.now())>=minOf(0,SavingsTransfers.goalSaved(g,before,goals.value,LocalDate.now())) || (entry.type=="Savings withdrawal"&&entry.goalId==g.id)){"This change would make a goal's saved amount negative"}}
            val old=before.firstOrNull {it.id==entry.id}
            require(old?.type!="Balance adjustment") {"Use Reconcile balance for another adjustment"}
            if(old?.billId?.isNotEmpty()==true) require(entry.type==old.type && entry.account==old.account && entry.destination==old.destination && entry.amount==old.amount) { "A posted bill payment's amount and accounts are fixed. Add a separate correction transaction." }
            if(entry.type=="Loan payment") require(entry.amount<=(-Finance.balance(accounts.value.first {it.id==entry.destination},before.filter {it.id!=entry.id})).coerceAtLeast(0)) { "Payment exceeds outstanding loan" }
            val existingPlan=dao.currentInstallments().firstOrNull {it.originEntry==entry.id}
            if(existingPlan!=null && old!=null)require(entry.amount==old.amount && entry.type==old.type && entry.account==old.account && entry.merchant==old.merchant) {"This transaction has an installment plan. Keep its principal, account and lender unchanged."}
            if(entry.type in listOf("Loan payment","Repay")) {
                val reserved=dao.activeBills().filter {b->b.installmentId.isNotEmpty() && if(entry.type=="Loan payment")b.loanAccount==entry.destination else dao.currentInstallments().any {it.id==b.installmentId && it.counterparty.equals(entry.merchant.trim(),true)}}.sumOf {it.principalAmount}
                val owed=if(entry.type=="Loan payment")(-Finance.balance(accounts.value.first {it.id==entry.destination},before.filter {it.id!=entry.id})).coerceAtLeast(0) else before.filter {it.id!=entry.id && it.merchant.trim().equals(entry.merchant.trim(),true)}.sumOf {when(it.type){"Borrow"->it.amount;"Repay"->-it.amount;else->0L}}
                require(entry.amount<=owed-reserved) {"Some principal is in an installment plan. Pay its bill or cancel the unpaid plan before making an extra repayment."}
            }
            if(reviewed!=null)CaptureRepository(db).beforeCommit(reviewed.requestId,entry)
            dao.put(entry)
            if(rememberCategory){require(entry.merchant.isNotBlank()&&entry.type=="Expense"&&dao.allCategories().any {it.name==entry.category});val existing=dao.currentRules().firstOrNull {Taxonomy.normalized(it.contains)==Taxonomy.normalized(entry.merchant)};dao.put(Rule(id=existing?.id?:uid(),contains=entry.merchant,category=entry.category));db.agentState().putMerchant(MerchantAlias(Taxonomy.normalized(entry.merchant),entry.merchant,CategoryKey.resolve(entry.category)))}
            if(pendingCashback>0){require(entry.type=="Expense");dao.put(PendingReward(id="reward-${entry.id}",entryId=entry.id,merchant=entry.merchant,amount=pendingCashback))}
            val feeId="transfer-fee-${entry.id}"
            if(entry.type in SavingsTransfers.movementTypes && entry.transferFee>0)dao.put(Entry(id=feeId,amount=entry.transferFee,account=entry.account,date=entry.date,merchant="${entry.merchant} · transfer fee",category="Fees & Taxes",method="transfer_fee",note="Linked transfer ${entry.id}"))
            else dao.entry(feeId)?.let {dao.deleteEntry(feeId,true)}
            if(installment!=null) {
                require(entry.type=="Borrow" || (entry.type=="Expense" && accounts.value.first {it.id==entry.account}.type=="Credit")) {"Installments require a credit purchase or borrowed loan"}
                if(existingPlan!=null) {
                    val scheduled=dao.currentBills().filter {it.installmentId==existingPlan.id}
                    require(scheduled.none {it.status=="Paid"} && dao.allEntries().none {it.billId in scheduled.map(Bill::id)}) {"This plan has recorded payments. Open it in Loans to adjust only unpaid installments."}
                    scheduled.forEach {dao.removeBill(it.id)}
                    dao.removePlanHistory(existingPlan.id)
                    dao.removeInstallment(existingPlan.id)
                }
                createInstallmentInTransaction(InstallmentPlan(name=entry.merchant.ifBlank {"Installment"},loanAccount=if(entry.type=="Expense")entry.account else "",counterparty=if(entry.type=="Borrow")entry.merchant.trim() else "",sourceAccount=installment.source,principal=entry.amount,interest=installment.interest,months=installment.months,firstDue=installment.firstDue.toString(),originEntry=entry.id,interestMethod=installment.method,monthlyRate=installment.rate))
            }
            syncCreditBills(setOf(entry.account,entry.destination,old?.account.orEmpty(),old?.destination.orEmpty()))
            if(reviewed!=null){db.agentState().insertCommit(FinancialCommit(reviewed.requestId,"transaction",reviewed.payloadHash,entry.id,System.currentTimeMillis()));CaptureRepository(db).afterCommit(reviewed.requestId,entry)}
        }; if(entry.method=="natural_language")naturalDraft.value=""; message.value="Transaction saved"; if(reviewed?.requestId?.startsWith("capture:")==true)runCatching {CaptureNotifications.publish(getApplication(),reviewed.requestId.removePrefix("capture:"))};onDone()
    }
    fun rememberCapturePattern(id:String){viewModelScope.launch {runCatching {CaptureRepository(db).remember(id)}}}
    fun saveReviewed(entry:Entry,requestId:String,allowDuplicate:Boolean=false,installment:InstallmentDraft?=null,pendingCashback:Long=0,rememberCategory:Boolean=false,proposal:AiProposal?=null,expectedEntry:Entry?=null,onDone:()->Unit={}) {
        val normalized=SavingsTransfers.normalize(entry,accounts.value,goals.value)
        val chatProposal=proposal?.takeIf {aiUxV2&&aiChat.value.any {row->row.proposal?.requestId==requestId}}
        val grant=ReviewedWrite.confirm(requestId,normalized,installment,pendingCashback,rememberCategory,if(chatProposal!=null)aiSessionId else null,chatProposal,expectedEntry)
        if(chatProposal==null)save(normalized,allowDuplicate,installment,pendingCashback,rememberCategory,grant,onDone)
        else run {persistChat();save(normalized,allowDuplicate,installment,pendingCashback,rememberCategory,grant,onDone)}
    }
    private suspend fun putAccount(account:Account) { require(account.name.isNotBlank()) { "Enter an account name" }; require(accounts.value.none { it.id!=account.id && it.name.equals(account.name,true) }) { "This account name already exists" }; require(account.opening in -Money.MAX..Money.MAX)
        require(listOf(account.monthlyInterest,account.adminFee,account.cardFee).all {it in 0..Money.MAX} && account.interestTaxBps in 0..10000)
        if(account.interestMode=="Daily annual"){CreditEngine.rate(account.annualRate);require(LocalDate.parse(account.interestStart)<LocalDate.parse(account.nextPosting)){"Interest start must precede posting date"}}
        if(account.monthlyEnabled){require(account.type in listOf("Bank","E-wallet","Savings"));LocalDate.parse(account.nextPosting);require(account.postingDay in 1..31)}
        db.withTransaction {
            require(dao.currentAccounts().none {it.id!=account.id&&it.name.equals(account.name,true)}) {"This account name already exists"}
            val old=dao.allAccounts().firstOrNull {it.id==account.id}
            if(old!=null) {
                require(old.opening==account.opening) {"Use Reconcile balance to correct an existing balance"}
                if((old.type=="Credit")!=(account.type=="Credit"))require(dao.currentEntries().none {it.account==old.id||it.destination==old.id}&&dao.currentBills().none {it.account==old.id||it.loanAccount==old.id}&&dao.currentInstallments().none {it.loanAccount==old.id||it.sourceAccount==old.id}) {"This account has linked credit activity. Keep its classification."}
                if(account.type!="Savings")require(dao.currentGoals().none {it.account==old.id}) {"A savings goal is linked to this account"}
            }
            dao.put(account);syncCreditBills(setOf(account.id))
        };ScheduledFinance.postDue(db) }
    fun save(account:Account,onDone:()->Unit={})=run {putAccount(account);onDone()}
    fun saveReviewed(account:Account,requestId:String,onDone:()->Unit={})=run {
        commitReviewedMutation(requestId,"account",account.id,account){putAccount(account)};onDone()
    }
    private suspend fun putBudget(budget:Budget) {
        require(YearMonth.parse(budget.month)<=YearMonth.now()){ "New budgets are created when the month starts" };require(budget.amount in 0..Money.MAX && budget.category.isNotBlank()) { "Enter a category and a nonnegative allocation" }
        YearMonth.parse(budget.month)
        db.withTransaction {
            val before=dao.currentBudgets()
            require(dao.currentCategories().any {!it.archived&&it.group=="Expense"&&it.name==Taxonomy.canonical(budget.category)}){"Choose an existing expense category"}
            require(before.none {it.id!=budget.id && Taxonomy.canonical(it.category)==Taxonomy.canonical(budget.category) && it.month==budget.month}) { "This category already has an allocation for this month. Edit that allocation." }
            val after=before.filter {it.id!=budget.id}+budget
            if(envelope.value) {
                val accountsNow=dao.currentAccounts();val entriesNow=dao.currentEntries()
                val previous=Finance.availableToAssign(accountsNow,entriesNow,before)
                val next=Finance.availableToAssign(accountsNow,entriesNow,after)
                require(next>=0 || next>=previous) { "Not enough unassigned cash. Available: ${Money.format(previous)}. Savings and investments are excluded." }
            }
            dao.put(budget.copy(category=Taxonomy.canonical(budget.category)))
        }
    }
    fun save(budget:Budget,onDone:()->Unit={})=run {putBudget(budget);onDone()}
    fun saveReviewed(budget:Budget,requestId:String,onDone:()->Unit={})=run {
        commitReviewedMutation(requestId,"budget",budget.id,budget){putBudget(budget)};onDone()
    }
    fun availableToAssign():Long = Finance.availableToAssign(accounts.value,entries.value,budgets.value)
    fun moveBudget(source:String,destination:String,amount:Long,onDone:()->Unit)=moveBudgetReviewed(source,destination,amount,uid(),onDone)
    fun moveBudgetReviewed(source:String,destination:String,amount:Long,requestId:String,onDone:()->Unit)=run {
        require(source!=destination && amount>0) { "Choose different categories and a positive amount" }
        val month=YearMonth.now()
        commitReviewedMutation(requestId,"budget_move",requestId,listOf(source,destination,amount,month.toString())) {
            val all=dao.currentBudgets()
            val states=Finance.budgetMonths(all,dao.currentEntries(),month)
            val from=states.first {it.category==source};val to=states.first {it.category==destination}
            require(amount<=from.remaining) { "Source envelope doesn't have enough available funds" }
            // A negative adjustment can move carried funds without rewriting a previous month's allocation.
            val fromRecord=from.allocation?:Budget(category=source,month=month.toString(),rollover=from.rollover)
            val toRecord=to.allocation?:Budget(category=destination,month=month.toString(),rollover=to.rollover)
            dao.put(fromRecord.copy(adjustment=fromRecord.adjustment-amount));dao.put(toRecord.copy(adjustment=Math.addExact(toRecord.adjustment,amount)))
            dao.put(Allocation(id=requestId,source=source,destination=destination,amount=amount))
        };onDone()
    }
    private suspend fun putGoal(goal:Goal) { require(goal.name.isNotBlank() && goal.target in 1..Money.MAX && goal.saved in 0..Money.MAX); LocalDate.parse(goal.due); require(goal.account.isEmpty() || dao.currentAccounts().any {it.id==goal.account && it.type=="Savings"}) {"Choose a savings account for this goal"}; dao.put(goal) }
    private suspend fun putBill(bill:Bill) { require(bill.name.isNotBlank() && bill.amount in 1..Money.MAX && dao.currentAccounts().any { it.id==bill.account }) { "Enter a name, amount and account" }; LocalDate.parse(bill.due)
        require(bill.recurrence in listOf("Once","Monthly","Yearly","Weekly")&&bill.anchor in 1..31){"Check the recurrence and due day"}
        if(bill.installmentId.isNotEmpty()){val before=dao.bill(bill.id)?:error("Installment not found");require(bill.copy(account=before.account)==before) {"Only the payment account can change on a scheduled installment"}}
        if(bill.installmentId.isNotEmpty())dao.put(bill) else BillOccurrences.save(db,bill)
        AndroidCalendarSync.syncIfEnabled(getApplication(),dao.currentBills()) }
    fun save(goal:Goal,onDone:()->Unit={})=run {putGoal(goal);onDone()}
    fun save(bill:Bill,onDone:()->Unit={})=run {putBill(bill);onDone()}
    fun saveReviewed(goal:Goal,requestId:String,onDone:()->Unit={})=run {
        commitReviewedMutation(requestId,"goal",goal.id,goal){putGoal(goal)};onDone()
    }
    fun saveReviewed(bill:Bill,requestId:String,onDone:()->Unit={})=run {
        commitReviewedMutation(requestId,"bill",bill.id,bill){
            require(dao.currentBills().none {it.id!=bill.id&&it.name.equals(bill.name,true)&&it.account==bill.account&&it.due==bill.due}){"A matching bill exists"}
            putBill(bill)
        };onDone()
    }
    fun deleteBill(bill:Bill,done:()->Unit)=run {
        if(bill.installmentId.isNotEmpty()) {
            done();openLoanPlan(bill.installmentId);message.value="Delete this bill from its installment plan."
        } else {db.withTransaction {BillOccurrences.delete(db,bill);db.capture().completeResolvedBills(System.currentTimeMillis())};AndroidCalendarSync.syncIfEnabled(getApplication(),dao.currentBills());done()}
    }
    val requestedTransactionType=MutableStateFlow<String?>(null)
    val requestedPage=MutableStateFlow<String?>(null)
    val requestedAgentTarget=MutableStateFlow<AgentNavigationTarget?>(null)
    val requestedEntry=MutableStateFlow<String?>(null)
    fun openEntry(id:String){requestedEntry.value=id;requestedPage.value="Transactions"}
    fun openLoans(){requestedPage.value="Loans"}
    val requestedPlan=MutableStateFlow<String?>(null)
    fun openLoanPlan(planId:String){requestedPlan.value=planId;requestedPage.value="Loans"}
    private suspend fun putRule(rule:Rule) {
        require(rule.contains.isNotBlank());require(dao.currentCategories().any {!it.archived&&it.name==rule.category}){"Choose an existing category"}
        val existing=dao.currentRules().firstOrNull {it.id!=rule.id&&Taxonomy.normalized(it.contains)==Taxonomy.normalized(rule.contains)}
        require(existing==null){"This merchant rule already exists"};dao.put(rule)
    }
    fun save(rule:Rule,onDone:()->Unit={})=run {db.withTransaction {putRule(rule)};onDone()}
    fun saveReviewed(rule:Rule,requestId:String,onDone:()->Unit={})=run {
        commitReviewedMutation(requestId,"rule",rule.id,rule){putRule(rule)};onDone()
    }
    fun category(name:String,allowSimilar:Boolean=false)=run {
        require(name.isNotBlank() && !name.contains('|') && !name.contains(';'))
        val canonical=Taxonomy.canonical(name)
        val names=dao.currentCategories().map {it.name}
        require(names.none {Taxonomy.normalized(it)==Taxonomy.normalized(canonical)}) {"Category already exists: $canonical"}
        require(allowSimilar || names.none {Taxonomy.similar(it,canonical)}) {"Similar category exists. Check the list or allow a similar name."}
        dao.put(Category(canonical))
    }
    fun remove(rule:Rule)=run { dao.remove(rule) }
    fun remove(budget:Budget)=run { dao.remove(budget) }
    fun remove(goal:Goal)=run { require(entries.value.none {it.goalId==goal.id}) { "This goal has linked transactions. Remove their goal links before deleting it." };dao.remove(goal) }
    fun delete(entry:Entry,onDone:()->Unit)=deleteReviewed(entry,uid(),onDone)
    fun deleteReviewed(entry:Entry,requestId:String,onDone:()->Unit)=run {
        require(entry.type!="Balance adjustment") {"Use Reconcile balance for another adjustment"}
        val plans=dao.currentInstallments();val bill=entry.billId.takeIf {it.isNotEmpty()}?.let {dao.bill(it)}
        val linked=plans.firstOrNull {it.originEntry==entry.id || it.id==bill?.installmentId}
        if(linked!=null) {onDone();openLoanPlan(linked.id);message.value="Delete this transaction from its installment plan."}
        else {
            require(entry.billId.isEmpty()) { "This transaction records a bill payment. Open the bill to review it." }
            commitReviewedMutation(requestId,"transaction_delete",entry.id,entry.copy(created=0)) {
                val current=dao.entry(entry.id)
                require(current!=null&&current==entry&&!current.deleted){"The draft changed. Review it again."}
                dao.deleteEntry(entry.id,true);dao.entry("transfer-fee-${entry.id}")?.let {dao.deleteEntry(it.id,true)};syncCreditBills(setOf(entry.account,entry.destination))
            }
            lastDeleted=entry;message.value="Transaction deleted. Undo is available in Transactions.";onDone()
        }
    }
    fun undo()=run { lastDeleted?.let { db.withTransaction {dao.deleteEntry(it.id,false);dao.entry("transfer-fee-${it.id}")?.let {fee->dao.deleteEntry(fee.id,false)};syncCreditBills(setOf(it.account,it.destination))} }; lastDeleted=null }
    fun pay(bill:Bill,source:String=bill.account,paidOn:String=LocalDate.now().toString(),onDone:()->Unit={})=run {
        require(!LocalDate.parse(paidOn).isAfter(LocalDate.now())) {"Payment date cannot be in the future"}
        db.withTransaction {
            val stored=dao.bill(bill.id) ?: error("Bill not found")
            if(stored.status=="Paid")return@withTransaction
            require(stored.amount==bill.amount&&stored.due==bill.due) {"Bill changed. Review the updated details."}
            require(stored.status=="Active") {"This occurrence has already been processed"}
            require(dao.allAccounts().any {it.id==source}) {"Choose an existing payment account"}
            val current=stored.copy(account=source)
            if(current.installmentId.isNotEmpty())payInstallmentInTransaction(current,paidOn)
            else {
                val entry=Entry(id="bill-payment-${current.id}",type=if(current.loanAccount.isEmpty())"Expense"else"Loan payment",destination=current.loanAccount,amount=current.amount,account=source,date=paidOn,merchant=current.name,category=current.category,billId=current.id,note="Payment for ${current.due}")
                Finance.validate(entry,dao.allAccounts())
                if(current.loanAccount.isNotEmpty())require(entry.amount<=(-Finance.balance(dao.allAccounts().first {it.id==current.loanAccount},dao.currentEntries())).coerceAtLeast(0)) {"Bill exceeds remaining loan. Review the loan balance first."}
                dao.put(entry);dao.put(current.copy(status="Paid"))
                syncCreditBills(setOf(source,current.loanAccount))
            }
            db.capture().completeResolvedBills(System.currentTimeMillis())
            val request="bill-payment-${bill.id}"
            if(db.agentState().commit(request)==null) {
                val hash=java.security.MessageDigest.getInstance("SHA-256").digest(com.google.gson.Gson().toJson(listOf(current,paidOn)).toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it)}
                db.agentState().insertCommit(FinancialCommit(request,"bill_settlement",hash,current.id,System.currentTimeMillis()))
            }
        }
        AndroidCalendarSync.syncIfEnabled(getApplication(),dao.currentBills())
        message.value="Payment recorded in your ledger";onDone()
    }
    fun skip(bill:Bill)=run {
        db.withTransaction {
            val current=dao.bill(bill.id)?:error("Bill not found")
            require(current.status=="Active" && current.due==bill.due){"This occurrence has already been processed"}
            require(current.installmentId.isEmpty()) {"Installment principal cannot be skipped. Cancel its unpaid plan to reschedule."}
            if(current.recurrence=="Once")dao.put(current.copy(status="Skipped")) else {
                dao.put(current.copy(id=uid(),status="Skipped",recurrence="Once"))
                dao.put(current.copy(due=Finance.nextDate(LocalDate.parse(current.due),current.recurrence,current.anchor).toString()))
            }
            db.capture().completeBillNotice(current.id,System.currentTimeMillis());AndroidCalendarSync.syncIfEnabled(getApplication(),dao.currentBills())
        }
    }
    internal suspend fun syncCreditBills(affected:Set<String>) {
        val current=dao.currentEntries()
        val allAccounts=dao.currentAccounts()
        allAccounts.filter {it.type=="Credit" && it.id in affected}.forEach {loan->
            // Assign previously unplanned purchases only when principal can be identified safely.
            val plans=dao.currentInstallments()
            var free=(-Finance.balance(loan,current)-dao.activeBills().filter {it.loanAccount==loan.id && it.installmentId.isNotEmpty()}.sumOf {it.principalAmount}).coerceAtLeast(0)
            val source=allAccounts.firstOrNull {it.type!="Credit"}?.id
            if(loan.statementDay>0 && loan.dueDay>0 && source!=null)current.filter {it.type=="Expense" && it.account==loan.id && plans.none {p->p.originEntry==it.id}}.sortedByDescending {it.date}.forEach {purchase->
                if(free>=purchase.amount) {
                    val cycle=CreditEngine.cycle(LocalDate.parse(purchase.date),loan.statementDay,loan.dueDay)
                    val plan=InstallmentPlan(id="purchase-${purchase.id}",name=purchase.merchant.ifBlank {loan.name},loanAccount=loan.id,sourceAccount=source,principal=purchase.amount,months=1,firstDue=cycle.due.toString(),createdDate=purchase.date,originEntry=purchase.id,statementDate=cycle.statement.toString(),interestMethod="Monthly flat")
                    dao.put(plan)
                    dao.put(Bill(id="${plan.id}-1",name=plan.name,amount=purchase.amount,account=source,loanAccount=loan.id,category="Fees & Taxes",due=cycle.due.toString(),recurrence="Once",installmentId=plan.id,principalAmount=purchase.amount,plan="Payment 1/1"))
                    free-=purchase.amount
                }
            }
            val id="credit-${loan.id}";val existing=dao.bill(id)
            val reserved=dao.activeBills().filter {it.loanAccount==loan.id && it.installmentId.isNotEmpty()}.sumOf {it.principalAmount}
            val closed=dao.currentBills().filter {it.loanAccount==loan.id && it.status=="Deleted" && plans.any {p->p.id==it.installmentId && p.status=="Closed"}}.sumOf {it.principalAmount}
            val remaining=(-Finance.balance(loan,current)-reserved-closed).coerceAtLeast(0)
            if(remaining==0L) {if(existing!=null)dao.put(existing.copy(status=if(-Finance.balance(loan,current)>0)"Planned" else "Paid"))} else {
                val day=loan.dueDay.takeIf {it in 1..31}?:LocalDate.now().dayOfMonth
                val today=LocalDate.now();var due=today.withDayOfMonth(minOf(day,today.lengthOfMonth()))
                if(due.isBefore(today)){val next=today.plusMonths(1);due=next.withDayOfMonth(minOf(day,next.lengthOfMonth()))}
                val base=existing?:Bill(id=id,name=loan.name+" payment",account=allAccounts.firstOrNull {it.type!="Credit"}?.id.orEmpty(),recurrence="Once",loanAccount=loan.id)
                dao.put(base.copy(amount=remaining,status=if(base.status in listOf("Paused","Cancelled"))base.status else "Active",due=if(existing?.status=="Active")existing.due else due.toString()))
            }
        }
    }
    fun demo()=run {
        require(accounts.value.isEmpty() && entries.value.isEmpty()) { "Demo data can only load into an empty ledger" }
        val today=LocalDate.now(); val bank=Account(name="BCA",opening=850000000L); val wallet=Account(name="GoPay",type="E-wallet",opening=45000000L); val cash=Account(name="Cash wallet",type="Cash",opening=30000000L); val savings=Account(name="Savings pocket",type="Savings",opening=0)
        db.withTransaction {
            listOf(bank,wallet,cash,savings).forEach { dao.put(it) }
            dao.put(Entry(type="Income",amount=850000000L,account=bank.id,date=today.withDayOfMonth(1).toString(),merchant="Monthly salary",category="Salary"))
            listOf(Triple("Morning coffee",3800000L,"Food & Dining"),Triple("Fresh market",28500000L,"Groceries"),Triple("Grab ride",4200000L,"Transportation"),Triple("Lunch with friends",12500000L,"Food & Dining"),Triple("Internet",35000000L,"Utilities & Bills"),Triple("Bookshop",18500000L,"Shopping")).forEachIndexed { i,t -> dao.put(Entry(amount=t.second,account=bank.id,date=today.minusDays(i.toLong()).toString(),merchant=t.first,category=t.third)) }
            dao.put(Entry(type="Transfer",amount=25000000L,account=bank.id,destination=wallet.id,merchant="Wallet top up"))
            listOf("Food & Dining" to 150000000L,"Groceries" to 200000000L,"Transportation" to 75000000L).forEach { dao.put(Budget(category=it.first,amount=it.second)) }
            dao.put(Goal(name="Emergency fund",target=3000000000L,saved=750000000L)); dao.put(Goal(name="Japan escape",target=2000000000L,saved=400000000L))
            dao.put(Bill(name="Home internet",amount=35000000L,account=bank.id,due=today.plusDays(3).toString(),anchor=today.plusDays(3).dayOfMonth))
            dao.put(Bill(name="Spotify",amount=5990000L,account=bank.id,category="Subscriptions",due=today.plusDays(6).toString(),anchor=today.plusDays(6).dayOfMonth))
        }
        prefs.edit().putBoolean("demo",true).apply()
    }
    fun erase()=run {
        prefs.edit().putBoolean("autoCapture",false).remove("captureSources").apply()
        val request=aiRequestJob;cancelAiRequest();request?.join()
        aiChat.value=emptyList();aiConversation.clear();aiLastEntryId="";aiAppliedDrafts.value=emptySet()
        withContext(Dispatchers.IO) {aiSessionMutex.withLock {
            db.clearAllTables();ChatSessionStore.clear(getApplication())
            db.agentState().metadata(AgentStateMeta("chat_journal_import_v2","done"))
        }}
        aiSessions.value=emptyList();aiSessionId=uid()
        prefs.edit().putBoolean("demo",false).apply();defaultCategories.forEach {dao.put(Category(it,if(it in Taxonomy.income)"Income"else"Expense"))};Taxonomy.configure(dao.currentCategories())
    }
    override fun onCleared(){asr.close();ai.cancel();super.onCleared()}
}
