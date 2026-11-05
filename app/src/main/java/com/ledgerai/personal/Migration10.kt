package com.ledgerai.personal

/** Only new tables. Existing financial IDs, values, schedules and relations are untouched. */
object Migration10:androidx.room.migration.Migration(9,10) {
    override fun migrate(db:androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE accounts ADD COLUMN icon TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE categories ADD COLUMN `key` TEXT NOT NULL DEFAULT ''")
        db.execSQL("UPDATE categories SET `key`='category:' || lower(hex(CAST(name AS BLOB)))")
        db.execSQL("CREATE TABLE IF NOT EXISTS ai_sessions (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, status TEXT NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS ai_messages (id TEXT NOT NULL PRIMARY KEY, sessionId TEXT NOT NULL, position INTEGER NOT NULL, payload TEXT NOT NULL, FOREIGN KEY(sessionId) REFERENCES ai_sessions(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_ai_messages_sessionId ON ai_messages(sessionId)")
        db.execSQL("CREATE TABLE IF NOT EXISTS ai_drafts (requestId TEXT NOT NULL PRIMARY KEY, sessionId TEXT NOT NULL, version INTEGER NOT NULL, payload TEXT NOT NULL, status TEXT NOT NULL, FOREIGN KEY(sessionId) REFERENCES ai_sessions(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_ai_drafts_sessionId ON ai_drafts(sessionId)")
        db.execSQL("CREATE TABLE IF NOT EXISTS ai_tasks (sessionId TEXT NOT NULL PRIMARY KEY, payload TEXT NOT NULL, version INTEGER NOT NULL, FOREIGN KEY(sessionId) REFERENCES ai_sessions(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
        db.execSQL("CREATE TABLE IF NOT EXISTS ai_state_meta (`key` TEXT NOT NULL PRIMARY KEY, value TEXT NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS ai_commit_log (requestId TEXT NOT NULL PRIMARY KEY, actionType TEXT NOT NULL, payloadHash TEXT NOT NULL, entityId TEXT NOT NULL, committedAt INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS merchant_aliases (alias TEXT NOT NULL PRIMARY KEY, canonicalName TEXT NOT NULL, categoryKey TEXT NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS balance_adjustments (id TEXT NOT NULL PRIMARY KEY, accountId TEXT NOT NULL, entryId TEXT NOT NULL, previousBalance INTEGER NOT NULL, actualBalance INTEGER NOT NULL, delta INTEGER NOT NULL, reason TEXT NOT NULL, createdAt INTEGER NOT NULL, FOREIGN KEY(accountId) REFERENCES accounts(id) ON UPDATE NO ACTION ON DELETE RESTRICT)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_balance_adjustments_accountId ON balance_adjustments(accountId)")
    }
}
