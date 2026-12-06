package com.ledgerai.personal

import androidx.room.*
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import com.google.gson.Gson

@Entity(tableName="capture_candidates",indices=[Index("updatedAt")])
data class CaptureCandidate(@PrimaryKey val id:String,val state:String="NEEDS_REVIEW",val payload:String,val currency:String="IDR",val reason:String="",val edited:Boolean=false,val redirect:String="",val entryId:String="",val createdAt:Long,val updatedAt:Long,val version:Int=1,val reviewedComplete:Boolean=false)
@Entity(tableName="capture_evidence",indices=[Index("candidateId"),Index("posted"),Index(value=["notificationIdentity","posted"])])
data class CaptureEvidence(@PrimaryKey val id:String,val candidateId:String,val source:String,val fingerprint:String,val posted:Long,val amount:Long,val currency:String,val kind:String,val merchant:String,val reference:String,val referenceScope:String,val account:String,val destination:String,val status:String,val pattern:String,@ColumnInfo(defaultValue="''") val notificationIdentity:String="")
@Entity(tableName="capture_bindings")
data class CaptureBinding(@PrimaryKey val source:String,val account:String,val destination:String="",val referenceScope:String=source,val enabled:Boolean=true,val accountHint:String="")
@Entity(tableName="capture_rules")
data class CaptureRule(@PrimaryKey val id:String,val source:String,val pattern:String,val merchant:String,val account:String,val kind:String,val category:String,val approvedAt:Long,val maxAmount:Long=0)
@Entity(tableName="app_notifications",indices=[Index(value=["category","target"],unique=true),Index("createdAt")])
data class AppNotice(@PrimaryKey val id:String,val category:String,val target:String,val title:String="",val message:String="",val state:String="NEEDS_REVIEW",val isRead:Boolean=false,val archivedAt:Long=0,val createdAt:Long,val updatedAt:Long,val systemPostedState:String="",@ColumnInfo(defaultValue="0") val completedAt:Long=0)
internal const val NOTICE_RETENTION_MS = 24 * 60 * 60 * 1000L

internal data class CaptureIngestResult(val candidate: CaptureCandidate? = null, val outcome: String)

