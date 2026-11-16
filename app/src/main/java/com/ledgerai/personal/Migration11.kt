package com.ledgerai.personal

object Migration11:androidx.room.migration.Migration(10,11) {
    override fun migrate(db:androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS capture_candidates (id TEXT NOT NULL PRIMARY KEY,state TEXT NOT NULL,payload TEXT NOT NULL,currency TEXT NOT NULL,reason TEXT NOT NULL,edited INTEGER NOT NULL,redirect TEXT NOT NULL,entryId TEXT NOT NULL,createdAt INTEGER NOT NULL,updatedAt INTEGER NOT NULL,version INTEGER NOT NULL,reviewedComplete INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_capture_candidates_updatedAt ON capture_candidates(updatedAt)")
        db.execSQL("CREATE TABLE IF NOT EXISTS capture_evidence (id TEXT NOT NULL PRIMARY KEY,candidateId TEXT NOT NULL,source TEXT NOT NULL,fingerprint TEXT NOT NULL,posted INTEGER NOT NULL,amount INTEGER NOT NULL,currency TEXT NOT NULL,kind TEXT NOT NULL,merchant TEXT NOT NULL,reference TEXT NOT NULL,referenceScope TEXT NOT NULL,account TEXT NOT NULL,destination TEXT NOT NULL,status TEXT NOT NULL,pattern TEXT NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_capture_evidence_candidateId ON capture_evidence(candidateId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_capture_evidence_posted ON capture_evidence(posted)")
        db.execSQL("CREATE TABLE IF NOT EXISTS capture_bindings (source TEXT NOT NULL PRIMARY KEY,account TEXT NOT NULL,destination TEXT NOT NULL,referenceScope TEXT NOT NULL,enabled INTEGER NOT NULL,accountHint TEXT NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS capture_rules (id TEXT NOT NULL PRIMARY KEY,source TEXT NOT NULL,pattern TEXT NOT NULL,merchant TEXT NOT NULL,account TEXT NOT NULL,kind TEXT NOT NULL,category TEXT NOT NULL,approvedAt INTEGER NOT NULL,maxAmount INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS app_notifications (id TEXT NOT NULL PRIMARY KEY,category TEXT NOT NULL,target TEXT NOT NULL,title TEXT NOT NULL,message TEXT NOT NULL,state TEXT NOT NULL,isRead INTEGER NOT NULL,archivedAt INTEGER NOT NULL,createdAt INTEGER NOT NULL,updatedAt INTEGER NOT NULL,systemPostedState TEXT NOT NULL)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_app_notifications_category_target ON app_notifications(category,target)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_app_notifications_createdAt ON app_notifications(createdAt)")
    }
}
