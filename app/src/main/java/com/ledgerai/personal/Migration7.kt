package com.ledgerai.personal

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.google.gson.*

object MoneyMigration {
    private val fields=setOf("opening","creditLimit","monthlyInterest","adminFee","cardFee","amount","transferFee","adjustment","target","saved","principalAmount","interestAmount","feeAmount","principal","interest")
    fun scaleJson(value:JsonElement):JsonElement {
        if(value.isJsonArray)value.asJsonArray.forEach {scaleJson(it)}
        if(value.isJsonObject){val o=value.asJsonObject;o.entrySet().toList().forEach {(key,v)->
            when {
                key in fields && v.isJsonPrimitive -> o.addProperty(key,Math.multiplyExact(v.asLong,100))
                key=="calculatedSchedule" && v.isJsonPrimitive && v.asString.isNotBlank() -> o.addProperty(key,CreditEngine.encode(CreditEngine.decode(v.asString).map {it.copy(principal=Math.multiplyExact(it.principal,100),interest=Math.multiplyExact(it.interest,100),fee=Math.multiplyExact(it.fee,100))}))
                key=="payload" && v.isJsonPrimitive -> o.addProperty(key,scaleJson(JsonParser.parseString(v.asString)).toString())
                else -> scaleJson(v)
            }
        }}
        return value
    }
    fun backupJson(json:String):String {
        val root=JsonParser.parseString(json).asJsonObject
        if(root["version"]?.asInt==1){scaleJson(root);root.addProperty("version",2)}
        return root.toString()
    }
}

object Migration7:Migration(6,7) {
    override fun migrate(db:SupportSQLiteDatabase) {
        val tables=mapOf("accounts" to listOf("opening","creditLimit","monthlyInterest","adminFee","cardFee"),"entries" to listOf("amount","transferFee"),"budgets" to listOf("amount","adjustment"),"goals" to listOf("target","saved"),"bills" to listOf("amount","principalAmount","interestAmount","feeAmount"),"allocations" to listOf("amount"),"installments" to listOf("principal","interest"))
        tables.forEach {(table,columns)->
            columns.forEach {column->db.query("SELECT COUNT(*) FROM $table WHERE $column > 92233720368547758 OR $column < -92233720368547758").use {check(it.moveToFirst() && it.getLong(0)==0L){"Amount too large to migrate safely"}}}
            db.execSQL("UPDATE $table SET "+columns.joinToString(","){"$it=$it*100"})
        }
        listOf("bill_templates","schedule_history").forEach {table->
            db.query("SELECT id,payload FROM $table").use {c->while(c.moveToNext())db.execSQL("UPDATE $table SET payload=? WHERE id=?",arrayOf(MoneyMigration.scaleJson(JsonParser.parseString(c.getString(1))).toString(),c.getString(0)))}
        }
        db.query("SELECT id,calculatedSchedule FROM installments WHERE calculatedSchedule!=''").use {c->while(c.moveToNext()){
            val o=JsonObject();o.addProperty("calculatedSchedule",c.getString(1));MoneyMigration.scaleJson(o)
            db.execSQL("UPDATE installments SET calculatedSchedule=? WHERE id=?",arrayOf(o["calculatedSchedule"].asString,c.getString(0)))
        }}
        db.execSQL("ALTER TABLE categories ADD COLUMN `group` TEXT NOT NULL DEFAULT 'Expense'")
        db.execSQL("ALTER TABLE categories ADD COLUMN archived INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE categories ADD COLUMN replacement TEXT NOT NULL DEFAULT ''")
        Taxonomy.income.forEach {db.execSQL("UPDATE categories SET `group`='Income' WHERE name=?",arrayOf(it))}
        db.execSQL("ALTER TABLE installments ADD COLUMN status TEXT NOT NULL DEFAULT 'Active'")
    }
}