@Dao interface CaptureDao {
    @Query("SELECT * FROM capture_candidates WHERE id=:id") suspend fun candidate(id:String):CaptureCandidate?
    @Query("SELECT * FROM capture_candidates WHERE updatedAt>=:since ORDER BY updatedAt DESC LIMIT 300") suspend fun recent(since:Long):List<CaptureCandidate>
    @Query("SELECT * FROM capture_candidates") suspend fun allCandidates():List<CaptureCandidate>
    @Query("SELECT * FROM capture_candidates WHERE state='AI_FILTERED_PROMO' ORDER BY updatedAt DESC LIMIT 50") fun aiFilteredPromos():Flow<List<CaptureCandidate>>
    @Query("SELECT * FROM capture_candidates WHERE id=:id") fun observeCandidate(id:String):Flow<CaptureCandidate?>
    @Upsert suspend fun put(value:CaptureCandidate)
    @Query("SELECT * FROM capture_evidence WHERE id=:id") suspend fun evidence(id:String):CaptureEvidence?
    @Query("SELECT * FROM capture_evidence WHERE notificationIdentity=:identity ORDER BY posted DESC,id DESC LIMIT 1") suspend fun latestForNotification(identity:String):CaptureEvidence?
    @Query("SELECT * FROM capture_evidence WHERE notificationIdentity=:identity AND fingerprint=:fingerprint ORDER BY posted DESC LIMIT 1") suspend fun matchingCallback(identity:String,fingerprint:String):CaptureEvidence?
    @Query("SELECT * FROM capture_evidence WHERE notificationIdentity=:identity AND reference=:reference COLLATE NOCASE AND posted BETWEEN :from AND :through ORDER BY posted DESC LIMIT 1") suspend fun sameReference(identity:String,reference:String,from:Long,through:Long):CaptureEvidence?
    @Query("SELECT * FROM capture_evidence WHERE candidateId=:id ORDER BY posted") suspend fun evidenceFor(id:String):List<CaptureEvidence>
    @Query("SELECT * FROM capture_evidence WHERE candidateId=:id ORDER BY posted") fun observeEvidence(id:String):Flow<List<CaptureEvidence>>
    @Upsert suspend fun put(value:CaptureEvidence)
    @Query("SELECT * FROM capture_bindings WHERE source=:source") suspend fun binding(source:String):CaptureBinding?
    @Query("SELECT * FROM capture_bindings") fun bindings():Flow<List<CaptureBinding>>
    @Upsert suspend fun put(value:CaptureBinding)
    @Query("SELECT * FROM capture_rules") suspend fun rules():List<CaptureRule>
    @Upsert suspend fun put(value:CaptureRule)
    @Query("SELECT * FROM app_notifications WHERE id=:id") suspend fun notice(id:String):AppNotice?
    @Query("SELECT * FROM app_notifications WHERE category=:category AND target=:target LIMIT 1")
    suspend fun noticeForTarget(category:String,target:String):AppNotice?
    @Query("UPDATE app_notifications SET state='RESOLVED',isRead=1,completedAt=:now,updatedAt=:now WHERE category='BILL' AND target=:billId AND completedAt=0")
    suspend fun completeBillNotice(billId:String,now:Long)
    @Query("SELECT * FROM app_notifications WHERE completedAt=0 ORDER BY createdAt DESC,id DESC LIMIT :limit OFFSET :offset") suspend fun page(limit:Int,offset:Int):List<AppNotice>
    @Query("SELECT * FROM app_notifications WHERE (:read=0 AND completedAt=0) OR (:read=1 AND completedAt>:cutoff) ORDER BY CASE WHEN :read=1 THEN completedAt ELSE createdAt END DESC,id DESC LIMIT :limit")
    fun notices(limit:Int,read:Boolean,cutoff:Long):Flow<List<AppNotice>>
    @Query("SELECT count(*) FROM app_notifications WHERE completedAt=0") fun unread():Flow<Int>
    @Query("SELECT count(*) FROM app_notifications WHERE completedAt=0") suspend fun unreadCount():Int
    @Query("SELECT count(*) FROM app_notifications WHERE completedAt=0 AND category='AUTO_CAPTURE'") suspend fun unreadCaptures():Int
    @Query("SELECT * FROM app_notifications WHERE completedAt=0 AND category='AUTO_CAPTURE' ORDER BY createdAt DESC,id DESC LIMIT 1") suspend fun mostRecentUnreadCapture():AppNotice?
    @Query("SELECT MIN(completedAt) FROM app_notifications WHERE completedAt>:cutoff") fun nextReadExpiry(cutoff:Long):Flow<Long?>
    @Query("UPDATE app_notifications SET systemPostedState=:value WHERE id=:id AND state=:expected") suspend fun delivered(id:String,value:String,expected:String)
    @Query("UPDATE app_notifications SET isRead=1,completedAt=:now WHERE id=:id AND completedAt=0 AND category NOT IN ('AUTO_CAPTURE','BILL')")
    suspend fun acknowledge(id:String,now:Long):Int
    @Query("UPDATE app_notifications SET state=:state,isRead=1,completedAt=:now,updatedAt=:now WHERE id=:id AND completedAt=0")
    suspend fun complete(id:String,state:String,now:Long)
    @Query("UPDATE app_notifications SET state='RESOLVED',isRead=1,completedAt=:now,updatedAt=:now WHERE category='BILL' AND completedAt=0 AND NOT EXISTS (SELECT 1 FROM bills WHERE bills.id=app_notifications.target AND bills.status='Active')")
    suspend fun completeResolvedBills(now:Long)
    @Query("SELECT * FROM app_notifications WHERE completedAt=0 OR completedAt>:cutoff ORDER BY createdAt DESC,id DESC LIMIT :limit OFFSET :offset")
    suspend fun deliveryPage(limit:Int,offset:Int,cutoff:Long):List<AppNotice>
    @Upsert suspend fun put(value:AppNotice)
    @Query("DELETE FROM app_notifications") suspend fun clearNotices()
    @Query("DELETE FROM capture_evidence") suspend fun clearEvidence()
    @Query("DELETE FROM capture_candidates") suspend fun clearCandidates()
    @Query("DELETE FROM capture_bindings") suspend fun clearBindings()
    @Query("DELETE FROM capture_rules") suspend fun clearRules()
}
class CaptureRepository(val db:LedgerDatabase) {
    val dao=db.capture();private val json=Gson()
    fun entry(c:CaptureCandidate):Entry=json.fromJson(c.payload,Entry::class.java)
    suspend fun resolve(id:String):CaptureCandidate? {
        var current=id;val visited=mutableSetOf<String>()
        repeat(20){if(!visited.add(current))return null;val c=dao.candidate(current)?:return null;if(c.redirect.isBlank())return c;current=c.redirect}
        return null
    }
    suspend fun ingest(event:CapturedEvent):CaptureCandidate? = ingestWithOutcome(event).candidate

