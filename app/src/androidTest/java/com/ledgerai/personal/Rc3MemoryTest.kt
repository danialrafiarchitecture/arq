package com.ledgerai.personal

import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import android.os.SystemClock
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.Assert.*
import org.junit.Test

class Rc3MemoryTest {
    private val ctx get()=InstrumentationRegistry.getInstrumentation().targetContext
    private fun open(name:String):LedgerDatabase {
        check(ctx.packageName=="com.ledgerai.personal.benchmark")
        System.loadLibrary("sqlcipher")
        return Room.databaseBuilder(ctx,LedgerDatabase::class.java,name)
            .openHelperFactory(SupportOpenHelperFactory(Vault.key(ctx))).build()
    }

    @Test fun reviewRecallCorrectForgetAndReopen()=runBlocking {
        val name="memory-qa-${uid()}.db"
        var db=open(name)
        try {
            var store=PersonalMemory(db)
            val pref=SuggestedMemory(MemorySlot.STRATEGY,"CONSERVATIVE")
            assertTrue(store.suggest("msg1","a",pref))
            assertNull(store.profile().scenario)
            val pending=store.dao.page(0,1,0).single()
            val first=store.confirm(pending.id,pending.revision,pending.content)
            assertEquals("explicit request",store.dao.provenance(first.id)?.reason)
            db.close();db=open(name);store=PersonalMemory(db)
            assertEquals(BudgetScenario.CONSERVATIVE,store.profile().scenario)
            assertEquals(first.id,store.recall("conservative budget").single().id)
            val correction=store.confirm(first.id,first.revision,"BALANCED")
            assertTrue(runCatching {store.confirm(first.id,first.revision,"CONSERVATIVE")}.isFailure)
            assertTrue(store.recall("CONSERVATIVE").isEmpty())
            assertEquals(correction.id,store.recall("balanced").single().id)
            assertTrue(store.suggest("msg2","b",SuggestedMemory(MemorySlot.EPISODE,"trip decision")))
            val episode=store.dao.page(0,8,0).first { it.slot=="EPISODE" }
            store.confirm(episode.id,episode.revision,episode.content)
            assertEquals(episode.id,store.recall("trip").single().id)
            store.removeSession("b");assertTrue(store.recall("trip").isEmpty())
            store.removeSession("a");assertEquals(BudgetScenario.BALANCED,store.profile().scenario)
            store.suggest("msg3","c",SuggestedMemory(MemorySlot.SAVINGS_PERCENT,"25"))
            val suggestion=store.dao.page(0,8,0).first { it.slot=="SAVINGS_PERCENT" }
            val saved=store.confirm(suggestion.id,suggestion.revision,"20")
            store.dao.forget(saved.id)
            assertNull(store.profile().savingsPercent)
            assertFalse(store.suggest("msg3","c",SuggestedMemory(MemorySlot.SAVINGS_PERCENT,"25")))
            store.clear();assertTrue(store.dao.page(0,12,0).isEmpty())
            assertTrue(db.ledger().currentBudgets().isEmpty())
        } finally {db.close();ctx.deleteDatabase(name)}
    }

    @Test fun behaviorIsIdempotentAndNeverSelfConfirms()=runBlocking {
        val name="memory-pattern-${uid()}.db";val db=open(name)
        try {
            val store=PersonalMemory(db)
            repeat(3){store.behavior("same","a",BudgetScenario.CONSERVATIVE)}
            assertTrue(store.dao.page(0,9,0).isEmpty())
            store.behavior("two","a",BudgetScenario.CONSERVATIVE);store.behavior("three","a",BudgetScenario.CONSERVATIVE)
            assertEquals("SUGGESTED",store.dao.page(0,9,0).single().status)
            assertNull(store.profile().scenario)
            repeat(3) {store.rejected("declined-$it","b");store.feedback("response-$it","b","terlalu panjang")}
            assertNull(store.profile().depth)
            val proposed=store.dao.page(0,8,0)
            val constraint=proposed.single {it.slot=="CONSTRAINT"}
            assertEquals("SUGGESTED",constraint.status)
            assertEquals("brief",proposed.single {it.slot=="DEPTH"}.content)
            store.confirm(constraint.id,constraint.revision,constraint.content)
            assertTrue(store.profile().askScenario)
        } finally {db.close();ctx.deleteDatabase(name)}
    }

