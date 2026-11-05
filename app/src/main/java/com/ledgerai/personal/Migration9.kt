package com.ledgerai.personal

object Migration9:androidx.room.migration.Migration(8,9) {
    override fun migrate(db:androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS pending_rewards (id TEXT NOT NULL PRIMARY KEY, entryId TEXT NOT NULL, merchant TEXT NOT NULL, amount INTEGER NOT NULL, status TEXT NOT NULL, receivedEntry TEXT NOT NULL)")
    }
}
