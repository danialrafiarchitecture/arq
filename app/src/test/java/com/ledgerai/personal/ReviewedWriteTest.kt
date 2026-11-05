package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class ReviewedWriteTest {
    @Test fun installmentReviewUsesPortableExplicitDateAndBindsAllFinancialTerms() {
        val row=Entry(id="purchase",amount=30000000,account="credit")
        val schedule=InstallmentDraft(3,600000,java.time.LocalDate.of(2026,12,10),"bank","Monthly flat","2")
        val proof=ReviewedWrite.confirm("installment",row,schedule,450000,false)
        proof.verify(row,schedule.copy(firstDue=java.time.LocalDate.parse("2026-12-10")),450000,false)
        assertTrue(runCatching {proof.verify(row,schedule.copy(months=6),450000,false)}.isFailure)
        assertTrue(runCatching {proof.verify(row,schedule.copy(firstDue=schedule.firstDue.plusDays(1)),450000,false)}.isFailure)
        assertTrue(runCatching {proof.verify(row,schedule,0,false)}.isFailure)
    }
    @Test fun staleReviewCannotChangeMoneyOrFeeAndClockDoesNotBreakRetry() {
        val row=Entry(id="stable",type="Transfer",amount=9900000,transferFee=100000,account="bank",destination="wallet")
        val proof=ReviewedWrite.confirm("request",row,null,0,false)
        proof.verify(row.copy(created=row.created+9999),null,0,false)
        assertTrue(runCatching {proof.verify(row.copy(transferFee=0),null,0,false)}.isFailure)
        assertTrue(runCatching {proof.verify(row.copy(amount=10000000),null,0,false)}.isFailure)
        proof.matches(FinancialCommit("request","transaction",proof.payloadHash,"stable",1))
        assertTrue(runCatching {proof.matches(FinancialCommit("request","transaction","other","stable",1))}.isFailure)
    }
}
