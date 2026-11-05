package com.ledgerai.personal

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class OnePatchMigrationTest {
    @get:Rule val helper=MigrationTestHelper(InstrumentationRegistry.getInstrumentation(),LedgerDatabase::class.java.canonicalName!!,FrameworkSQLiteOpenHelperFactory())
    @Test fun v9ToV10PreservesOldRecordsAndOldBackupRemainsReadable() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        val name="onepatch-migration.db";val backup=context.getDatabasePath("onepatch-v9-backup.db")
        context.deleteDatabase(name);backup.delete()
        try {
            helper.createDatabase(name,9).apply {
                execSQL("INSERT INTO accounts (id,name,type,opening,included) VALUES ('retained-bank','Bank','Bank',185000000,1)")
                execSQL("INSERT INTO entries (id,type,amount,account,destination,date,merchant,category,note,splits,method,billId,deleted,created) VALUES ('retained-entry','Expense',5000000,'retained-bank','','2026-11-01','Synthetic merchant','Food & Dining','','','manual','',0,1)")
                val gson=com.google.gson.Gson()
                val fixtures=listOf(
                    "budgets" to Budget(id="kept-budget",category="Food & Dining",amount=70000000,month="2026-11",rollover=true,adjustment=-100000),
                    "goals" to Goal(id="kept-goal",name="Synthetic reserve",target=300000000,due="2027-11-01"),
                    "installments" to InstallmentPlan(id="kept-plan",name="Synthetic installment",sourceAccount="retained-bank",principal=60000000,interest=6000000,months=6,firstDue="2026-11-10",createdDate="2026-10-10",originEntry="retained-entry"),
                    "bills" to Bill(id="kept-bill",name="Synthetic payment",amount=11000000,account="retained-bank",due="2026-11-10",installmentId="kept-plan",principalAmount=10000000,interestAmount=1000000),
                    "rules" to Rule(id="kept-rule",contains="Synthetic merchant",category="Food & Dining"),
                    "categories" to Category("Food & Dining",icon="Restaurant"),
                    "allocations" to Allocation(id="kept-allocation",source="retained-bank",destination="kept-goal",amount=100000,date="2026-11-01"),
                    "bill_templates" to BillTemplate("kept-template",gson.toJson(Bill(id="kept-template",name="Synthetic subscription",account="retained-bank",amount=123400,due="2026-11-20"))),
                    "schedule_history" to ScheduleHistory("kept-history","kept-plan",1,"synthetic schedule evidence"),
                    "pending_rewards" to PendingReward("kept-reward","retained-entry","Synthetic merchant",250000)
                )
                fixtures.forEach {(table,value)->
                    val json=gson.toJsonTree(value).asJsonObject
                    val columns=mutableListOf<String>()
                    query("PRAGMA table_info($table)").use {while(it.moveToNext())columns+=it.getString(1)}
                    val values=columns.map {key->json.get(key).let {v->if(v.asJsonPrimitive.isBoolean)if(v.asBoolean)1 else 0 else v.asString}}.toTypedArray()
                    execSQL("INSERT INTO $table (${columns.joinToString(","){"[$it]"}}) VALUES (${columns.joinToString(","){"?"}})",values)
                }
                close()
            }
            context.getDatabasePath(name).copyTo(backup,overwrite=true)
            helper.runMigrationsAndValidate(name,10,true,Migration10).apply {
                query("SELECT id,opening,icon FROM accounts").use {assertTrue(it.moveToFirst());assertEquals("retained-bank",it.getString(0));assertEquals(185000000L,it.getLong(1));assertEquals("",it.getString(2))}
                query("SELECT id,amount,account FROM entries").use {assertTrue(it.moveToFirst());assertEquals("retained-entry",it.getString(0));assertEquals(5000000L,it.getLong(1));assertEquals("retained-bank",it.getString(2))}
                query("PRAGMA foreign_key_check").use {assertFalse(it.moveToFirst())}
                query("SELECT COUNT(*) FROM ai_commit_log").use {assertTrue(it.moveToFirst());assertEquals(0,it.getInt(0))}
                android.database.sqlite.SQLiteDatabase.openDatabase(backup.path,null,android.database.sqlite.SQLiteDatabase.OPEN_READONLY).use {old->
                    listOf("accounts","entries","budgets","goals","bills","rules","categories","allocations","installments","bill_templates","schedule_history","pending_rewards").forEach {table->
                        old.rawQuery("SELECT * FROM $table",null).use {before->
                            query("SELECT ${before.columnNames.joinToString(","){"[$it]"}} FROM $table").use {after->
                                assertEquals("$table row count",before.count,after.count)
                                while(before.moveToNext()){assertTrue(after.moveToNext());before.columnNames.indices.forEach {column->assertEquals("$table.${before.columnNames[column]}",before.getString(column),after.getString(column))}}
                            }
                        }
                    }
                }
                close()
            }
            android.database.sqlite.SQLiteDatabase.openDatabase(backup.path,null,android.database.sqlite.SQLiteDatabase.OPEN_READONLY).use {old->
                assertEquals(9,old.version)
                old.rawQuery("SELECT opening-(SELECT SUM(amount) FROM entries) FROM accounts",null).use {assertTrue(it.moveToFirst());assertEquals(180000000L,it.getLong(0))}
            }
        } finally {context.deleteDatabase(name);backup.delete()}
    }
}
