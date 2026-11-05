package com.ledgerai.personal

import androidx.room.withTransaction
import java.time.LocalDate
import java.time.YearMonth
import java.math.RoundingMode

object ScheduledFinance {
    data class Part(val due:LocalDate,val principal:Long,val interest:Long) {val total:Long get()=principal+interest}
    fun schedule(principal:Long,interest:Long,months:Int,first:LocalDate):List<Part> {
        require(principal in 1..Money.MAX && interest in 0..Money.MAX && principal+interest<=Money.MAX)
        require(months in 1..120 && principal>=months) {"Use 1–120 months and at least one rupiah of principal per month"}
        return (0 until months).map {i->Part(first.plusMonths(i.toLong()),principal/months+(if(i<principal%months)1 else 0),interest/months+(if(i<interest%months)1 else 0))}
    }
    fun tax(interest:Long,basisPoints:Int):Long {
        require(basisPoints in 0..10000)
        return interest.toBigDecimal().multiply(basisPoints.toBigDecimal()).divide(10000.toBigDecimal(),0,RoundingMode.HALF_UP).longValueExact()
    }
    fun monthlyEntries(account:Account,date:LocalDate,entries:List<Entry> = emptyList()):List<Entry> {
        val gross=if(account.interestMode=="Daily annual")CreditEngine.dailyInterest(account,entries,LocalDate.parse(account.interestStart.ifBlank {date.minusMonths(1).toString()}),date,account.annualRate) else account.monthlyInterest
        val tag="monthly-${account.id}-${YearMonth.from(date)}"
        return listOf(Triple("interest",gross,"Income"),Triple("interest-tax",tax(gross,account.interestTaxBps),"Expense"),Triple("admin-fee",account.adminFee,"Expense"),Triple("card-fee",account.cardFee,"Expense")).filter {it.second>0}.map {(kind,amount,type)->
            Entry(id="$tag-$kind",type=type,amount=amount,account=account.id,date=date.toString(),merchant="${account.name} · ${kind.replace('-',' ')}",category=if(type=="Income")"Interest & Rewards" else "Fees & Taxes",method="monthly_account",note="Automatic monthly account posting")
        }
    }
    suspend fun postDue(db:LedgerDatabase,today:LocalDate=LocalDate.now()) {
        BillOccurrences.refresh(db,today=today);BudgetRollover.refresh(db,YearMonth.from(today))
        db.withTransaction {
            val dao=db.ledger()
            val entries=dao.currentEntries().toMutableList()
            val knownIds=dao.allEntries().mapTo(mutableSetOf()) {it.id}
            dao.currentAccounts().filter {it.monthlyEnabled && it.nextPosting.isNotBlank() && it.type in listOf("Bank","E-wallet","Savings")}.forEach {account->
                var date=LocalDate.parse(account.nextPosting);var count=0
                while(date<=today && count++<120) {
                    val periodAccount=account.copy(interestStart=if(count==1)account.interestStart else date.minusMonths(1).withDayOfMonth(minOf(account.postingDay,date.minusMonths(1).lengthOfMonth())).toString())
                    monthlyEntries(periodAccount,date,entries).forEach {if(knownIds.add(it.id)){dao.put(it);entries.add(it)}}
                    val next=date.plusMonths(1);date=next.withDayOfMonth(minOf(account.postingDay.coerceIn(1,31),next.lengthOfMonth()))
                }
                if(date.toString()!=account.nextPosting)dao.put(account.copy(nextPosting=date.toString(),interestStart=date.minusMonths(1).withDayOfMonth(minOf(account.postingDay,date.minusMonths(1).lengthOfMonth())).toString()))
            }
        }
    }
}

data class InstallmentDraft(val months:Int,val interest:Long,val firstDue:LocalDate,val source:String,val method:String="Fixed interest",val rate:String="0")

