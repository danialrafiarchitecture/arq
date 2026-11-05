package com.ledgerai.personal

import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class UserBackupCompatibilityTest {
    @Test fun convertedEncryptedBackupOpensAndFitsTheCurrentDatabase():Unit=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val file=File(context.getExternalFilesDir(null),"arq-2026-09-23-v025.ledger")
        val password=InstrumentationRegistry.getArguments().getString("backup_password")
        assumeTrue("Private backup and password supplied for this test",file.isFile && !password.isNullOrEmpty())
        val snapshot=Backup.decrypt(file.readBytes(),password!!)
        assertEquals(2,snapshot.version)
        assertEquals(10,snapshot.accounts.size)
        assertEquals(37,snapshot.entries.size)
        assertEquals(51,snapshot.bills.size)
        assertEquals(2,snapshot.installments.size)
        assertEquals(19,snapshot.categories.size)
        val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java).build()
        try {
            db.withTransaction {
                val dao=db.ledger()
                snapshot.accounts.forEach {dao.put(it)}
                snapshot.entries.forEach {dao.put(it)}
                snapshot.budgets.forEach {dao.put(it)}
                snapshot.goals.forEach {dao.put(it)}
                snapshot.bills.forEach {dao.put(it)}
                snapshot.rules.forEach {dao.put(it)}
                snapshot.categories.forEach {dao.put(it)}
                snapshot.allocations.forEach {dao.put(it)}
                snapshot.installments.forEach {dao.put(it)}
                snapshot.templates.forEach {dao.put(it)}
                snapshot.histories.forEach {dao.put(it)}
                Taxonomy.initialize(dao)
            }
            assertEquals(snapshot.entries.size,db.ledger().currentEntries().size)
            assertEquals(snapshot.bills.size,db.ledger().currentBills().size)
            assertEquals(snapshot.installments.size,db.ledger().currentInstallments().size)
            val purchasePlan=snapshot.installments.first {it.originEntry.isNotEmpty()}
            val another=snapshot.installments.first {it.id!=purchasePlan.id}
            val linkedBills=snapshot.bills.filter {it.installmentId==purchasePlan.id}.map {it.id}.toSet()
            LoanPlanDeletion.delete(db,purchasePlan.id)
            assertTrue(db.ledger().currentInstallments().none {it.id==purchasePlan.id})
            assertTrue(db.ledger().currentInstallments().any {it.id==another.id})
            assertTrue(db.ledger().currentBills().none {it.id in linkedBills})
            assertTrue(db.ledger().allEntries().none {it.id==purchasePlan.originEntry || it.billId in linkedBills})
        } finally {db.close()}
    }
}
