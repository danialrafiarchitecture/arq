package com.ledgerai.personal

import java.time.LocalDate

/** Missing edit slots mean retain the selected occurrence's actual value, not a guessed default. */
object BillReviewBinding {
    data class Edit(val amount:Long?,val source:String?,val category:String?,val due:String?,val effectiveFrom:String) {
        fun payload():List<Any?> = if(source==null&&category==null&&due==null)listOf(amount,effectiveFrom)
            else listOf(amount,effectiveFrom,source,category,due)
    }
    fun prepare(p:AiProposal,original:Bill,accounts:List<Account>,categories:List<Category>):Edit {
        require(p.action=="bill_edit"&&p.targetId==original.id)
        require(original.installmentId.isBlank()&&original.loanAccount.isBlank()) {"Open the loan plan to change this bill"}
        require(p.destination.isBlank()&&p.months==0&&p.rate.isBlank()&&Money.parse(p.fee.ifBlank {"0"})==0L) {"Change the bill amount, due date, payment account or category. Installment terms belong to Loans."}
        val amount=p.amount.takeIf(String::isNotBlank)?.let {Money.parse(it).also {value->require(value in 1..Money.MAX){"Enter a positive amount"}}}
        val source=p.account.takeIf(String::isNotBlank)?.let {value->
            requireNotNull(accounts.filter {it.id==value||it.name.equals(value,true)}.singleOrNull()) {"Choose an existing payment account"}.id
        }
        val category=p.category.takeIf(String::isNotBlank)?.let {value->
            requireNotNull(categories.firstOrNull {it.name==value&&it.group=="Expense"&&!it.archived}) {"Choose an existing expense category"}.name
        }
        // Legacy price proposals copied the effective date into both date slots.
        val dueChanged=p.changedFields?.contains("date")?: (p.date.isNotBlank()&&p.date!=p.effectiveFrom)
        val due=p.date.takeIf {dueChanged&&it.isNotBlank()}?.also {LocalDate.parse(it)}
        val effective=p.effectiveFrom.ifBlank {original.due}.also {LocalDate.parse(it)}
        require(amount!=null||source!=null||category!=null||due!=null) {"Choose a bill detail to change"}
        return Edit(amount,source,category,due,effective)
    }
    fun apply(row:Bill,edit:Edit):Bill {
        require(row.status=="Active"&&row.installmentId.isBlank()&&row.loanAccount.isBlank()) {"Open an unpaid bill to change it"}
        require(edit.amount==null||edit.amount in 1..Money.MAX) {"Enter a positive amount"}
        require(edit.amount!=null||edit.source!=null||edit.category!=null||edit.due!=null) {"Choose a bill detail to change"}
        val due=edit.due?:row.due
        LocalDate.parse(due)
        return row.copy(amount=edit.amount?:row.amount,account=edit.source?:row.account,category=edit.category?:row.category,
            due=due,anchor=if(due!=row.due)LocalDate.parse(due).dayOfMonth else row.anchor)
    }
}

fun LedgerViewModel.applyReviewedBillEdit(original:Bill,edit:BillReviewBinding.Edit,requestId:String,done:()->Unit)=run {
    commitReviewedMutation(requestId,"bill_edit",original.id,edit.payload()) {
        val dao=db.ledger()
        require(dao.bill(original.id)==original) {"This bill changed. Reopen its review."}
        require(original.status=="Active"&&original.installmentId.isBlank()&&original.loanAccount.isBlank()) {"Open an unpaid bill to change it"}
        edit.source?.let {source->require(dao.currentAccounts().any {it.id==source}) {"Choose an existing payment account"}}
        edit.category?.let {category->require(dao.currentCategories().any {it.name==category&&it.group=="Expense"&&!it.archived}) {"Choose an existing expense category"}}
        val cutoff=LocalDate.parse(edit.effectiveFrom)
        BillOccurrences.refresh(db,cutoff.plusMonths(1))
        // Refresh can convert a legacy recurring bill into a template for the first time.
        val materialized=dao.bill(original.id)
        val templateId=materialized?.templateId?.ifBlank {original.templateId}?:original.templateId
        val row=if(templateId.isBlank())materialized else dao.currentBills()
            .filter {it.templateId==templateId&&it.status=="Active"&&it.due>=edit.effectiveFrom}.minByOrNull {it.due}
        requireNotNull(row) {"No unpaid bill in this period"};require(row.status=="Active") {"Open an unpaid bill to change it"}
        val recurrence=BillOccurrences.recurrence(dao.currentTemplates().firstOrNull {it.id==row.templateId},row.due)
        BillOccurrences.save(db,BillReviewBinding.apply(row,edit).copy(recurrence=recurrence))
    }
    message.value="Bill updated"
    aiChat.value=(aiChat.value+AiChatMessage("arq.","Bill updated · ${original.name}",viewPage="Bills")).takeLast(24)
    done()
}