    /** These two instrumentation invocations are separated by am force-stop in the QA runner. */
    @Test fun prepareForExternalProcessDeath()=runBlocking {
        org.junit.Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("rc3Recovery")=="prepare")
        val name="rc3-memory-process.db"
        val db=open(name)
        try {
            val store=PersonalMemory(db)
            store.clear()
            store.suggest("process-event","process-chat",SuggestedMemory(MemorySlot.STRATEGY,"CONSERVATIVE"))
            val pending=store.dao.page(0,1,0).single()
            store.confirm(pending.id,pending.revision,pending.content)
            db.agentState().metadata(AgentStateMeta("fixturePid",android.os.Process.myPid().toString()))
        } finally { db.close() }
    }
    @Test fun verifyAfterExternalProcessDeath()=runBlocking {
        org.junit.Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("rc3Recovery")=="verify")
        val name="rc3-memory-process.db"
        val db=open(name)
        try {
            val store=PersonalMemory(db)
            assertNotNull(db.agentState().metadata("fixturePid"))
            assertNotEquals(android.os.Process.myPid().toString(),db.agentState().metadata("fixturePid"))
            assertEquals("CONSERVATIVE",store.recall("budget").single().content)
            assertEquals(BudgetScenario.CONSERVATIVE,store.profile().scenario)
        } finally {db.close();ctx.deleteDatabase(name)}
    }
    @Test fun multilingualEpisodeRetrieval() = runBlocking {
        val name = "recall-panel-${uid()}.db"
        val db = open(name)
        try {
            val store = PersonalMemory(db)
            val notes = listOf(
                "Bicycle repairs before replacing wheels",
                "Cadangan sekolah untuk seragam",
                "Weekend groceries at the market",
                "Konser setelah dana tiket cukup",
                "Deposit sewa apartemen akhir tahun",
                "Swim lessons during holidays",
            )
            for ((index, note) in notes.withIndex()) {
                store.suggest("review-$index","source-$index",SuggestedMemory(MemorySlot.EPISODE,note))
                val pending = store.dao.page(0,10,0).single { it.status=="SUGGESTED" }
                store.confirm(pending.id,pending.revision,pending.content)
            }
            // Queries are separate from the six stored sentences. -1 requires abstention.
            val panel = listOf(
                "What did we decide about wheels?" to 0, "ingat keputusan soal bicycle?" to 0,
                "Ingat keputusan seragam?" to 1, "What was the sekolah decision?" to 1,
                "recall my groceries choice" to 2, "apa yang kamu ingat tentang market?" to 2,
                "Recall our konser notes" to 3, "ingat keputusan tiket?" to 3,
                "What do you recall about the deposit?" to 4, "ingat keputusan sewa?" to 4,
                "What did we decide about swim lessons?" to 5, "recall my holidays" to 5,
                "apa yang kamu ingat tentang biola?" to -1, "Recall our telescope decision" to -1,
            )
            val misses = panel.mapIndexedNotNull { index,(query,expected) ->
                val actual = store.recall(query).firstOrNull()?.content
                index.takeUnless { actual==notes.getOrNull(expected) }
            }
            assertTrue("Top result or abstention missed QA case indices: $misses",misses.isEmpty())
        } finally { db.close(); ctx.deleteDatabase(name) }
    }

    @Test fun encryptedRetrievalBenchmark()=runBlocking {
        val name="memory-perf-${uid()}.db"
        var db=open(name)
        try {
            var previous=0
            for(count in listOf(100,1000,10000)){
                val stamp=System.currentTimeMillis()
                db.withTransaction {
                    val dao=db.memory()
                    for(i in previous until count){
                        val word="topic"+(i%97)
                        val row=MemoryRecord("id"+i,"EPISODE",word,"CONFIRMED",stamp,stamp+i,2,stamp,100)
                        dao.insert(row);dao.index(listOf(MemoryToken(word,row.id)))
                    }
                }
                db.close();db=open(name)
                val store=PersonalMemory(db)
                val times=(0..50).map { iteration->
                    val start=SystemClock.elapsedRealtimeNanos()
                    val found=store.recall("topic"+(iteration%97))
                    assertTrue(found.size in 1..6)
                    (SystemClock.elapsedRealtimeNanos()-start)/1_000_000.0
                }
                val warm=times.drop(1).sorted()
                android.util.Log.i("ArqMemoryQA","records="+count+" reopenMs="+times.first()+" warmP95Ms="+warm[47])
                previous=count
            }
        } finally {db.close();ctx.deleteDatabase(name)}
    }
}
