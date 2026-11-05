package com.ledgerai.personal
import androidx.room.withTransaction
fun LedgerViewModel.closeOpeningReminder(account:Account,done:()->Unit)=run {
    db.withTransaction {val dao=db.ledger();dao.bill("credit-${account.id}")?.let {dao.put(it.copy(status="Cancelled"))};syncCreditBills(setOf(account.id))};done()
}
fun LedgerViewModel.deleteLoanPlan(plan:InstallmentPlan,done:()->Unit)=run {
    LoanPlanDeletion.delete(db,plan.id)
    lastDeleted=null
    message.value="Payment plan and its linked bills and transactions deleted"
    done()
}
