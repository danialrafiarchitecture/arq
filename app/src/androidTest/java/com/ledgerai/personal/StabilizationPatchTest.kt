package com.ledgerai.personal

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StabilizationPatchTest {
    @Test fun recurringBillHonorsRequestedMonthWithoutDuplicatingOccurrences() = runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java).build()
        try {
            val bill=Bill(id="series-test",name="Subscription",amount=10_000,account="cash",due="2026-09-12",recurrence="Monthly",anchor=12)
            db.ledger().put(Account(id="cash",name="Cash"))
            db.ledger().put(bill)
            val today=LocalDate.of(2026,9,1)
            BillOccurrences.refresh(db,through=LocalDate.of(2026,12,31),today=today)
            val first=db.ledger().currentBills().filter {it.templateId==bill.id}
            assertEquals(listOf("2026-09-12","2026-10-12","2026-11-12","2026-12-12"),first.map {it.due}.sorted())
            BillOccurrences.refresh(db,through=LocalDate.of(2026,12,31),today=today)
            assertEquals(first.size,db.ledger().currentBills().count {it.templateId==bill.id})
            assertTrue(db.ledger().currentTemplates().any {it.id==bill.id})
        } finally {db.close()}
    }
}
