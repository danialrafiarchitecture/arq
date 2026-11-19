package com.ledgerai.personal

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

internal object Migration13 : Migration(12, 13) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS budget_plans (id TEXT NOT NULL PRIMARY KEY, month TEXT NOT NULL, state TEXT NOT NULL, payload TEXT NOT NULL, version INTEGER NOT NULL, updatedAt INTEGER NOT NULL, envelope INTEGER NOT NULL, conflict TEXT NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_budget_plans_month ON budget_plans(month)")
    }
}
