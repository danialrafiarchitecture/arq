package com.ledgerai.personal

import androidx.room.withTransaction

data class PlanDeletionPreview(val bills:Int,val transactions:Int,val hasOpeningBalance:Boolean)

object LoanPlanDeletion {
    suspend fun preview(db:LedgerDatabase,planId:String):PlanDeletionPreview {
        val dao=db.ledger()
        val plan=dao.currentInstallments().firstOrNull {it.id==planId}?:error("Payment plan no longer exists")
        val billIds=dao.currentBills().filter {it.installmentId==planId}.map {it.id}.toSet()
        val linked=dao.allEntries().filter {it.id==plan.originEntry || it.billId in billIds || (plan.originEntry.isNotBlank() && it.id=="transfer-fee-${plan.originEntry}")}
        val opening=plan.originEntry.isBlank() && plan.loanAccount.isNotBlank() && dao.currentAccounts().any {it.id==plan.loanAccount && it.opening<0}
        return PlanDeletionPreview(billIds.size,linked.size,opening)
    }

    suspend fun delete(db:LedgerDatabase,planId:String)=db.withTransaction {
        val dao=db.ledger()
        val plan=dao.currentInstallments().firstOrNull {it.id==planId}?:error("Payment plan no longer exists")
        val bills=dao.currentBills().filter {it.installmentId==planId}
        val billIds=bills.map {it.id}.toSet()
        val linked=dao.allEntries().filter {it.id==plan.originEntry || it.billId in billIds || (plan.originEntry.isNotBlank() && it.id=="transfer-fee-${plan.originEntry}")}
        val rewards=dao.currentRewards().filter {it.entryId in linked.map {e->e.id}}
        rewards.forEach {if(it.receivedEntry.isNotBlank())dao.removeEntryPermanently(it.receivedEntry);dao.removeRewards(it.entryId)}
        linked.forEach {dao.removeEntryPermanently(it.id)}
        bills.forEach {dao.removeBill(it.id)}
        dao.removePlanHistory(planId)
        dao.removeInstallment(planId)
        val loan=dao.currentAccounts().firstOrNull {it.id==plan.loanAccount && it.type=="Credit"}
        if(loan!=null) {
            val reserved=dao.currentBills().filter {it.loanAccount==loan.id && it.status=="Active" && it.installmentId.isNotEmpty()}.sumOf {it.principalAmount}
            val remaining=(-Finance.balance(loan,dao.currentEntries())-reserved).coerceAtLeast(0)
            val reminder=dao.bill("credit-${loan.id}")
            if(remaining==0L && reminder!=null)dao.removeBill(reminder.id)
        }
    }
}
