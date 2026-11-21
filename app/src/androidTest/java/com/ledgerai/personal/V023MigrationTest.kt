package com.ledgerai.personal

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
class V023MigrationTest {
    @Test fun encryptedV5UpgradePreservesRecordsAndAutomationIsIdempotent():Unit=runBlocking {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val context=instrumentation.targetContext
        System.loadLibrary("sqlcipher")
        val name="qa-v023-migration.db"
        context.deleteDatabase(name)
        val schema=JsonParser.parseString(instrumentation.context.assets.open("schema-v5.json").bufferedReader().use {it.readText()}).asJsonObject["database"].asJsonObject
        val helper=SupportOpenHelperFactory(Vault.key(context)).create(SupportSQLiteOpenHelper.Configuration.builder(context).name(name).callback(object:SupportSQLiteOpenHelper.Callback(5){
            override fun onCreate(db:SupportSQLiteDatabase) {
                schema["entities"].asJsonArray.forEach {element->
                    val entity=element.asJsonObject;val table=entity["tableName"].asString
                    db.execSQL(entity["createSql"].asString.replace("\${TABLE_NAME}",table))
                    entity["indices"].asJsonArray.forEach {db.execSQL(it.asJsonObject["createSql"].asString.replace("\${TABLE_NAME}",table))}
                }
                schema["setupQueries"].asJsonArray.forEach {db.execSQL(it.asString)}
            }
            override fun onUpgrade(db:SupportSQLiteDatabase,oldVersion:Int,newVersion:Int) {}
        }).build())
        helper.writableDatabase.execSQL("INSERT INTO accounts (id,name,type,opening,included,monthlyInterest) VALUES ('old-bank','Existing bank','Bank',1000000,1,1000)")
        helper.writableDatabase.execSQL("INSERT INTO budgets (id,category,amount,month,rollover,adjustment) VALUES ('old-food','Food & Dining',10000,'2026-09',1,0),('old-grocery','Groceries',20000,'2026-09',1,0)")
        helper.close()
        val db=Room.databaseBuilder(context,LedgerDatabase::class.java,name).openHelperFactory(SupportOpenHelperFactory(Vault.key(context))).addMigrations(Migration6,Migration7,Migration8,Migration9,Migration10,Migration11,Migration12,Migration13,Migration14).build()
        try {
            val dao=db.ledger();val old=dao.currentAccounts().single()
            assertEquals(100000000L,old.opening);assertEquals(100000L,old.monthlyInterest);assertEquals("Legacy fixed",old.interestMode)
            Taxonomy.initialize(dao);Taxonomy.initialize(dao)
            assertEquals(3000000L,dao.currentBudgets().single().amount);assertEquals(1,dao.currentHistories().size)
            val bill=Bill(id="rent",name="Rent",amount=10000,account=old.id,due="2026-09-01",anchor=1)
            dao.put(bill);BillOccurrences.refresh(db,LocalDate.of(2026,11,30),today=LocalDate.of(2026,10,3));BillOccurrences.refresh(db,LocalDate.of(2026,11,30),today=LocalDate.of(2026,10,3))
            assertEquals(listOf("2026-09-01","2026-10-01","2026-11-01"),dao.currentBills().map {it.due}.sorted())
            dao.put(dao.bill("rent")!!.copy(status="Paid"));BillOccurrences.refresh(db,LocalDate.of(2026,11,30),today=LocalDate.of(2026,10,3))
            assertEquals(10000L,BillOccurrences.summary(dao.currentBills(),YearMonth.of(2026,9)).paid)
            assertEquals(10000L,BillOccurrences.summary(dao.currentBills(),YearMonth.of(2026,10)).unpaid)
            val savings=Account(id="daily",name="Daily interest",opening=3650000,interestMode="Daily annual",annualRate="10",interestStart="2026-01-01",nextPosting="2026-02-01",monthlyEnabled=true,interestTaxBps=2000)
            dao.put(savings);ScheduledFinance.postDue(db,LocalDate.of(2026,2,1));ScheduledFinance.postDue(db,LocalDate.of(2026,2,1))
            val entries=dao.currentEntries().filter {it.account=="daily"}
            assertEquals(2,entries.size);assertEquals(31000L,entries.single {it.type=="Income"}.amount);assertEquals(6200L,entries.single {it.type=="Expense"}.amount)
        } finally {db.close();context.deleteDatabase(name)}
    }
}
