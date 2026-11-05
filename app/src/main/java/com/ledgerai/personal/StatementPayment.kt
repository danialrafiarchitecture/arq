package com.ledgerai.personal

import androidx.room.withTransaction

fun LedgerViewModel.payCreditStatement(account:String,due:String,source:String,expected:Long,done:()->Unit)=run {
    db.withTransaction {
        val dao=db.ledger()
        val rows=dao.currentBills().filter {it.loanAccount==account && it.due==due && it.status=="Active"}
        require(rows.isNotEmpty() && rows.sumOf {it.amount}==expected){"Statement changed. Review the updated total."}
        require(rows.all {it.installmentId.isNotBlank()}){"Record unassigned opening-balance payments individually."}
        require(dao.currentAccounts().any {it.id==source && it.type!="Credit"}){"Choose a payment account"}
        rows.forEach {payInstallmentInTransaction(it.copy(account=source))}
    };done()
}
