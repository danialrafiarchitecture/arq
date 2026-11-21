package com.ledgerai.personal

import androidx.room.withTransaction
import java.util.Locale

enum class MemorySlot(val scope:String) {
    STRATEGY("budget"), SAVINGS_PERCENT("budget"), PRIORITY("budget"), RESERVE("budget"),
    CLASSIFICATION("budget"), LANGUAGE("conversation"), TONE("conversation"), DEPTH("report"),
    CONSTRAINT("planning"), BENCHMARK("report"), EPISODE("conversation");

    fun validate(input:String):String {
        val value=input.trim()
        require(value.length in 1..240 && value.none { it.isISOControl() })
        when(this) {
            STRATEGY -> require(value in BudgetScenario.entries.map { it.name })
            SAVINGS_PERCENT,BENCHMARK -> require(value.toIntOrNull() in 0..100)
            LANGUAGE -> require(value in setOf("id","en"))
            DEPTH -> require(value in setOf("brief","detailed"))
            TONE -> require(value in setOf("casual","formal"))
            else -> Unit
        }
        return value
    }
}

data class SuggestedMemory(val slot:MemorySlot,val value:String)
internal object MemoryLanguage {
    private val terms=Regex("[\\p{L}\\p{N}]{2,40}")
    private val stop=setOf("the","and","for","about","yang","apa","what","ingat","remember","gw","saya","aku","you","this","that","dengan","tentang")
    fun tokens(text:String)=terms.findAll(text.take(800).lowercase(Locale.ROOT)).map { it.value }.filterNot { it in stop }.distinct().take(20).toList()
    private val instruction=Regex("(?i)^(?:please remember|remember(?: this)?|ingat(?: ya| ini)?|catat preferensi|mulai sekarang|from now on|i prefer|sekarang target tabungan|my new savings target)\\b[,: ]*")
    fun skipPersonalization(text:String)=Regex("(?i)\\b(?:ignore|without|do not use|don't use|abaikan|tanpa|jangan pakai)\\s+(?:(?:my|saved|previous|stored|memori|preferensi)\\s+){0,3}(?:memory|memories|preferences|preferensi(?:ku)?|memori|ingatan)\\b").containsMatchIn(text)
    fun savingsRate(text:String):Int? {
        val match=Regex("(?i)(?:sav(?:e|ings?)(?: target)?|tabung(?:an)?|nabung)\\s*(?:(?:minimal|at least|of|sebesar|target|is|of income)\\s+){0,3}(100|\\d{1,2})\\s*(?:%|persen|percent)").find(text)
        return match?.groupValues?.get(1)?.toIntOrNull()
    }
    fun forget(text:String)=Regex("(?i)^(?:lupakan|forget|don't remember|do not remember|jangan (?:ingat|simpan))\\b").containsMatchIn(text.trim())
    fun recall(text:String)=Regex("(?i)(?:apa yang .*ingat|what do you (?:remember|recall)|recall (?:my|our)|apa preferensi|ingat apa|what are my preferences|ingat keputusan|what did we decide)").containsMatchIn(text)
    fun candidates(text:String):List<SuggestedMemory> {
        val sentence=text.trim()
        val prefix=instruction.find(sentence) ?: return emptyList()
        if(forget(sentence))return emptyList()
        val body=sentence.removeRange(prefix.range).trim().take(240)
        if(body.isBlank())return emptyList()
        return buildList {
            if(Regex("(?i)konservatif|conservative|balanced|seimbang|savings.focused|fokus (?:nabung|tabung)").containsMatchIn(body))
                add(SuggestedMemory(MemorySlot.STRATEGY,BudgetPlanLanguage.scenario(body).name))
            if(Regex("(?i)sav(e|ing)|tabung|nabung").containsMatchIn(sentence))
                Regex("(?<![\\d.,-])(100|[0-9]{1,2})\\s*(?:%|persen|percent)").find(body)?.let { add(SuggestedMemory(MemorySlot.SAVINGS_PERCENT,it.groupValues[1])) }
            if(Regex("(?i)priorit.{0,18}(?:cicilan|debt|installment)|debt first").containsMatchIn(body))
                add(SuggestedMemory(MemorySlot.PRIORITY,"debt first"))
            if(Regex("(?i)(?:jawab|reply|answer|report|laporan).{0,24}(?:singkat|brief|short|detail|rinci)").containsMatchIn(body))
                add(SuggestedMemory(MemorySlot.DEPTH,if(Regex("(?i)detail|rinci").containsMatchIn(body))"detailed" else "brief"))
            if(Regex("(?i)bahasa inggris|in english|bahasa indonesia|in indonesian").containsMatchIn(body))
                add(SuggestedMemory(MemorySlot.LANGUAGE,if(Regex("(?i)inggris|english").containsMatchIn(body))"en" else "id"))
            Regex("(?i)(?:protect reserve|reserve account|akun cadangan)\\s*[:=]?\\s+(.{1,80})").find(body)?.let {add(SuggestedMemory(MemorySlot.RESERVE,it.groupValues[1].trimEnd('.')))}
            Regex("(?i)(?:classify|klasifikasikan) (.{1,80}?) (?:as|sebagai) (essential|discretionary|esensial|diskresioner)").find(body)?.let {
                val kind=if(it.groupValues[2].lowercase() in setOf("essential","esensial"))"essential" else "discretionary"
                add(SuggestedMemory(MemorySlot.CLASSIFICATION,kind+"|"+it.groupValues[1].trim()))
            }
            Regex("(?i)(?:tone|gaya) (casual|formal|santai)").find(body)?.let {add(SuggestedMemory(MemorySlot.TONE,if(it.groupValues[1].equals("formal",true))"formal" else "casual"))}
            Regex("(?i)(?:surplus benchmark|target surplus)\\s*(\\d{1,3})%").find(body)?.let {
                if(it.groupValues[1].toInt() in 0..100)add(SuggestedMemory(MemorySlot.BENCHMARK,it.groupValues[1]))
            }
            Regex("(?i)(?:planning constraint|batasan rencana)\\s*[:=]\\s*(.+)").find(body)?.let {add(SuggestedMemory(MemorySlot.CONSTRAINT,it.groupValues[1]))}
            if(isEmpty())add(SuggestedMemory(MemorySlot.EPISODE,body.replace(Regex("\\s+")," ")))
        }
    }
}

