package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class BalanceReconciliationTest {
    @Test fun correctionsAffectBalanceButNotIncomeOrSpending() {
        val account=Account(id="a",opening=185000000)
        val review=BalanceReview("r",account.id,185000000,180000000,"Statement correction")
        val delta=BalanceReconciliation.delta(review)
        assertEquals(-5000000L,delta)
        val out=Entry(type="Balance adjustment",method="balance_adjustment_out",account=account.id,amount=-delta)
        Finance.validate(out,listOf(account))
        assertEquals(180000000L,Finance.balance(account,listOf(out)))
        assertEquals(180000000L,Finance.balances(listOf(account),listOf(out))[account.id])
        assertEquals(0L,Finance.total(listOf(out),"Expense"))
        assertEquals(0L,Finance.total(listOf(out),"Income"))
        assertEquals(account.opening+5000000,Finance.balance(account,listOf(out.copy(method="balance_adjustment_in"))))
    }
}