    internal suspend fun ingestWithOutcome(event:CapturedEvent,allowUnmappedSelected:Boolean=false):CaptureIngestResult {
        val (parsed, diagnostic) = CaptureParser.diagnose(event)
        if (parsed == null) return CaptureIngestResult(outcome = diagnostic)
        return db.withTransaction {
            val storedBinding=dao.binding(event.source)
            val binding=when {
                storedBinding!=null -> storedBinding.takeIf {it.enabled} ?: return@withTransaction CaptureIngestResult(outcome="Source disabled")
                allowUnmappedSelected -> CaptureBinding(source=event.source,account="",enabled=true)
                else -> return@withTransaction CaptureIngestResult(outcome="Source mapping unavailable")
            }
            val identity=CaptureHash.of(event.source+"|"+event.key)
            val fingerprint=CaptureHash.of(json.toJson(parsed)+"|"+event.posted)
            val legacy=dao.evidence(identity)
            val legacyReference=parsed.reference.takeIf {it.isNotBlank()}?.let {dao.evidence(CaptureHash.of(event.source+"|"+event.key+"|"+it))}
            val exact=dao.matchingCallback(identity,fingerprint)
                ?:listOfNotNull(legacy,legacyReference).firstOrNull {it.fingerprint==fingerprint}
            if(exact!=null)return@withTransaction CaptureIngestResult(resolve(exact.candidateId),"Duplicate callback")
            val newest=listOfNotNull(dao.latestForNotification(identity),legacy,legacyReference).maxByOrNull {it.posted}
            val referenced=parsed.reference.takeIf {it.isNotBlank()}?.let {
                dao.sameReference(identity,it,event.posted-NOTICE_RETENTION_MS,event.posted+NOTICE_RETENTION_MS)
            }?:legacyReference?.takeIf {kotlin.math.abs(event.posted-it.posted)<=NOTICE_RETENTION_MS}
            val previous=referenced?:newest?.takeIf {sameNotificationTransaction(it,parsed,event.posted)}
            if(referenced==null&&newest!=null&&event.posted<newest.posted){
                return@withTransaction CaptureIngestResult(previous?.let {resolve(it.candidateId)},"Stale callback")
            }
            if(previous!=null&&(event.posted<previous.posted||sameEvidence(previous,parsed))){
                return@withTransaction CaptureIngestResult(resolve(previous.candidateId),"Duplicate or stale update")
            }
            val evidenceId=previous?.id?:CaptureHash.of("$identity|$fingerprint")
            val hint=Taxonomy.normalized(binding.accountHint)
            val accountProven=binding.account.isNotBlank()&&hint.isNotBlank()&&Taxonomy.normalized(event.title+" "+event.text).contains(hint)
            val reason=parsed.reason.ifBlank {if(accountProven)""else "Funding account is unconfirmed; check the mapping"}
            val scope=binding.referenceScope.ifBlank {event.source}
            val probe=CaptureEvidence(evidenceId,"",event.source,fingerprint,event.posted,parsed.amount,parsed.currency,parsed.kind,parsed.merchant,parsed.reference.ifBlank {previous?.reference.orEmpty()},scope,binding.account,binding.destination,parsed.status,parsed.pattern,identity)
            val recent=dao.recent(event.posted-24*60*60*1000L)
            val matches=mutableListOf<CaptureCandidate>();var conflict=false
            for(c in recent.filter {it.redirect.isBlank()}) {
                val evidence=dao.evidenceFor(c.id)
                if(evidence.any {CaptureMatching.exact(it,probe)})matches.add(c)
                if(evidence.any {CaptureMatching.conflict(it,probe)})conflict=true
            }
            var candidate=previous?.let {resolve(it.candidateId)}?:matches.singleOrNull()
            val now=System.currentTimeMillis()
            if(candidate==null) {
                val id=uid();val row=Entry(id="capture-$id",type=parsed.kind,amount=if(parsed.currency=="IDR")parsed.amount else 0,account=binding.account,destination=if(parsed.kind=="Transfer")binding.destination else "",date=CaptureMatching.date(event.posted),merchant=parsed.merchant,category=if(parsed.kind=="Income")"Salary"else"Other",method="auto_capture",created=event.posted)
                candidate=CaptureCandidate(id,payload=json.toJson(row),currency=parsed.currency,reason=reason,createdAt=now,updatedAt=now)
            }
            val old=candidate!!
            val changedConflict=previous!=null&&(previous.amount!=probe.amount||previous.kind!=probe.kind||previous.currency!=probe.currency)
            val terminal=old.entryId.isNotBlank()||old.state in listOf("REJECTED","AI_FILTERED_PROMO")
            val state=if(old.state !in listOf("REJECTED","AI_FILTERED_PROMO")&&(conflict||changedConflict||matches.size>1))"CONFLICT"else old.state
            val updated=if(!old.edited&&!terminal) {
                val row=entry(old);old.copy(payload=json.toJson(row.copy(amount=if(parsed.currency=="IDR")parsed.amount else 0,merchant=parsed.merchant.ifBlank {row.merchant},type=parsed.kind)),currency=parsed.currency,state=state,reason=if(state=="CONFLICT")"Conflicting transaction evidence"else reason,updatedAt=now,version=old.version+1)
            }else old.copy(state=state,reason=if(state=="CONFLICT")"New evidence conflicts; saved values were not changed"else old.reason,updatedAt=now,version=old.version+1)
            dao.put(updated);dao.put(probe.copy(candidateId=old.id))
            val n=dao.notice("capture:${old.id}")
            dao.put((n?:AppNotice("capture:${old.id}","AUTO_CAPTURE",old.id,createdAt=now,updatedAt=now)).copy(state=updated.state,updatedAt=now))
            CaptureIngestResult(updated,if(previous!=null) "Updated evidence" else if(matches.any {it.id==updated.id}) "Reconciled evidence" else "New candidate")
        }
    }
    private fun sameNotificationTransaction(old:CaptureEvidence,parsed:ParsedCapture,posted:Long):Boolean {
        if(kotlin.math.abs(posted-old.posted)>NOTICE_RETENTION_MS)return false
        if(old.reference.isNotBlank()&&parsed.reference.isNotBlank())return old.reference.equals(parsed.reference,true)
        if(old.reference.isBlank()&&parsed.reference.isNotBlank()&&old.status=="SUCCESS")return false
        if(old.kind!=parsed.kind||old.currency!=parsed.currency||old.amount!=parsed.amount)return false
        if(old.merchant.isNotBlank()&&parsed.merchant.isNotBlank())return Taxonomy.normalized(old.merchant)==Taxonomy.normalized(parsed.merchant)
        // Status changes can complete the same slot even when one version omits the merchant.
        return old.status!="SUCCESS"&&parsed.status=="SUCCESS"||old.merchant==parsed.merchant
    }

