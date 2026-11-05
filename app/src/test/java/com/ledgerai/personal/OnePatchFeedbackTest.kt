package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

/** Synthetic expected values derived from feedback; no private export is bundled. */
class OnePatchFeedbackTest {
    @Test fun existingBillPaymentPreparesNativeOccurrenceAndNeverFabricatesAnAmount() {
        val today=LocalDate.of(2026,11,2)
        val bill=Bill(id="existing-subscription",name="ChatGPT Plus",amount=34900000,account="wallet",due="2026-11-01")
        val s=FinancialSnapshot(listOf(Account(id="wallet",name="GoPay"),Account(id="bank",name="Jago Visa")),emptyList(),listOf(bill),emptyList(),emptyList(),emptyList(),today)
        val tools=AgentTools(s,java.time.YearMonth.from(today),emptyList(),emptyList(),request="Lunasi tagihan ChatGPT Plus kemarin pake Jago Visa")
        tools.prepareBillPayment(mapOf("target" to "ChatGPT Plus","source" to "Jago Visa","date" to "2026-11-01"))
        assertEquals("bill_settle",tools.proposal?.action);assertEquals(bill.id,tools.proposal?.targetId)
        assertEquals(bill.amount,Money.parse(tools.proposal!!.amount));assertEquals("bank",tools.proposal?.account)
        assertEquals("Active",bill.status);assertTrue(s.entries.isEmpty())
    }
    @Test fun topupRetainsExplicitSeparateAdminFee() {
        assertEquals(100000L,ExplicitFinancialTerms.transferFee("topup gopay 99k dari bca admin 1k"))
        assertNull(ExplicitFinancialTerms.transferFee("transfer 99k dari rekening pertama ke dompet"))
    }
    @Test fun paymentCountIsNotAnInterestRate() {
        assertEquals(2,ExplicitFinancialTerms.paymentCount("GoPay Later bunga 2% yang dibayar 2 kali"))
        assertNull(ExplicitFinancialTerms.paymentCount("bunga 2%"))
    }
    @Test fun recurringDayIsSeparateFromCreationAndClampedOccurrence() {
        assertEquals(10,ExplicitFinancialTerms.recurringDay("BPJS 151.5rb pake GoPay setiap tgl 10"))
        assertEquals(LocalDate.of(2026,11,10),ExplicitFinancialTerms.nextDue(10,LocalDate.of(2026,11,2)))
        assertEquals(LocalDate.of(2027,2,28),ExplicitFinancialTerms.nextDue(31,LocalDate.of(2027,2,2)))
        assertEquals(LocalDate.of(2026,12,1),ExplicitFinancialTerms.nextDue(1,LocalDate.of(2026,11,2)))
    }
    @Test fun productionBillSkillUsesLiteralDueDayAndMonthlyReadUsesFullWindow() {
        val today=LocalDate.of(2026,11,2)
        val s=FinancialSnapshot(listOf(Account(id="wallet",name="GoPay")),emptyList(),listOf(
            Bill(id="b1",name="Utility",amount=1000000,account="wallet",due="2026-11-10"),
            Bill(id="b2",name="Subscription",amount=2000000,account="wallet",due="2026-11-30")),emptyList(),emptyList(),emptyList(),today)
        val tools=AgentTools(s,java.time.YearMonth.from(today),emptyList(),emptyList(),request="Tambahkan tagihan BPJS 151.5rb setiap tgl 10")
        tools.prepareBill(mapOf("name" to "BPJS","amount" to "151500","date" to today.toString(),"recurrence" to "Once"))
        assertEquals("2026-11-10",tools.proposal?.date)
        assertEquals(10,tools.proposal?.recurrenceDay)
        assertEquals("Monthly",tools.proposal?.type)
        val query=AgentTools(s,java.time.YearMonth.from(today),emptyList(),emptyList(),request="Berapa total tagihanku lewat GoPay?")
        val result=query.read("bills","today","GoPay")
        assertEquals(2,result["unpaid_count"])
        assertEquals("2026-11-01 — 2026-11-30",result["period"])
    }
}
