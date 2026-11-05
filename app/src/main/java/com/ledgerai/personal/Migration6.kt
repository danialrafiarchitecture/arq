package com.ledgerai.personal

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Additive migration: original records and fixed-interest contracts remain readable. */
object Migration6:Migration(5,6) {
    override fun migrate(db:SupportSQLiteDatabase) {
        listOf("annualRate TEXT NOT NULL DEFAULT '0'","interestStart TEXT NOT NULL DEFAULT ''","interestMode TEXT NOT NULL DEFAULT 'Legacy fixed'").forEach {db.execSQL("ALTER TABLE accounts ADD COLUMN $it")}
        db.execSQL("ALTER TABLE entries ADD COLUMN transferFee INTEGER NOT NULL DEFAULT 0")
        listOf("feeAmount INTEGER NOT NULL DEFAULT 0","templateId TEXT NOT NULL DEFAULT ''","manuallyAdjusted INTEGER NOT NULL DEFAULT 0").forEach {db.execSQL("ALTER TABLE bills ADD COLUMN $it")}
        listOf("interestMethod TEXT NOT NULL DEFAULT 'Fixed interest'","monthlyRate TEXT NOT NULL DEFAULT '0'","statementDate TEXT NOT NULL DEFAULT ''","calculatedSchedule TEXT NOT NULL DEFAULT ''","scheduleVersion INTEGER NOT NULL DEFAULT 1").forEach {db.execSQL("ALTER TABLE installments ADD COLUMN $it")}
        db.execSQL("CREATE TABLE IF NOT EXISTS bill_templates (id TEXT NOT NULL PRIMARY KEY, payload TEXT NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS schedule_history (id TEXT NOT NULL PRIMARY KEY, planId TEXT NOT NULL, version INTEGER NOT NULL, payload TEXT NOT NULL)")
    }
}
