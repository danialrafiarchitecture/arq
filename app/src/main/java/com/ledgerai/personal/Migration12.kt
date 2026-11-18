package com.ledgerai.personal

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object Migration12 : Migration(11,12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE capture_evidence ADD COLUMN notificationIdentity TEXT NOT NULL DEFAULT ''")
        db.execSQL("CREATE INDEX index_capture_evidence_notificationIdentity_posted ON capture_evidence(notificationIdentity,posted)")
        db.execSQL("ALTER TABLE app_notifications ADD COLUMN completedAt INTEGER NOT NULL DEFAULT 0")
        // A legacy terminal row has no reliable completion date. Keep the deep link and evidence,
        // and exclude it from the recent Read window using the historical sentinel.
        db.execSQL("""
            UPDATE app_notifications SET completedAt=1,isRead=1
            WHERE (category='AUTO_CAPTURE' AND
                (state IN ('SAVED','REJECTED','SUPERSEDED') OR EXISTS (
                    SELECT 1 FROM capture_candidates WHERE id=app_notifications.target
                    AND (entryId!='' OR state IN ('SAVED','REJECTED','SUPERSEDED')))))
            OR (category='BILL' AND NOT EXISTS (
                SELECT 1 FROM bills WHERE id=app_notifications.target AND status='Active'))
        """.trimIndent())
        // Explicit legacy archive time is the only reliable acknowledgement for informational notices.
        db.execSQL("""
            UPDATE app_notifications SET completedAt=archivedAt,isRead=1
            WHERE category NOT IN ('AUTO_CAPTURE','BILL') AND archivedAt>0
        """.trimIndent())
        db.execSQL("UPDATE app_notifications SET isRead=0,archivedAt=0 WHERE completedAt=0")
        db.execSQL("UPDATE app_notifications SET archivedAt=0 WHERE completedAt>0")
    }
}
