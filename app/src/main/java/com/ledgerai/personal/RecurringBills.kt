package com.ledgerai.personal

import androidx.room.withTransaction
import com.google.gson.Gson
import com.google.gson.JsonParser
import java.time.LocalDate
import java.time.YearMonth

data class BillRevision(val effectiveFrom:String,val bill:Bill)
data class RecurringSeries(val revisions:List<BillRevision>,val status:String="Active")

object BillOccurrences {
    private val gson=Gson()
    fun series(template:BillTemplate):RecurringSeries {
        val json=JsonParser.parseString(template.payload).asJsonObject
        return if(json.has("revisions"))gson.fromJson(json,RecurringSeries::class.java) else gson.fromJson(json,Bill::class.java).let {RecurringSeries(listOf(BillRevision(it.due,it)),it.status)}
    }
    fun recurrence(template:BillTemplate?,due:String):String=template?.let {series(it).revisions.lastOrNull {r->r.effectiveFrom<=due}?.bill?.recurrence}?:"Once"
    suspend fun refresh(db:LedgerDatabase,through:LocalDate=YearMonth.now().plusMonths(1).atEndOfMonth(),today:LocalDate=LocalDate.now())=db.withTransaction {
        val dao=db.ledger();val end=maxOf(YearMonth.from(today).plusMonths(1).atEndOfMonth(),through);val historyStart=YearMonth.from(today).minusMonths(6).atDay(1)
        val entries=dao.currentEntries();val payments=entries.map {it.billId}.toSet();val entriesByBill=entries.filter {it.billId.isNotEmpty()}.groupBy {it.billId}
        val templates=dao.currentTemplates().associateBy {it.id }.toMutableMap()
        dao.currentBills().filter {it.recurrence!="Once" && it.templateId.isEmpty() && it.installmentId.isEmpty()}.forEach {old->
            if(old.id !in templates){val template=BillTemplate(old.id,gson.toJson(RecurringSeries(listOf(BillRevision(old.due,old)),old.status)));dao.put(template);templates[old.id]=template}
            entriesByBill[old.id].orEmpty().groupBy {Regex("Payment for (\\d{4}-\\d{2}-\\d{2})").find(it.note)?.groupValues?.get(1)?:it.date}.forEach {(date,posted)->
                val id="history-${old.id}-$date"
                if(date!=old.due && dao.bill(id)==null)dao.put(old.copy(id=id,due=date,amount=posted.sumOf {it.amount},recurrence="Once",status="Paid",templateId=old.id))
            }
            dao.put(old.copy(recurrence="Once",templateId=old.id))
        }
        // Remove only unposted generated projections beyond next month. Paid history is permanent.
        dao.currentBills().filter {it.templateId.isNotEmpty() && it.due>end.toString() && it.status in listOf("Active","Paused") && it.id !in payments}.forEach {dao.removeBill(it.id)}
        dao.currentTemplates().forEach {stored->
            val spec=series(stored);if(spec.status !in listOf("Active","Paused"))return@forEach
            val revisions=spec.revisions.sortedBy {it.effectiveFrom}
            val existing=dao.currentBills().filter {it.templateId==stored.id}.map {it.due}.toMutableSet()
            revisions.forEachIndexed {i,revision->
                val template=revision.bill;val until=revisions.getOrNull(i+1)?.effectiveFrom
                var due=LocalDate.parse(template.due);var guard=0
                while(due<=end && (until==null || due.toString()<until) && guard++<10000){
                    if(due>=historyStart && due.toString()>=revision.effectiveFrom && existing.add(due.toString()))dao.put(template.copy(id="occ-${stored.id}-$due",due=due.toString(),status=spec.status,recurrence="Once",templateId=stored.id))
                    val next=Finance.nextDate(due,template.recurrence,template.anchor);if(next<=due)break;due=next
                }
            }
        }
    }
    suspend fun save(db:LedgerDatabase,bill:Bill)=db.withTransaction {
        val dao=db.ledger();val old=dao.bill(bill.id)
        require(old?.status!="Paid"){"Paid bill amounts are preserved. Edit an upcoming bill to change the price."}
        if(bill.templateId.isEmpty()){dao.put(bill);refresh(db);return@withTransaction}
        val stored=dao.currentTemplates().firstOrNull {it.id==bill.templateId}?:error("Schedule not found")
        val spec=series(stored);val cutoff=old?.due?:bill.due
        val status=if(bill.status in listOf("Active","Paused"))bill.status else spec.status
        val changedStatus=old!=null && old.status!=bill.status
        val revised=if(changedStatus)spec.copy(status=status) else spec.copy(revisions=spec.revisions.filter {it.effectiveFrom<cutoff}+BillRevision(cutoff,bill.copy(templateId="",recurrence=bill.recurrence)),status=status)
        dao.put(ScheduleHistory("bill-edit-${uid()}",stored.id,1,stored.payload));dao.put(stored.copy(payload=gson.toJson(revised)))
        dao.currentBills().filter {it.templateId==stored.id && it.status in listOf("Active","Paused")}.forEach {row->
            if(changedStatus)dao.put(row.copy(status=status)) else if(row.due>=cutoff)dao.removeBill(row.id)
        }
        if(!changedStatus)dao.put(bill.copy(recurrence="Once"))
        refresh(db)
    }
    suspend fun delete(db:LedgerDatabase,bill:Bill)=db.withTransaction {
        val dao=db.ledger();require(bill.loanAccount.isBlank() && bill.installmentId.isBlank()){"Manage linked credit bills from Loans"}
        if(bill.templateId.isNotEmpty()){
            dao.currentTemplates().firstOrNull {it.id==bill.templateId}?.let {dao.put(it.copy(payload=gson.toJson(series(it).copy(status="Deleted"))))}
            dao.currentBills().filter {it.templateId==bill.templateId && it.status!="Paid"}.forEach {dao.removeBill(it.id)}
        }else {require(bill.status!="Paid"){"Paid history is preserved"};dao.removeBill(bill.id)}
    }
    data class Summary(val total:Long,val paid:Long,val unpaid:Long,val overdue:Long)
    fun summary(bills:List<Bill>,month:YearMonth,today:LocalDate=LocalDate.now()):Summary {
        val rows=bills.filter {it.due.startsWith(month.toString()) && it.status in listOf("Active","Paid")}
        val paid=rows.filter {it.status=="Paid"}.sumOf {it.amount};val unpaid=rows.filter {it.status=="Active"}.sumOf {it.amount}
        return Summary(paid+unpaid,paid,unpaid,rows.filter {it.status=="Active" && it.due<today.toString()}.sumOf {it.amount})
    }
}
