package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test
import java.time.*
import androidx.compose.ui.text.AnnotatedString

class ScheduledFinanceTest {
    @Test fun installmentRemaindersConserveEveryRupiah() {
        val parts=ScheduledFinance.schedule(1_000_001,100_001,3,LocalDate.of(2026,1,31))
        assertEquals(1_000_001L,parts.sumOf {it.principal});assertEquals(100_001L,parts.sumOf {it.interest})
        assertEquals(LocalDate.of(2026,2,28),parts[1].due);assertEquals(LocalDate.of(2026,3,31),parts[2].due)
        assertTrue(parts.maxOf {it.principal}-parts.minOf {it.principal}<=1)
    }
    @Test fun invalidInstallmentInputsFailBeforePosting() {
        listOf(0 to 3,2 to 3,100 to 0,100 to 121).forEach {(principal,months)->assertTrue(runCatching {ScheduledFinance.schedule(principal.toLong(),0,months,LocalDate.now())}.isFailure)}
        assertTrue(runCatching {ScheduledFinance.schedule(Money.MAX,1,3,LocalDate.now())}.isFailure)
    }
    @Test fun fixedInterestTaxAndFeesHaveCorrectCategoriesAndSigns() {
        val a=Account(id="monthly",name="Bank",monthlyInterest=10000,interestTaxBps=2000,adminFee=500,cardFee=1000)
        val entries=ScheduledFinance.monthlyEntries(a,LocalDate.now())
        assertEquals(4,entries.size);assertEquals(10000L,Finance.total(entries,"Income"));assertEquals(3500L,Finance.total(entries,"Expense"));assertEquals(6500L,Finance.balance(a,entries))
        assertEquals("Interest & Rewards",entries.first().category);assertTrue(entries.drop(1).all {it.category=="Fees & Taxes"})
    }
    @Test fun monthlyEntryIdsAreStableWithinOneMonth() {
        val a=Account(id="a",monthlyInterest=1000)
        assertEquals(ScheduledFinance.monthlyEntries(a,LocalDate.of(2026,1,1)).single().id,ScheduledFinance.monthlyEntries(a,LocalDate.of(2026,1,31)).single().id)
        assertNotEquals(ScheduledFinance.monthlyEntries(a,LocalDate.of(2026,1,1)).single().id,ScheduledFinance.monthlyEntries(a,LocalDate.of(2026,2,1)).single().id)
        assertTrue(ScheduledFinance.monthlyEntries(Account(),LocalDate.now()).isEmpty())
    }
    @Test fun taxRoundsOnceToWholeRupiah() {assertEquals(201L,ScheduledFinance.tax(1003,2000));assertEquals(0L,ScheduledFinance.tax(1000,0));assertEquals(1000L,ScheduledFinance.tax(1000,10000))}
    @Test fun formattingAddsDotsAndKeepsCursorMappingBounded() {
        val transformed=RupiahVisualTransformation.filter(AnnotatedString("1000000"))
        assertEquals("1.000.000,00",transformed.text.text)
        (0..7).forEach {i->assertEquals(i,transformed.offsetMapping.transformedToOriginal(transformed.offsetMapping.originalToTransformed(i)))}
        (0..9).forEach {assertTrue(transformed.offsetMapping.transformedToOriginal(it) in 0..7)}
        assertEquals("-1.000,00",RupiahVisualTransformation.filter(AnnotatedString("-1000")).text.text)
        assertEquals("65k+100",RupiahVisualTransformation.filter(AnnotatedString("65k+100")).text.text)
    }
    @Test fun checkInsRespectSixHoursAndQuietTime() {
        val zone=ZoneId.of("Asia/Jakarta");val start=LocalDate.of(2026,1,1).atTime(6,0)
        val epoch=start.atZone(zone).toInstant().toEpochMilli()
        assertFalse(ReminderPolicy.trackingDue(start.plusHours(5),epoch,0,epoch,zone))
        assertTrue(ReminderPolicy.trackingDue(start.plusHours(6),epoch,0,epoch,zone))
        assertFalse(ReminderPolicy.trackingDue(start.withHour(22),epoch,0,epoch,zone))
        assertFalse(ReminderPolicy.trackingDue(start.plusHours(7),epoch,epoch+6*3600000,epoch,zone))
        assertTrue(ReminderPolicy.trackingDue(start.plusDays(1),epoch,0,epoch,zone))
    }
    @Test fun backupRoundTripPreservesAutomationAndPlans() {
        val cash=Account(id="a",name="Bank",monthlyInterest=1000,monthlyEnabled=true,nextPosting="2026-10-01",postingDay=1)
        val credit=Account(id="c",name="Credit",type="Credit")
        val plan=InstallmentPlan(id="p",name="Test",loanAccount="c",sourceAccount="a",principal=300,interest=30,months=3,firstDue="2026-10-01")
        val bill=Bill(id="b",name="Test",account="a",loanAccount="c",amount=110,due="2026-10-01",installmentId="p",principalAmount=100,interestAmount=10)
        val original=Snapshot(accounts=listOf(cash,credit),entries=emptyList(),budgets=emptyList(),goals=emptyList(),bills=listOf(bill),rules=emptyList(),categories=emptyList(),allocations=emptyList(),installments=listOf(plan))
        assertEquals(original,Backup.decrypt(Backup.encrypt(original,"strong-test-password"),"strong-test-password"))
    }

}