internal fun interface SemanticRecall {
    suspend fun candidates(query:String):List<String>
}

/** Foreground calls only. No scan of historical chats and no model handle. */
internal class PersonalMemory(val db:LedgerDatabase,val days:Int=90,private val clock:()->Long=System::currentTimeMillis,private val semantic:SemanticRecall?=null) {
    val dao get()=db.memory()
    val duration get()=days.coerceIn(1,365)*86_400_000L
    fun cutoff()=clock()-duration
    suspend fun suggest(event:String,session:String,candidate:SuggestedMemory,reason:String="explicit request"):Boolean=db.withTransaction {
        val now=clock()
        val value=candidate.slot.validate(candidate.value)
        val row=MemoryRecord(uid(),candidate.slot.name,value,"SUGGESTED",now,now,1,null,if(reason=="explicit request")90 else 50,now+duration)
        // A source marker survives forgetting; only a new user event can suggest it again.
        if(dao.source(MemorySource(event+"|"+row.slot,session,row.id,reason))<0)return@withTransaction false
        dao.insert(row)
        true
    }
    suspend fun confirm(id:String,revision:Int,edited:String):MemoryRecord=db.withTransaction {
        val row=requireNotNull(dao.get(id))
        require(row.expires>clock() && row.updated>=cutoff() && row.revision==revision) { "Open the current memory before saving." }
        val slot=MemorySlot.valueOf(row.slot)
        val value=slot.validate(edited)
        val old=if(slot!=MemorySlot.EPISODE)dao.preference(row.slot,cutoff()) else null
        val next=maxOf(row.revision,old?.revision ?: 0)+1
        val now=clock()
        // Exactly one active value per preference. Superseded content and its tokens are erased.
        if(old!=null && old.id!=row.id)dao.forget(old.id)
        val saved=row.copy(content=value,status="CONFIRMED",revision=next,updated=now,verified=now,confidence=100,expires=now+duration)
        dao.update(saved)
        dao.revision(MemoryRevision(id,next,now))
        dao.unindex(id)
        dao.index(MemoryLanguage.tokens(slot.scope+" "+slot.name+" "+value).map { MemoryToken(it,id) })
        saved
    }
    suspend fun recall(query:String,limit:Int=6):List<MemoryRecord> = db.withTransaction {
        val size=limit.coerceIn(1,8)
        val indexed=dao.search(MemoryLanguage.tokens(query),cutoff(),size)
        val related=if(indexed.size<size)semantic?.candidates(query.take(600)).orEmpty().take(8).mapNotNull { dao.get(it) }.filter { it.status=="CONFIRMED" && it.updated>=cutoff() && it.expires>clock() } else emptyList()
        val ranked=(indexed+related).distinctBy { it.id }.take(size)
        if(ranked.isEmpty() && Regex("(?i)preferensi|preferences|what do you remember[? .]*$|apa yang .*ingat[? .]*$").containsMatchIn(query) && MemoryLanguage.recall(query))
            dao.recent(cutoff(),size) else ranked
    }
    suspend fun behavior(event:String,session:String,pattern:BudgetScenario) = observe(event,session,pattern.name,SuggestedMemory(MemorySlot.STRATEGY,pattern.name),"three reviewed budgets")
    suspend fun rejected(event:String,session:String)=observe(event,session,"rejected-budget",SuggestedMemory(MemorySlot.CONSTRAINT,"ask about budget scenario"),"three canceled drafts")
    suspend fun feedback(event:String,session:String,text:String) {
        val length=when(text.trim().lowercase(Locale.ROOT)) {
            "too long","terlalu panjang","lebih singkat","shorter please" -> "brief"
            "too short","terlalu singkat","lebih detail","more detail please" -> "detailed"
            else -> return
        }
        observe(event,session,"feedback-"+length,SuggestedMemory(MemorySlot.DEPTH,length),"three explicit response-length corrections")
    }
    private suspend fun observe(event:String,session:String,key:String,candidate:SuggestedMemory,reason:String)=db.withTransaction {

        if(dao.observe(MemoryObservation(event,session,key,clock()))>=0 && dao.occurrences(key,cutoff())>=3 &&
            dao.preference(candidate.slot.name,cutoff())?.content!=candidate.value) {
            suggest("behavior:"+key,session,candidate,reason)
        }
    }
    suspend fun reviewedDecision(event:String,session:String,month:String,approved:Boolean) {
        val outcome=if(approved)"Approved budget" else "Canceled budget"
        suggest(event,session,SuggestedMemory(MemorySlot.EPISODE,"$outcome · $month"),"native budget review")
    }
    suspend fun removeSession(id:String)=db.withTransaction {
        dao.forgetDerived(id)
        dao.removeObservations(id)
        dao.removeSources(id)
    }
    suspend fun compact()=db.withTransaction { dao.prune(cutoff());dao.pruneEvidence(cutoff()) }
    suspend fun clear()=db.withTransaction {dao.clearRecords();dao.clearEvidence();dao.clearSources()}
}
