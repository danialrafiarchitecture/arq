package com.ledgerai.personal

import androidx.room.withTransaction
import java.security.MessageDigest
import kotlin.math.abs

data class BalanceReview(val requestId:String,val accountId:String,val previous:Long,val actual:Long,val reason:String)

object BalanceReconciliation {
    fun delta(review:BalanceReview):Long {
        require(review.requestId.isNotBlank()&&review.reason.isNotBlank()) {"Add a reason for this adjustment"}
        require(review.actual in -Money.MAX..Money.MAX)
        val value=Math.subtractExact(review.actual,review.previous)
        require(value!=0L&&value in -Money.MAX..Money.MAX){"Balance already matches or adjustment exceeds the limit"}
        return value
    }
    suspend fun confirm(db:LedgerDatabase,review:BalanceReview):String = db.withTransaction {
        val value=delta(review)
        val hash=MessageDigest.getInstance("SHA-256").digest(com.google.gson.Gson().toJson(review).toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it)}
        val state=db.agentState()
        state.commit(review.requestId)?.let {require(it.payloadHash==hash){"Review changed. Start a new adjustment."};return@withTransaction it.entityId}
        val dao=db.ledger();val account=dao.allAccounts().first {it.id==review.accountId}
        require(account.type!="Credit"){"Adjust credit balances through loan payments"}
        require(Finance.balance(account,dao.currentEntries())==review.previous){"Balance changed. Review the current balance again."}
        val id="adjustment-${review.requestId}"
        val entry=Entry(id=id,type="Balance adjustment",amount=abs(value),account=account.id,merchant="Balance adjustment",category="Balance adjustment",method=if(value>0)"balance_adjustment_in"else"balance_adjustment_out",note=review.reason)
        Finance.validate(entry,dao.allAccounts())
        dao.put(entry)
        state.insertAdjustment(BalanceAdjustment(review.requestId,account.id,id,review.previous,review.actual,value,review.reason,System.currentTimeMillis()))
        state.insertCommit(FinancialCommit(review.requestId,"balance_adjustment",hash,id,System.currentTimeMillis()))
        id
    }
}
