package com.ledgerai.personal

import java.time.LocalDate

object LoanPresentation {
    fun active(plan:InstallmentPlan,bills:List<Bill>)=plan.status=="Active" && bills.any {it.installmentId==plan.id && it.status=="Active"}
    fun settledRecently(plan:InstallmentPlan,bills:List<Bill>,entries:List<Entry>,today:LocalDate=LocalDate.now()):Boolean {
        val parts=bills.filter {it.installmentId==plan.id}
        if(parts.isEmpty() || parts.any {it.status!="Paid"})return false
        val paidIds=parts.map {it.id}.toSet()
        val latestPayment=entries.filter {it.billId in paidIds}.maxOfOrNull {it.date}
        return latestPayment!=null && latestPayment>=today.minusMonths(6).toString()
    }
}
