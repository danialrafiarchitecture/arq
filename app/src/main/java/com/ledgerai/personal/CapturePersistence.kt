package com.ledgerai.personal

import androidx.room.*
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import com.google.gson.Gson

@Entity(tableName="capture_candidates",indices=[Index("updatedAt")])
data class CaptureCandidate(@PrimaryKey val id:String,val state:String="NEEDS_REVIEW",val payload:String,val currency:String="IDR",val reason:String="",val edited:Boolean=false,val redirect:String="",val entryId:String="",val createdAt:Long,val updatedAt:Long,val version:Int=1,val reviewedComplete:Boolean=false)
@Entity(tableName="capture_evidence",indices=[Index("candidateId"),Index("posted")])
data class CaptureEvidence(@PrimaryKey val id:String,val candidateId:String,val source:String,val fingerprint:String,val posted:Long,val amount:Long,val currency:String,val kind:String,val merchant:String,val reference:String,val referenceScope:String,val account:String,val destination:String,val status:String,val pattern:String)
@Entity(tableName="capture_bindings")
data class CaptureBinding(@PrimaryKey val source:String,val account:String,val destination:String="",val referenceScope:String=source,val enabled:Boolean=true,val accountHint:String="")
@Entity(tableName="capture_rules")
data class CaptureRule(@PrimaryKey val id:String,val source:String,val pattern:String,val merchant:String,val account:String,val kind:String,val category:String,val approvedAt:Long,val maxAmount:Long=0)
@Entity(tableName="app_notifications",indices=[Index(value=["category","target"],unique=true),Index("createdAt")])
data class AppNotice(@PrimaryKey val id:String,val category:String,val target:String,val title:String="",val message:String="",val state:String="NEEDS_REVIEW",val isRead:Boolean=false,val archivedAt:Long=0,val createdAt:Long,val updatedAt:Long,val systemPostedState:String="")
@Dao interface CaptureDao {
    @Query("SELECT * FROM capture_candidates WHERE id=:id") suspend fun candidate(id:String):CaptureCandidate?
    @Query("SELECT * FROM capture_candidates WHERE updatedAt>=:since ORDER BY updatedAt DESC LIMIT 300") suspend fun recent(since:Long):List<CaptureCandidate>
    @Query("SELECT * FROM capture_candidates") suspend fun allCandidates():List<CaptureCandidate>
    @Query("SELECT * FROM capture_candidates WHERE id=:id") fun observeCandidate(id:String):Flow<CaptureCandidate?>
    @Upsert suspend fun put(value:CaptureCandidate)
    @Query("SELECT * FROM capture_evidence WHERE id=:id") suspend fun evidence(id:String):CaptureEvidence?
    @Query("SELECT * FROM capture_evidence WHERE candidateId=:id ORDER BY posted") suspend fun evidenceFor(id:String):List<CaptureEvidence>
    @Query("SELECT * FROM capture_evidence WHERE candidateId=:id ORDER BY posted") fun observeEvidence(id:String):Flow<List<CaptureEvidence>>
    @Upsert suspend fun put(value:CaptureEvidence)
    @Query("SELECT * FROM capture_bindings WHERE source=:source") suspend fun binding(source:String):CaptureBinding?
    @Query("SELECT * FROM capture_bindings") fun bindings():Flow<List<CaptureBinding>>
    @Upsert suspend fun put(value:CaptureBinding)
    @Query("SELECT * FROM capture_rules") suspend fun rules():List<CaptureRule>
    @Upsert suspend fun put(value:CaptureRule)
    @Query("SELECT * FROM app_notifications WHERE id=:id") suspend fun notice(id:String):AppNotice?
    @Query("SELECT * FROM app_notifications WHERE archivedAt=0 ORDER BY createdAt DESC,id DESC LIMIT :limit OFFSET :offset") suspend fun page(limit:Int,offset:Int):List<AppNotice>
    @Query("SELECT * FROM app_notifications WHERE ((:filter='Archived' AND archivedAt>0) OR (:filter!='Archived' AND archivedAt=0)) AND (:filter NOT IN ('Unread','Auto Capture','Alerts') OR (:filter='Unread' AND isRead=0) OR (:filter='Auto Capture' AND category='AUTO_CAPTURE') OR (:filter='Alerts' AND category!='AUTO_CAPTURE')) ORDER BY createdAt DESC,id DESC LIMIT :limit") fun notices(limit:Int,filter:String="All"):Flow<List<AppNotice>>
    @Query("SELECT count(*) FROM app_notifications WHERE archivedAt=0 AND isRead=0") fun unread():Flow<Int>
    @Query("UPDATE app_notifications SET systemPostedState=:value WHERE id=:id AND state=:expected") suspend fun delivered(id:String,value:String,expected:String)
    @Query("UPDATE app_notifications SET isRead=1 WHERE id=:id") suspend fun read(id:String)
    @Query("UPDATE app_notifications SET isRead=1") suspend fun readAll()
    @Query("UPDATE app_notifications SET archivedAt=:now WHERE id=:id") suspend fun archive(id:String,now:Long)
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
    suspend fun ingest(event:CapturedEvent):CaptureCandidate? {
        val parsed=CaptureParser.parse(event)?:return null
        return db.withTransaction {
            val binding=dao.binding(event.source)?.takeIf {it.enabled}?:return@withTransaction null
            var evidenceId=CaptureHash.of(event.source+"|"+event.key)
            var previous=dao.evidence(evidenceId)
            // Some providers reuse an Android notification key for successive transactions.
            if(previous!=null&&previous.reference.isNotBlank()&&parsed.reference.isNotBlank()&&previous.reference!=parsed.reference){
                evidenceId=CaptureHash.of(event.source+"|"+event.key+"|"+parsed.reference);previous=dao.evidence(evidenceId)
            }
            val fingerprint=CaptureHash.of(json.toJson(parsed)+"|"+event.posted)
            if(previous?.fingerprint==fingerprint)return@withTransaction resolve(previous.candidateId)
            val accountProven=binding.account.isNotBlank()&&binding.accountHint.isNotBlank()&&Taxonomy.normalized(event.title+" "+event.text).contains(Taxonomy.normalized(binding.accountHint))
            val reason=parsed.reason.ifBlank {if(accountProven)""else "Funding account is unconfirmed; check the mapping"}
            val scope=binding.referenceScope.ifBlank {event.source}
            val probe=CaptureEvidence(evidenceId,"",event.source,fingerprint,event.posted,parsed.amount,parsed.currency,parsed.kind,parsed.merchant,parsed.reference,scope,binding.account,binding.destination,parsed.status,parsed.pattern)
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
            val terminal=old.entryId.isNotBlank()||old.state=="REJECTED"
            val state=if(old.state!="REJECTED"&&(conflict||changedConflict||matches.size>1))"CONFLICT"else old.state
            val updated=if(!old.edited&&!terminal) {
                val row=entry(old);old.copy(payload=json.toJson(row.copy(amount=if(parsed.currency=="IDR")parsed.amount else 0,merchant=parsed.merchant.ifBlank {row.merchant},type=parsed.kind)),currency=parsed.currency,state=state,reason=if(state=="CONFLICT")"Conflicting transaction evidence"else reason,updatedAt=now,version=old.version+1)
            }else old.copy(state=state,reason=if(state=="CONFLICT")"New evidence conflicts; saved values were not changed"else old.reason,updatedAt=now,version=old.version+1)
            dao.put(updated);dao.put(probe.copy(candidateId=old.id))
            val n=dao.notice("capture:${old.id}")
            dao.put((n?:AppNotice("capture:${old.id}","AUTO_CAPTURE",old.id,createdAt=now,updatedAt=now)).copy(state=updated.state,updatedAt=now))
            updated
        }
    }
    suspend fun beginReview(id:String)=db.withTransaction {resolve(id)?.also {dao.put(it.copy(edited=true))}}
    suspend fun draft(id:String,row:Entry,currency:String,complete:Boolean)=db.withTransaction {
        val c=resolve(id)?:error("Detection unavailable")
        if(c.entryId.isNotBlank()||c.state=="REJECTED")return@withTransaction
        require(row.id==entry(c).id)
        dao.put(c.copy(payload=json.toJson(row),currency=currency,edited=true,reviewedComplete=complete,updatedAt=System.currentTimeMillis()))
    }
    suspend fun reject(id:String)=db.withTransaction {
        val c=resolve(id)?:return@withTransaction
        require(c.entryId.isBlank()){"This transaction is already saved"}
        dao.put(c.copy(state="REJECTED",updatedAt=System.currentTimeMillis()))
        dao.notice("capture:${c.id}")?.let {dao.put(it.copy(state="REJECTED",isRead=true,updatedAt=System.currentTimeMillis()))}
    }
    suspend fun merge(from:String,to:String)=db.withTransaction {
        val a=resolve(from)?:error("Detection unavailable");val b=resolve(to)?:error("Detection unavailable")
        require(a.id!=b.id&&a.entryId.isBlank()&&a.state!="REJECTED"&&b.state!="REJECTED")
        require(entry(a).amount==entry(b).amount&&a.currency==b.currency){"Amounts or currencies differ"}
        dao.evidenceFor(a.id).forEach {dao.put(it.copy(candidateId=b.id))}
        dao.put(a.copy(state="SUPERSEDED",redirect=b.id,updatedAt=System.currentTimeMillis()))
        dao.notice("capture:${a.id}")?.let {dao.put(it.copy(archivedAt=System.currentTimeMillis()))}
    }
    suspend fun linkExisting(id:String,entryId:String)=db.withTransaction {
        val c=resolve(id)?:error("Detection unavailable");require(c.state !in listOf("SAVED","REJECTED"))
        val current=db.ledger().entry(entryId)?.takeUnless {it.deleted}?:error("Transaction unavailable")
        val draft=entry(c);require(c.currency=="IDR"&&current.amount==draft.amount&&current.account==draft.account&&current.type==draft.type&&current.date==draft.date)
        dao.put(c.copy(state="SAVED",entryId=current.id,payload=json.toJson(current),updatedAt=System.currentTimeMillis()))
        dao.notice("capture:${c.id}")?.let {dao.put(it.copy(state="SAVED",updatedAt=System.currentTimeMillis()))}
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
        require(c.entryId.isBlank()&&c.state !in listOf("REJECTED","SUPERSEDED","SAVED")){"Detection is already resolved"}
        require(c.currency=="IDR"){"Convert this amount to IDR first"}
        val evidence=dao.evidenceFor(c.id)
        require(c.reviewedComplete||evidence.all {it.status=="SUCCESS"}){"Confirm that the payment completed"}
        require(entry.id==this.entry(c).id)
    }
    suspend fun afterCommit(request:String,entry:Entry) {
        if(!request.startsWith("capture:"))return
        val c=resolve(request.removePrefix("capture:"))?:error("Detection unavailable")
        dao.put(c.copy(state="SAVED",payload=json.toJson(entry),entryId=entry.id,updatedAt=System.currentTimeMillis()))
        dao.notice("capture:${c.id}")?.let {dao.put(it.copy(state="SAVED",updatedAt=System.currentTimeMillis()))}
    }
    suspend fun clear(){dao.clearNotices();dao.clearEvidence();dao.clearCandidates();dao.clearBindings();dao.clearRules()}
}