suspend fun LedgerViewModel.createInstallmentInTransaction(plan:InstallmentPlan) {
    val dao=db.ledger();val accountsNow=dao.currentAccounts();val entriesNow=dao.currentEntries()
    require(accountsNow.any {it.id==plan.sourceAccount && it.type!="Credit"}) {"Choose a non-credit payment account"}
    LocalDate.parse(plan.firstDue) // Historical purchases may legitimately have overdue payments.
    val allPlans=dao.currentInstallments();val active=dao.activeBills()
    val reserved=active.filter {b->b.installmentId.isNotEmpty() && if(plan.loanAccount.isNotEmpty())b.loanAccount==plan.loanAccount else allPlans.any {it.id==b.installmentId && it.counterparty.equals(plan.counterparty,true)}}.sumOf {it.principalAmount}
    val outstanding=if(plan.loanAccount.isNotEmpty()) {
        val account=accountsNow.first {it.id==plan.loanAccount};require(account.type=="Credit")
        -Finance.balance(account,entriesNow)
    } else {
        require(plan.counterparty.isNotBlank()) {"Choose a lender"}
        entriesNow.filter {it.merchant.trim().equals(plan.counterparty,true)}.sumOf {when(it.type){"Borrow"->it.amount;"Repay"->-it.amount;else->0L}}
    }
    require(plan.principal<=outstanding-reserved) {"Plan principal exceeds the debt not already assigned to installments"}
    val schedule=CreditEngine.schedule(plan.principal,plan.months,LocalDate.parse(plan.firstDue),plan.interestMethod,plan.monthlyRate,plan.interest)
    val cycle=accountsNow.firstOrNull {it.id==plan.loanAccount}?.takeIf {it.statementDay>0 && it.dueDay>0}?.let {a->CreditEngine.cycle(LocalDate.parse(entriesNow.firstOrNull {it.id==plan.originEntry}?.date?:plan.createdDate),a.statementDay,a.dueDay)}
    dao.put(plan.copy(interest=schedule.sumOf {it.interest},statementDate=cycle?.statement?.toString().orEmpty(),calculatedSchedule=com.google.gson.Gson().toJson(schedule.map {listOf(it.due.toString(),it.principal.toString(),it.interest.toString(),it.fee.toString())})))
    schedule.forEachIndexed {i,part->dao.put(Bill(id="${plan.id}-${i+1}",name=plan.name,plan="Installment ${i+1}/${plan.months}",amount=part.total,account=plan.sourceAccount,category="Debt Payments",due=part.due.toString(),recurrence="Once",loanAccount=plan.loanAccount,installmentId=plan.id,principalAmount=part.principal,interestAmount=part.interest))}
    syncCreditBills(setOf(plan.loanAccount))
}
fun LedgerViewModel.saveInstallment(plan:InstallmentPlan,done:()->Unit={})=run {commitReviewedMutation("plan-create-${plan.id}","plan_create",plan.id,plan) {require(db.ledger().currentInstallments().none {it.id==plan.id}) {"This schedule changed. Reopen it before editing."};createInstallmentInTransaction(plan)};done()}
suspend fun LedgerViewModel.payInstallmentInTransaction(bill:Bill,paidOn:String=LocalDate.now().toString()) {
    val dao=db.ledger();val plan=dao.currentInstallments().first {it.id==bill.installmentId}
    val entries=dao.currentEntries();val accounts=dao.currentAccounts()
    require(accounts.any {it.id==bill.account && it.type!="Credit"}) {"Choose a non-credit payment account"}
    val remaining=if(plan.loanAccount.isNotBlank())-Finance.balance(accounts.first {it.id==plan.loanAccount},entries) else entries.filter {it.merchant.trim().equals(plan.counterparty,true)}.sumOf {when(it.type){"Borrow"->it.amount;"Repay"->-it.amount;else->0L}}
    require(bill.principalAmount<=remaining) {"Outstanding principal changed. Review the plan before paying."}
    val principal=Entry(date=paidOn,id="installment-principal-${bill.id}",type=if(plan.loanAccount.isNotBlank())"Loan payment" else "Repay",amount=bill.principalAmount,account=bill.account,destination=plan.loanAccount,merchant=plan.counterparty.ifBlank {plan.name},category="Debt Payments",billId=bill.id,note=bill.plan)
    if(principal.amount>0){Finance.validate(principal,accounts);dao.put(principal)}
    if(bill.interestAmount>0)dao.put(Entry(date=paidOn,id="installment-interest-${bill.id}",amount=bill.interestAmount,account=bill.account,merchant="${plan.name} interest",category="Fees & Taxes",billId=bill.id,note=bill.plan))
    if(bill.feeAmount>0)dao.put(Entry(date=paidOn,id="installment-fee-${bill.id}",amount=bill.feeAmount,account=bill.account,merchant="${plan.name} fee",category="Fees & Taxes",billId=bill.id))
    dao.put(bill.copy(status="Paid"));syncCreditBills(setOf(plan.loanAccount))
}
fun LedgerViewModel.cancelInstallment(plan:InstallmentPlan,done:()->Unit={})=run {
    db.withTransaction {val dao=db.ledger();dao.activeBills().filter {it.installmentId==plan.id}.forEach {dao.put(it.copy(status="Cancelled"))};syncCreditBills(setOf(plan.loanAccount))};done()
}
