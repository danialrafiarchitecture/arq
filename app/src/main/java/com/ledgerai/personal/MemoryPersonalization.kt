package com.ledgerai.personal

import androidx.room.withTransaction
import java.math.BigDecimal
import java.math.RoundingMode

/** No free-form memory text crosses the model's instruction/capability boundary. */
data class PlanningMemory(
    val scenario:BudgetScenario?=null,val savingsPercent:Int?=null,val depth:String?=null,
    val tone:String?=null,val language:String?=null,val reserve:String?=null,val classification:String?=null,val benchmark:Int?=null,val provenance:Map<String,Int> = emptyMap(),val pastBudgets:List<String> = emptyList(),val askScenario:Boolean=false
) {
    fun forRequest(request:BudgetPlanningRequest,text:String):BudgetPlanningRequest {
        val specified=Regex("(?i)konservatif|conservative|balanced|seimbang|buffer|antisipasi|savings.focused|fokus (?:nabung|tabung)|hemat maksimal").containsMatchIn(text)
        return if(!specified && scenario!=null)request.copy(scenario=scenario) else request
    }
    fun saving(income:Long?):Long? {
        if(income==null || savingsPercent !in 0..100)return null
        return BigDecimal.valueOf(income).multiply(BigDecimal.valueOf(savingsPercent!!.toLong()))
            .movePointLeft(2).setScale(0,RoundingMode.HALF_UP).longValueExact()
    }
    fun report(base:ReportPreferences,accounts:List<Account>,categories:List<Category>):ReportPreferences {
        val account=accounts.singleOrNull { it.included && (it.id==reserve || it.name.equals(reserve,true)) }
        val name=classification?.substringAfter('|',"")
        val category=categories.singleOrNull { !it.archived && it.group=="Expense" && it.name.equals(name,true) }?.name?.let(Taxonomy::canonical)
        return base.copy(reserves=base.reserves+listOfNotNull(account?.id),cashSurplusTarget=base.cashSurplusTarget ?: benchmark,
            essential=if(category!=null && category !in base.discretionary && classification?.startsWith("essential|")==true)base.essential+category else base.essential,
            discretionary=if(category!=null && category !in base.essential && classification?.startsWith("discretionary|")==true)base.discretionary+category else base.discretionary)
    }
    fun style()=mapOf("depth" to depth,"tone" to tone,"preferredLanguage" to language).filterValues { it!=null }
}

internal suspend fun PersonalMemory.profile(query:String=""):PlanningMemory=db.withTransaction {
    suspend fun row(slot:MemorySlot)=dao.preference(slot.name,cutoff())
    val rows=listOfNotNull(row(MemorySlot.STRATEGY),row(MemorySlot.SAVINGS_PERCENT),row(MemorySlot.DEPTH),row(MemorySlot.TONE),row(MemorySlot.LANGUAGE),row(MemorySlot.RESERVE),row(MemorySlot.CLASSIFICATION),row(MemorySlot.BENCHMARK),row(MemorySlot.CONSTRAINT))
    fun valid(slot:MemorySlot)=rows.find { it.slot==slot.name }?.let { runCatching { slot.validate(it.content) }.getOrNull() }
    val decisions=if(query.isBlank()) emptyList() else recall(query).filter { it.slot=="EPISODE" &&
        Regex("(Approved|Canceled) budget · 20[0-9]{2}-(0[1-9]|1[0-2])").matches(it.content) }.map { it.content }.take(3)
    PlanningMemory(valid(MemorySlot.STRATEGY)?.let(BudgetScenario::valueOf),valid(MemorySlot.SAVINGS_PERCENT)?.toInt(),
        valid(MemorySlot.DEPTH),valid(MemorySlot.TONE),valid(MemorySlot.LANGUAGE),valid(MemorySlot.RESERVE),valid(MemorySlot.CLASSIFICATION),valid(MemorySlot.BENCHMARK)?.toInt(),rows.associate { it.slot to it.revision },decisions,valid(MemorySlot.CONSTRAINT)=="ask about budget scenario")
}

internal fun LedgerViewModel.memoryStore()=PersonalMemory(db,prefs.getInt("memoryRetention",90))
internal fun LedgerViewModel.memoryAccessible()=aiUxV2 && !quickAskOnly && aiForeground.value &&
    (!locked.value || memoryAuthenticated) && prefs.getBoolean("personalMemory",false)

internal suspend fun LedgerViewModel.memoryTurn(text:String,session:String):AiProposal? {
    if(!memoryAccessible() || session!=activeChatSessionId)return null
    val store=memoryStore()
    store.compact()
    val en=ConversationLanguage.detect(text,aiConversation.replyLanguage,UiCopy.language)=="en"
    fun answer(id:String,english:String)=AiProposal(reply=if(en)english else id,viewPageForTools="AI memory")
    val options=if(en)"Settings → AI assistant → AI Memory" else "Pengaturan → Asisten AI → Memori AI"
    if(MemoryLanguage.forget(text))return answer("Pilih ingatan yang ingin dihapus di $options.","Choose the memory to forget in $options.")
    if(MemoryLanguage.recall(text)){
        val records=store.recall(text)
        if(records.isEmpty())return answer("Belum ada ingatan terkonfirmasi yang cocok.","There is no matching confirmed memory.")
        val lines=records.joinToString("\n"){ "• "+it.content }
        return answer("Dari ingatan yang kamu setujui:\n"+lines,"From memories you approved:\n"+lines)
    }
    val candidates=MemoryLanguage.candidates(text)
    if(candidates.isEmpty())return null
    val event=aiChat.value.lastOrNull { it.role=="You" && it.text==text }?.id ?: return null
    db.withTransaction {
        if(!memoryAccessible() || session!=activeChatSessionId)return@withTransaction
        candidates.forEach { store.suggest(event,session,it) }
    }
    return answer("Tinjau usulan ingatan di $options sebelum digunakan.","Review the suggested memory in $options before it is used.")
}
