package com.ledgerai.personal

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class V024PersistenceTest {
    @Test fun deletingAPlanRemovesPaidAndUnpaidBillsTheirPaymentsAndPurchase():Unit=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext,LedgerDatabase::class.java).build()
        try {
            val dao=db.ledger()
            val credit=Account(id="credit",name="Credit",type="Credit")
            val bank=Account(id="bank",name="Bank",opening=1000000)
            dao.put(credit);dao.put(bank)
            val purchase=Entry(id="purchase",account=credit.id,amount=200000,merchant="Food")
            val unrelated=Entry(id="unrelated",account=bank.id,amount=5000)
            dao.put(purchase);dao.put(unrelated)
            val plan=InstallmentPlan(id="plan",name="Food",loanAccount=credit.id,sourceAccount=bank.id,principal=200000,months=2,firstDue="2026-11-01",originEntry=purchase.id)
            dao.put(plan)
            val paid=Bill(id="plan-1",name="Food",account=bank.id,amount=100000,principalAmount=100000,installmentId=plan.id,status="Paid")
            val unpaid=Bill(id="plan-2",name="Food",account=bank.id,amount=100000,principalAmount=100000,installmentId=plan.id)
            dao.put(paid);dao.put(unpaid)
            dao.put(Entry(id="principal-payment",type="Loan payment",account=bank.id,destination=credit.id,amount=100000,billId=paid.id))
            dao.put(Entry(id="fee-payment",account=bank.id,amount=2500,billId=paid.id))
            dao.put(ScheduleHistory(id="history",planId=plan.id,version=1,payload="[]"))
            assertEquals(PlanDeletionPreview(2,3,false),LoanPlanDeletion.preview(db,plan.id))
            LoanPlanDeletion.delete(db,plan.id)
            assertTrue(dao.currentInstallments().isEmpty())
            assertTrue(dao.currentBills().isEmpty())
            assertTrue(dao.currentHistories().isEmpty())
            assertEquals(listOf(unrelated),dao.currentEntries())
        }finally {db.close()}
    }
    @Test fun subscriptionRepricingPreservesPaidHistoryAndDeletionStopsRegeneration():Unit=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext,LedgerDatabase::class.java).build()
        try {
            val dao=db.ledger();val month=YearMonth.now();val today=month.atDay(22)
            val original=Bill(id="series",name="YouTube",amount=Money.parse("50.000,56"),due=month.atDay(1).toString(),anchor=1,recurrence="Monthly")
            dao.put(original);BillOccurrences.refresh(db,today=today)
            assertEquals(2,dao.currentBills().size)
            dao.put(dao.bill("series")!!.copy(status="Paid"))
            val next=dao.currentBills().single {it.due.startsWith(month.plusMonths(1).toString())}
            BillOccurrences.save(db,next.copy(amount=Money.parse("60.000,75"),recurrence="Monthly"))
            BillOccurrences.refresh(db,today=month.plusMonths(1).atDay(1))
            val rows=dao.currentBills()
            assertEquals(Money.parse("50.000,56"),rows.single {it.status=="Paid"}.amount)
            assertTrue(rows.filter {it.status=="Active"}.all {it.amount==Money.parse("60.000,75")})
            assertEquals(3,rows.size)
            BillOccurrences.delete(db,rows.first {it.status=="Active"})
            BillOccurrences.refresh(db,today=month.plusMonths(2).atDay(1))
            assertEquals(listOf("Paid"),dao.currentBills().map {it.status})
        }finally {db.close()}
    }
    @Test fun oldProjectionsAreTrimmedAndBudgetCopiesOnlyWhenMonthStarts():Unit=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext,LedgerDatabase::class.java).build()
        try {
            val dao=db.ledger();val month=YearMonth.now()
            dao.put(Bill(id="rent",name="Rent",amount=12345,due=month.atDay(1).toString(),anchor=1))
            BillOccurrences.refresh(db)
            dao.put(Bill(id="far",templateId="rent",recurrence="Once",amount=12345,due=month.plusMonths(12).atDay(1).toString()))
            BillOccurrences.refresh(db);assertNull(dao.bill("far"))
            dao.put(Budget(id="b",category="Food",month=month.toString(),amount=100056,adjustment=300,rollover=true))
            BudgetRollover.refresh(db,month);assertEquals(1,dao.currentBudgets().size)
            BudgetRollover.refresh(db,month.plusMonths(1));BudgetRollover.refresh(db,month.plusMonths(1))
            val next=dao.currentBudgets().single {it.month==month.plusMonths(1).toString()}
            assertEquals(100056L,next.amount);assertEquals(0L,next.adjustment);assertTrue(next.rollover)
            assertEquals(2,dao.currentBudgets().size)
        }finally {db.close()}
    }
}
