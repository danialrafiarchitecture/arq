package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class CreditEngineTest {
    private val first=LocalDate.of(2026,11,1)
    @Test fun exactUserScenario() {
        val c=CreditEngine.cycle(LocalDate.of(2026,9,20),15,1)
        assertEquals(LocalDate.of(2026,9,16),c.start);assertEquals(LocalDate.of(2026,10,15),c.statement);assertEquals(first,c.due)
        val one=CreditEngine.schedule(200000,1,first,"Monthly flat","2,5")
        assertEquals(205000L,one.single().total)
        val three=CreditEngine.schedule(200000,3,first,"Monthly flat","2.5")
        assertEquals(listOf(71667L,71667L,71666L),three.map {it.total})
        assertEquals(LocalDate.of(2027,1,1),three.last().due)
        assertEquals(230000L,CreditEngine.schedule(200000,6,first,"Monthly flat","2.5").sumOf {it.total})
    }
    @Test fun monthEndCutoffsAndAnchors() {
        assertEquals(LocalDate.of(2028,2,29),CreditEngine.cycle(LocalDate.of(2028,2,29),31,1).statement)
        assertEquals(LocalDate.of(2026,3,31),CreditEngine.schedule(300,3,LocalDate.of(2026,1,31),"Monthly flat","0").last().due)
        assertEquals(LocalDate.of(2026,9,15),CreditEngine.cycle(LocalDate.of(2026,9,15),15,1).statement)
    }
    @Test fun rateChangesAndReducingInterest() {
        assertEquals(10000L,CreditEngine.schedule(200000,3,first,"Monthly reducing","2.5").sumOf {it.interest})
        assertEquals(18000L,CreditEngine.schedule(200000,3,first,"Monthly flat","3").sumOf {it.interest})
        assertEquals(5000L,CreditEngine.schedule(200000,3,first,"Total percentage","2.5").sumOf {it.interest})
        assertTrue(runCatching {CreditEngine.rate("-1")}.isFailure)
    }
    @Test fun manualPrincipalCorrectionPreservesEveryRupiah() {
        val rows=CreditEngine.schedule(200000,3,first,"Monthly flat","2.5").toMutableList()
        rows[1]=rows[1].copy(principal=67000)
        assertTrue(runCatching {CreditEngine.validate(200000,rows)}.isFailure)
        val corrected=CreditEngine.reconcile(200000,rows,false)
        assertEquals(listOf(71667L,72000L,71333L),corrected.map {it.total})
        assertEquals(200000L,corrected.sumOf {it.principal})
        assertTrue(runCatching {CreditEngine.reconcile(1,rows,false)}.isFailure)
    }
    @Test fun dailyBalanceUsesActualCalendarYearAndTransactions() {
        val a=Account(id="a",opening=3650000)
        assertEquals(31000L,CreditEngine.dailyInterest(a,emptyList(),LocalDate.of(2026,1,1),LocalDate.of(2026,2,1),"10"))
        assertEquals(29000L,CreditEngine.dailyInterest(a.copy(opening=3660000),emptyList(),LocalDate.of(2028,2,1),LocalDate.of(2028,3,1),"10"))
        val tx=listOf(Entry(type="Income",account="a",amount=3650000,date="2026-01-16"))
        assertEquals(47000L,CreditEngine.dailyInterest(a,tx,LocalDate.of(2026,1,1),LocalDate.of(2026,2,1),"10"))
    }
    @Test fun billsUseDueMonthEvenWhenPaidElsewhere() {
        val b=Bill(amount=205000,due="2026-11-01",status="Paid")
        val s=BillOccurrences.summary(listOf(b),YearMonth.of(2026,11),LocalDate.of(2026,12,1))
        assertEquals(205000L,s.paid);assertEquals(0L,s.unpaid);assertEquals(0L,s.overdue)
        assertEquals(0L,BillOccurrences.summary(listOf(b),YearMonth.of(2026,10)).total)
    }
    @Test fun aliasesAndTypoDetection() {
        assertEquals("Fees & Taxes",Taxonomy.canonical(" tax & fees "))
        assertEquals(Taxonomy.normalized("Food & Dining"),Taxonomy.normalized("food AND dining"))
        assertTrue(Taxonomy.similar("Shopping","Shoping"));assertFalse(Taxonomy.similar("Salary","Shopping"))
    }
    @Test fun budgetsRemainGrossButExplicitRefundReportsStayCompatible() {
        val month=YearMonth.now();val rows=listOf(Entry(amount=100,category="Shopping"),Entry(type="Refund",amount=40,category="Shopping"))
        assertEquals(100L,Finance.budgetMonths(listOf(Budget(category="Shopping",amount=200)),rows,month).single().spent)
        assertEquals(60L,Finance.total(rows,"Expense",month))
    }
}
