package com.ledgerai.personal

import com.google.gson.Gson

fun LedgerViewModel.saveManualPlan(plan:InstallmentPlan,parts:List<CreditEngine.Part>,done:()->Unit)=saveReviewedPlan(plan,parts,"plan-create-${plan.id}",done)
fun LedgerViewModel.saveReviewedPlan(plan:InstallmentPlan,parts:List<CreditEngine.Part>,requestId:String,done:()->Unit)=run {
    commitReviewedMutation(requestId,"plan_create",plan.id,listOf(plan,CreditEngine.encode(parts))) {
        require(db.ledger().currentInstallments().none {it.id==plan.id}) {"This schedule changed. Reopen it before editing."}
        CreditEngine.validate(plan.principal,parts)
        createInstallmentInTransaction(plan.copy(interestMethod="Fixed interest",interest=parts.sumOf {it.interest}))
        val dao=db.ledger()
        parts.forEachIndexed {i,p->val b=dao.bill("${plan.id}-${i+1}")!!;dao.put(b.copy(due=p.due.toString(),principalAmount=p.principal,interestAmount=p.interest,feeAmount=p.fee,amount=p.total,manuallyAdjusted=CreditEngine.decode(plan.calculatedSchedule).getOrNull(i)!=p))}
        val saved=dao.currentInstallments().first {it.id==plan.id}
        dao.put(saved.copy(interestMethod=plan.interestMethod,monthlyRate=plan.monthlyRate,calculatedSchedule=plan.calculatedSchedule.ifEmpty {saved.calculatedSchedule}))
    };done()
}

fun LedgerViewModel.revisePlan(plan:InstallmentPlan,parts:List<CreditEngine.Part>,source:String,method:String,rate:String,calculated:String,done:()->Unit)=reviseReviewedPlan(plan,parts,source,method,rate,calculated,"plan-revision-${plan.id}-${plan.scheduleVersion}",done)
fun LedgerViewModel.reviseReviewedPlan(plan:InstallmentPlan,parts:List<CreditEngine.Part>,source:String,method:String,rate:String,calculated:String,requestId:String,done:()->Unit)=run {
    commitReviewedMutation(requestId,"plan_revise",plan.id,listOf(plan,CreditEngine.encode(parts),source,method,rate,calculated)) {
        require(method in CreditEngine.methods);CreditEngine.rate(rate)
        val dao=db.ledger();val latest=requireNotNull(dao.currentInstallments().firstOrNull {it.id==plan.id}) {"This schedule changed. Reopen it before editing."}
        PlanReviewBinding.requireSameIdentity(latest,plan)
        require(latest.scheduleVersion==plan.scheduleVersion){"This schedule changed. Reopen it before editing."}
        val old=dao.currentBills().filter {it.installmentId==plan.id}
        require(old.none {it.status=="Paid"}){"This plan has paid history. Edit its unpaid payments individually."}
        CreditEngine.validate(plan.principal,parts)
        require(dao.currentAccounts().any {it.id==source && it.type!="Credit"}){"Choose a payment account"}
        dao.put(ScheduleHistory("${plan.id}-${plan.scheduleVersion}",plan.id,plan.scheduleVersion,Gson().toJson(old)))
        old.filter {it.status=="Active"}.forEach {dao.put(it.copy(status="Replaced"))}
        val version=plan.scheduleVersion+1
        parts.forEachIndexed {i,p->dao.put(Bill(id="${plan.id}-v$version-${i+1}",name=plan.name,plan="Payment ${i+1}/${parts.size}",amount=p.total,account=source,category="Fees & Taxes",due=p.due.toString(),recurrence="Once",loanAccount=plan.loanAccount,installmentId=plan.id,principalAmount=p.principal,interestAmount=p.interest,feeAmount=p.fee,manuallyAdjusted=CreditEngine.decode(calculated).getOrNull(i)!=p))}
        dao.put(latest.copy(months=parts.size,interest=parts.sumOf {it.interest},sourceAccount=source,firstDue=parts.first().due.toString(),interestMethod=method,monthlyRate=rate,scheduleVersion=version,calculatedSchedule=calculated))
        if (plan.loanAccount.isNotBlank()) syncCreditBills(setOf(plan.loanAccount))
    };done()
}

fun LedgerViewModel.correctUnpaid(plan:InstallmentPlan,parts:List<Pair<Bill,CreditEngine.Part>>,done:()->Unit,method:String=plan.interestMethod,rate:String=plan.monthlyRate,calculated:String=plan.calculatedSchedule)=correctReviewedUnpaid(plan,parts,method,rate,calculated,"plan-revision-${plan.id}-${plan.scheduleVersion}",done)
fun LedgerViewModel.correctReviewedUnpaid(plan:InstallmentPlan,parts:List<Pair<Bill,CreditEngine.Part>>,method:String,rate:String,calculated:String,requestId:String,done:()->Unit)=correctReviewedUnpaid(plan,parts,method,rate,calculated,requestId,plan.sourceAccount,done)
fun LedgerViewModel.correctReviewedUnpaid(plan:InstallmentPlan,parts:List<Pair<Bill,CreditEngine.Part>>,method:String,rate:String,calculated:String,requestId:String,source:String,done:()->Unit)=run {
    val payload=listOf(plan,parts.map {it.first},CreditEngine.encode(parts.map {it.second}),method,rate,calculated)
    // Preserve the old payload hash for unchanged-account retries/legacy callers.
    commitReviewedMutation(requestId,"plan_correct_unpaid",plan.id,if(source==plan.sourceAccount)payload else payload+source) {
        require(method in CreditEngine.methods)
        val dao=db.ledger();require(dao.currentAccounts().any {it.id==source&&it.type!="Credit"}){"Choose a payment account"};val rows=dao.currentBills().filter {it.installmentId==plan.id}
        val active=rows.filter {it.status=="Active"}
        require(parts.size==active.size&&parts.map {it.first.id}.toSet()==active.map {it.id}.toSet()){ "Payments changed. Reopen the plan." }
        require(parts.all {(before,_)->active.first {it.id==before.id}==before}){"Payment details changed. Reopen the plan."}
        CreditEngine.validate(active.sumOf {it.principalAmount},parts.map {it.second})
        CreditEngine.rate(rate)
        val latest=requireNotNull(dao.currentInstallments().firstOrNull {it.id==plan.id}) {"This schedule changed. Reopen it before editing."}
        PlanReviewBinding.requireSameIdentity(latest,plan)
        require(latest.scheduleVersion==plan.scheduleVersion){"Plan changed. Reopen it."}
        dao.put(ScheduleHistory("${plan.id}-${plan.scheduleVersion}",plan.id,plan.scheduleVersion,Gson().toJson(rows)))
        parts.forEach {(b,p)->dao.put(b.copy(account=source,due=p.due.toString(),principalAmount=p.principal,interestAmount=p.interest,feeAmount=p.fee,amount=p.total,manuallyAdjusted=true))}
        dao.put(latest.copy(sourceAccount=source,interest=rows.filter {it.status=="Paid"}.sumOf {it.interestAmount}+parts.sumOf {it.second.interest},scheduleVersion=latest.scheduleVersion+1,interestMethod=method,monthlyRate=rate,calculatedSchedule=calculated))
        if (plan.loanAccount.isNotBlank()) syncCreditBills(setOf(plan.loanAccount))
    };done()
}
