package com.ledgerai.personal

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object Migration8:Migration(7,8) {
    override fun migrate(db:SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE categories ADD COLUMN icon TEXT NOT NULL DEFAULT ''")
        val empty=db.query("SELECT COUNT(*) FROM categories").use {it.moveToFirst();it.getLong(0)==0L}
        (if(empty)Taxonomy.defaults else listOf("Personal","Pets","Charity","Family")).forEach {name->db.execSQL("INSERT OR IGNORE INTO categories(name,`group`,archived,replacement,icon) VALUES (?,?,0,'','')",arrayOf(name,if(name in Taxonomy.income)"Income" else "Expense"))}
    }
}
