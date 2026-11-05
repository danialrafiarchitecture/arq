package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class LoanPresentationTest {
    @Test fun closedPartialPlanIsNotSettled() {
        val plan=InstallmentPlan(id="plan",months=3,status="Closed")
        val bills=listOf(Bill(id="a",installmentId="plan",status="Paid"),Bill(id="b",installmentId="plan",status="Cancelled"))
        val entries=listOf(Entry(billId="a",date="2026-09-20"))
        assertFalse(LoanPresentation.settledRecently(plan,bills,entries,LocalDate.of(2026,9,25)))
    }
    @Test fun onlyFullyPaidRecentPlanIsSettled() {
        val plan=InstallmentPlan(id="plan",months=2)
        val bills=listOf(Bill(id="a",installmentId="plan",status="Paid"),Bill(id="b",installmentId="plan",status="Paid"))
        assertTrue(LoanPresentation.settledRecently(plan,bills,listOf(Entry(billId="b",date="2026-09-20")),LocalDate.of(2026,9,25)))
        assertFalse(LoanPresentation.settledRecently(plan,bills,listOf(Entry(billId="b",date="2026-01-20")),LocalDate.of(2026,9,25)))
    }
}
