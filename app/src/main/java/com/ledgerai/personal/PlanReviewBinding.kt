package com.ledgerai.personal

import java.time.LocalDate

/** Only schedule terms are mutable here; the original financed principal/history stay fixed. */
object PlanReviewBinding {
    data class Review(val plan:InstallmentPlan,val firstUnpaidDue:String?,val retainAmounts:Boolean)
    fun requireSameIdentity(stored:InstallmentPlan,reviewed:InstallmentPlan) {
        require(stored.id==reviewed.id&&stored.principal==reviewed.principal&&stored.originEntry==reviewed.originEntry&&
            stored.loanAccount==reviewed.loanAccount&&stored.counterparty==reviewed.counterparty&&stored.createdDate==reviewed.createdDate&&stored.name==reviewed.name) {
            "The original purchase principal is fixed. Review the payment schedule instead."
        }
    }
    fun prepare(p:AiProposal,original:InstallmentPlan,accounts:List<Account>,bills:List<Bill>):Review {
        require(p.action=="loan_edit"&&p.targetId==original.id)
        require(p.amount.isBlank()||Money.parse(p.amount)==original.principal) {"The original purchase principal is fixed. Review the payment schedule instead."}
        require(p.destination.isBlank()&&p.category.isBlank()&&Money.parse(p.fee.ifBlank {"0"})==0L) {"Use the plan's payment account, dates or interest settings. Other transaction fields do not change a loan schedule."}
        val rows=bills.filter {it.installmentId==original.id}
        val paid=rows.any {it.status=="Paid"}
        require(!paid||p.months==0||p.months==original.months) {"This plan has paid history. Change its unpaid payment dates or amounts without changing the payment count."}
        require(p.months in 0..120) {"Use 1–120 payments"}
        val source=if(p.account.isBlank())original.sourceAccount else {
            val account=requireNotNull(accounts.filter {it.id==p.account||it.name.equals(p.account,true)}.singleOrNull()) {"Choose an existing payment account"}
            require(account.type!="Credit") {"Choose a non-credit payment account"};account.id
        }
        val methodChanged=p.changedFields?.contains("interestMethod")?:p.rate.isNotBlank()
        val method=if(methodChanged)p.interestMethod.takeUnless {it.isBlank()||it=="Unspecified"}?:original.interestMethod else original.interestMethod
        require(method in CreditEngine.methods)
        val rate=p.rate.ifBlank {original.monthlyRate};CreditEngine.rate(rate)
        val due=p.date.ifBlank {p.effectiveFrom}.takeIf(String::isNotBlank)?.also {LocalDate.parse(it)}
        if(paid&&due!=null)require(rows.any {it.status=="Active"}) {"There are no unpaid payments to reschedule"}
        val retain=rows.any {it.status=="Active"}&&p.changedFields?.none {it in setOf("amount","months","rate","interestMethod")}==true
        return Review(original.copy(sourceAccount=source,months=if(p.months>0)p.months else original.months,
            firstDue=if(!paid)due?:original.firstDue else original.firstDue,monthlyRate=rate,interestMethod=method),due.takeIf {paid},retain)
    }
}

object PlanScheduleReview {
    fun retain(rows:List<Bill>,first:LocalDate?):List<CreditEngine.Part> = rows.mapIndexed {i,b->
        CreditEngine.Part(if(i==0&&first!=null)first else LocalDate.parse(b.due),b.principalAmount,b.interestAmount,b.feeAmount)
    }
    fun calculate(principal:Long,months:Int,first:LocalDate,method:String,rate:String,interest:Long,rows:List<Bill>):List<CreditEngine.Part> {
        val base=CreditEngine.schedule(principal,months,first,method,rate,interest)
        val totalFees=rows.fold(0L){sum,b->require(b.feeAmount>=0);Math.addExact(sum,b.feeAmount)}
        val result=base.mapIndexed {i,part->part.copy(fee=if(rows.size==base.size)rows[i].feeAmount else totalFees/base.size+if(i==base.lastIndex)totalFees%base.size else 0)}
        CreditEngine.validate(principal,result)
        return result
    }
}