    private fun sameEvidence(old:CaptureEvidence,parsed:ParsedCapture):Boolean =
        old.amount==parsed.amount&&old.currency==parsed.currency&&old.kind==parsed.kind&&
            old.merchant==parsed.merchant&&(parsed.reference.isBlank()||old.reference.equals(parsed.reference,true))&&
            (old.status==parsed.status||old.status=="SUCCESS"&&parsed.status!="SUCCESS")

    suspend fun beginReview(id:String)=db.withTransaction {resolve(id)?.also {dao.put(it.copy(edited=true))}}
    suspend fun draft(id:String,row:Entry,currency:String,complete:Boolean)=db.withTransaction {
        val c=resolve(id)?:error("Detection unavailable")
        if(c.entryId.isNotBlank()||c.state in listOf("REJECTED","AI_FILTERED_PROMO"))return@withTransaction
        require(row.id==entry(c).id)
        dao.put(c.copy(payload=json.toJson(row),currency=currency,edited=true,reviewedComplete=complete,updatedAt=System.currentTimeMillis()))
    }
    suspend fun reject(id:String)=db.withTransaction {
        val c=resolve(id)?:return@withTransaction
        require(c.entryId.isBlank()){"This transaction is already saved"}
        dao.put(c.copy(state="REJECTED",updatedAt=System.currentTimeMillis()))
        dao.complete("capture:${c.id}","REJECTED",System.currentTimeMillis())
    }
    suspend fun applyAiPromoFilter(id:String,reason:String):Boolean=db.withTransaction {
        val c=resolve(id)?:return@withTransaction false
        if(c.entryId.isNotBlank()||c.edited||c.state !in listOf("NEEDS_REVIEW","CONFLICT"))return@withTransaction false
        val now=System.currentTimeMillis()
        dao.put(c.copy(state="AI_FILTERED_PROMO",reason=reason.ifBlank {"Disaring AI sebagai promo/non-transaksi"},updatedAt=now,version=c.version+1))
        dao.complete("capture:${c.id}","AI_FILTERED_PROMO",now)
        true
    }
    suspend fun applyAiEnrichment(id:String,row:Entry,reason:String=""):Boolean=db.withTransaction {
        val c=resolve(id)?:return@withTransaction false
        if(c.entryId.isNotBlank()||c.edited||c.state !in listOf("NEEDS_REVIEW","CONFLICT"))return@withTransaction false
        require(row.id==entry(c).id)
        val now=System.currentTimeMillis()
        val nextReason=if(c.state=="CONFLICT")c.reason else reason.ifBlank {c.reason}
        dao.put(c.copy(payload=json.toJson(row),reason=nextReason,updatedAt=now,version=c.version+1))
        true
    }
    suspend fun restoreAiFilteredPromo(id:String,previousState:String="NEEDS_REVIEW"):Boolean=db.withTransaction {
        val c=resolve(id)?:return@withTransaction false
        if(c.entryId.isNotBlank()||c.state!="AI_FILTERED_PROMO")return@withTransaction false
        val now=System.currentTimeMillis()
        val restoredState=if(previousState=="CONFLICT")"CONFLICT"else "NEEDS_REVIEW"
        dao.put(c.copy(state=restoredState,reason="",updatedAt=now,version=c.version+1))
        val notice=dao.notice("capture:${c.id}")
        if(notice!=null)dao.put(notice.copy(state=restoredState,isRead=false,completedAt=0L,updatedAt=now))
        true
    }
    suspend fun merge(from:String,to:String)=db.withTransaction {
        val a=resolve(from)?:error("Detection unavailable");val b=resolve(to)?:error("Detection unavailable")
        require(a.id!=b.id&&a.entryId.isBlank()&&a.state !in listOf("REJECTED","AI_FILTERED_PROMO")&&b.state !in listOf("REJECTED","AI_FILTERED_PROMO"))
        require(entry(a).amount==entry(b).amount&&a.currency==b.currency){"Amounts or currencies differ"}
        dao.evidenceFor(a.id).forEach {dao.put(it.copy(candidateId=b.id))}
        dao.put(a.copy(state="SUPERSEDED",redirect=b.id,updatedAt=System.currentTimeMillis()))
        dao.complete("capture:${a.id}","SUPERSEDED",System.currentTimeMillis())
    }
    suspend fun linkExisting(id:String,entryId:String)=db.withTransaction {
        val c=resolve(id)?:error("Detection unavailable");require(c.entryId.isBlank()&&c.state !in listOf("SAVED","REJECTED","AI_FILTERED_PROMO"))
        val current=db.ledger().entry(entryId)?.takeUnless {it.deleted}?:error("Transaction unavailable")
        val draft=entry(c);require(c.currency=="IDR"&&current.amount==draft.amount&&current.account==draft.account&&current.type==draft.type&&current.date==draft.date)
        dao.put(c.copy(state="SAVED",entryId=current.id,payload=json.toJson(current),updatedAt=System.currentTimeMillis()))
        dao.complete("capture:${c.id}","SAVED",System.currentTimeMillis())
    }
    suspend fun remember(id:String) {
        val c=resolve(id)?:return;require(c.state=="SAVED");val row=entry(c)
        dao.evidenceFor(c.id).filter {it.status=="SUCCESS"&&it.amount==row.amount&&it.merchant==row.merchant&&it.account==row.account}.forEach {e->
            val id=CaptureHash.of("${e.source}|${e.pattern}|${row.merchant}|${row.account}|${row.type}")
            dao.put(CaptureRule(id,e.source,e.pattern,row.merchant,row.account,row.type,row.category,System.currentTimeMillis(),minOf(row.amount,100_000_000L)))
        }
    }
    suspend fun automatic(id:String):Entry? {
        val c=resolve(id)?:return null
        if(c.edited||c.state!="NEEDS_REVIEW"||c.reason.isNotBlank()||c.currency!="IDR"||System.currentTimeMillis()-maxOf(c.createdAt,c.updatedAt)<12000)return null
        val row=entry(c);val evidence=dao.evidenceFor(c.id)
        if(row.type !in listOf("Expense","Income")||evidence.any {it.source !in CaptureSources.known}||evidence.isEmpty()||evidence.any {it.status!="SUCCESS"||it.reference.isBlank()||it.account!=row.account||it.amount!=row.amount})return null
        for(e in evidence){val binding=dao.binding(e.source)?:return null
            if(!binding.enabled||binding.account!=e.account||binding.destination!=e.destination||binding.referenceScope.ifBlank {e.source}!=e.referenceScope)return null}
        val rules=dao.rules()
        val approved=rules.firstOrNull {r->evidence.any {it.source==r.source&&it.pattern==r.pattern}&&r.account==row.account&&r.kind==row.type&&r.merchant==row.merchant}?:return null
        if(row.amount !in 1..approved.maxAmount)return null
        return row.copy(category=approved.category)
    }
    suspend fun beforeCommit(request:String,entry:Entry) {
        if(!request.startsWith("capture:"))return
        val c=resolve(request.removePrefix("capture:"))?:error("Detection unavailable")
        require(c.entryId.isBlank()&&c.state !in listOf("REJECTED","SUPERSEDED","SAVED","AI_FILTERED_PROMO")){"Detection is already resolved"}
        require(c.currency=="IDR"){"Convert this amount to IDR first"}
        val evidence=dao.evidenceFor(c.id)
        require(c.reviewedComplete||evidence.all {it.status=="SUCCESS"}){"Confirm that the payment completed"}
        require(entry.id==this.entry(c).id)
    }
    suspend fun afterCommit(request:String,entry:Entry) {
        if(!request.startsWith("capture:"))return
        val c=resolve(request.removePrefix("capture:"))?:error("Detection unavailable")
        dao.put(c.copy(state="SAVED",payload=json.toJson(entry),entryId=entry.id,updatedAt=System.currentTimeMillis()))
        dao.complete("capture:${c.id}","SAVED",System.currentTimeMillis())
    }
    suspend fun clear(){dao.clearNotices();dao.clearEvidence();dao.clearCandidates();dao.clearBindings();dao.clearRules()}
}
