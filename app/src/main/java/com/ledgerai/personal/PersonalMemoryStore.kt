package com.ledgerai.personal

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Only this SQLCipher database owns memory text and its search vocabulary. */
@Entity(tableName="ai_memory", indices=[Index(value=["slot","status","updated"]), Index(value=["status","updated"])])
data class MemoryRecord(@PrimaryKey val id:String, val slot:String, val content:String, val status:String,
    val created:Long, val updated:Long, val revision:Int, val verified:Long?, val confidence:Int,val expires:Long=Long.MAX_VALUE)

@Entity(tableName="memory_source", indices=[Index("session"),Index("memory")])
data class MemorySource(@PrimaryKey val event:String,val session:String,val memory:String,val reason:String)

@Entity(tableName="memory_token",primaryKeys=["token","memory"],indices=[Index("memory")],
    foreignKeys=[ForeignKey(entity=MemoryRecord::class,parentColumns=["id"],childColumns=["memory"],onDelete=ForeignKey.CASCADE)])
data class MemoryToken(val token:String,val memory:String)

@Entity(tableName="memory_revision",primaryKeys=["memory","revision"],
    foreignKeys=[ForeignKey(entity=MemoryRecord::class,parentColumns=["id"],childColumns=["memory"],onDelete=ForeignKey.CASCADE)])
data class MemoryRevision(val memory:String,val revision:Int,val reviewed:Long)

@Entity(tableName="memory_observation",indices=[Index(value=["pattern","observed"]),Index("session")])
data class MemoryObservation(@PrimaryKey val event:String,val session:String,val pattern:String,val observed:Long)

@Dao interface MemoryDao {
    @Insert suspend fun insert(row:MemoryRecord)
    @Update suspend fun update(row:MemoryRecord)
    @Insert(onConflict=OnConflictStrategy.IGNORE) suspend fun source(row:MemorySource):Long
    @Insert(onConflict=OnConflictStrategy.IGNORE) suspend fun index(rows:List<MemoryToken>)
    @Insert suspend fun revision(row:MemoryRevision)
    @Insert(onConflict=OnConflictStrategy.IGNORE) suspend fun observe(row:MemoryObservation):Long
    @Query("SELECT * FROM ai_memory WHERE id=:id") suspend fun get(id:String):MemoryRecord?
    @Query("SELECT * FROM ai_memory WHERE slot=:slot AND status='CONFIRMED' AND updated>=:cutoff AND expires>:now ORDER BY updated DESC LIMIT 1")
    suspend fun preference(slot:String,cutoff:Long,now:Long=System.currentTimeMillis()):MemoryRecord?
    @Query("SELECT * FROM ai_memory WHERE status='CONFIRMED' AND updated>=:cutoff AND expires>:now ORDER BY updated DESC,id LIMIT :limit")
    suspend fun recent(cutoff:Long,limit:Int,now:Long=System.currentTimeMillis()):List<MemoryRecord>
    @Query("SELECT m.* FROM memory_token t JOIN ai_memory m ON m.id=t.memory WHERE t.token IN (:words) AND m.updated>=:cutoff AND m.expires>:now AND m.status='CONFIRMED' GROUP BY m.id ORDER BY count(*) DESC,m.confidence DESC,m.updated DESC,m.id LIMIT :limit")
    suspend fun search(words:List<String>,cutoff:Long,limit:Int,now:Long=System.currentTimeMillis()):List<MemoryRecord>
    @Query("SELECT * FROM ai_memory WHERE updated>=:cutoff AND expires>:now ORDER BY updated DESC,id LIMIT :limit OFFSET :offset")
    suspend fun page(cutoff:Long,limit:Int,offset:Int,now:Long=System.currentTimeMillis()):List<MemoryRecord>
    @Query("SELECT * FROM memory_source WHERE memory=:id LIMIT 1") suspend fun provenance(id:String):MemorySource?
    @Query("DELETE FROM memory_token WHERE memory=:id") suspend fun unindex(id:String)
    @Query("DELETE FROM ai_memory WHERE id=:id") suspend fun forget(id:String)
    @Query("DELETE FROM ai_memory WHERE id IN (SELECT memory FROM memory_source WHERE session=:session) AND (status='SUGGESTED' OR slot='EPISODE')")
    suspend fun forgetDerived(session:String)
    @Query("DELETE FROM memory_source WHERE session=:session") suspend fun removeSources(session:String)
    @Query("DELETE FROM memory_observation WHERE session=:session") suspend fun removeObservations(session:String)
    @Query("SELECT count(*) FROM (SELECT event FROM memory_observation WHERE pattern=:pattern AND observed>=:cutoff LIMIT 3)")
    suspend fun occurrences(pattern:String,cutoff:Long):Int
    @Query("DELETE FROM ai_memory WHERE id IN (SELECT id FROM ai_memory WHERE updated<:cutoff OR expires<=:now LIMIT 64)") suspend fun prune(cutoff:Long,now:Long=System.currentTimeMillis())
    @Query("DELETE FROM memory_observation WHERE event IN (SELECT event FROM memory_observation WHERE observed<:cutoff LIMIT 64)") suspend fun pruneEvidence(cutoff:Long)
    @Query("UPDATE ai_memory SET expires=updated+:duration WHERE expires>updated+:duration") suspend fun shorten(duration:Long)
    @Query("DELETE FROM ai_memory") suspend fun clearRecords()
    @Query("DELETE FROM memory_observation") suspend fun clearEvidence()
    @Query("DELETE FROM memory_source") suspend fun clearSources()
}

internal object Migration14:Migration(13,14) {
    override fun migrate(db:SupportSQLiteDatabase) {
        val tables=listOf(
            "ai_memory" to "id TEXT NOT NULL PRIMARY KEY, slot TEXT NOT NULL, content TEXT NOT NULL, status TEXT NOT NULL, created INTEGER NOT NULL, updated INTEGER NOT NULL, revision INTEGER NOT NULL, verified INTEGER, confidence INTEGER NOT NULL, expires INTEGER NOT NULL",
            "memory_source" to "event TEXT NOT NULL PRIMARY KEY, session TEXT NOT NULL, memory TEXT NOT NULL, reason TEXT NOT NULL",
            "memory_token" to "token TEXT NOT NULL, memory TEXT NOT NULL, PRIMARY KEY(token,memory), FOREIGN KEY(memory) REFERENCES ai_memory(id) ON DELETE CASCADE",
            "memory_revision" to "memory TEXT NOT NULL, revision INTEGER NOT NULL, reviewed INTEGER NOT NULL, PRIMARY KEY(memory,revision), FOREIGN KEY(memory) REFERENCES ai_memory(id) ON DELETE CASCADE",
            "memory_observation" to "event TEXT NOT NULL PRIMARY KEY, session TEXT NOT NULL, pattern TEXT NOT NULL, observed INTEGER NOT NULL"
        )
        tables.forEach { (name,columns)->db.execSQL("CREATE TABLE $name ($columns)") }
        mapOf("ai_memory" to listOf("slot,status,updated","status,updated"), "memory_source" to listOf("session","memory"),
            "memory_token" to listOf("memory"),"memory_observation" to listOf("pattern,observed","session")).forEach { (table,indices)->
            indices.forEach { columns->db.execSQL("CREATE INDEX index_${table}_${columns.replace(',','_')} ON $table ($columns)") }
        }
    }
}
