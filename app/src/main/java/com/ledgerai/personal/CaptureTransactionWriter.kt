package com.ledgerai.personal

import androidx.room.withTransaction

/** Shared ordinary-entry repository path used by manual review AND opt-in Smart Auto.
 * Credit, goals, rewards, installments and edits keep the existing specialized VM path. */
object CaptureTransactionWriter {
    /** Revalidate inside the same transaction as the write: late conflicts/review cannot race auto-save. */
    suspend fun commitAutomatic(db:LedgerDatabase,id:String,allowed:()->Boolean):Boolean=db.withTransaction {
        if(!allowed())return@withTransaction false
        val row=CaptureRepository(db).automatic(id)?:return@withTransaction false
        if(!supports(db,row))return@withTransaction false
        commit(db,row,ReviewedWrite.confirm("capture:$id",row,null,0,false));true
    }
    suspend fun supports(db:LedgerDatabase,e:Entry):Boolean {
        val accounts=db.ledger().currentAccounts()
        return e.type in listOf("Expense","Income","Refund","Transfer")&&e.goalId.isBlank()&&e.billId.isBlank()&&e.method!="balance_adjustment_in"&&e.method!="balance_adjustment_out"&&db.ledger().entry(e.id)==null&&accounts.any {it.id==e.account&&it.type in setOf("Bank","E-wallet","Cash") }&&(e.destination.isBlank()||accounts.any {it.id==e.destination&&it.type in setOf("Bank","E-wallet","Cash")})
    }
    suspend fun commit(db:LedgerDatabase,e:Entry,reviewed:ReviewedWrite,allowDuplicate:Boolean=false)=db.withTransaction {
        reviewed.verify(e,null,0,false)
        db.agentState().commit(reviewed.requestId)?.let {c->reviewed.matches(c);require(db.ledger().entry(c.entityId)?.takeUnless {it.deleted}?.copy(created=0)==e.copy(created=0)){"Saved transaction changed"};return@withTransaction}
        require(supports(db,e)){"This transaction needs the full review form"}
        reviewed.verifyDraft(if(reviewed.draftKey!=null)db.agentState().draft(reviewed.draftKey)else null)
        val dao=db.ledger();Finance.validate(e,dao.currentAccounts())
        require(allowDuplicate||dao.currentEntries().none {Finance.duplicate(e,it)}){"Possible duplicate. Review the existing transaction first."}
        if(e.type in listOf("Expense","Income","Refund"))require(dao.currentCategories().any {it.name==e.category&&!it.archived}){"Choose an existing category"}
        val capture=CaptureRepository(db);capture.beforeCommit(reviewed.requestId,e)
        dao.put(e)
        if(e.type=="Transfer"&&e.transferFee>0)dao.put(Entry(id="transfer-fee-${e.id}",amount=e.transferFee,account=e.account,date=e.date,merchant="${e.merchant} · transfer fee",category="Fees & Taxes",method="transfer_fee",note="Linked transfer ${e.id}"))
        db.agentState().insertCommit(FinancialCommit(reviewed.requestId,"transaction",reviewed.payloadHash,e.id,System.currentTimeMillis()))
        capture.afterCommit(reviewed.requestId,e)
    }
}
