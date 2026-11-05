package com.ledgerai.personal

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class OnePatchDomainTest {
    @Test fun bundledSkillsLoadOnlyRegisteredContractsWithoutLedgerExecution() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        SkillRegistry.initialize(context)
        SkillKind.entries.filter {it!=SkillKind.LOAD_SKILL}.forEach {kind->assertTrue(SkillRegistry.guide(kind.wireName).isNotBlank())}
        val s=FinancialSnapshot(emptyList(),emptyList(),emptyList(),emptyList(),emptyList(),emptyList())
        val tools=AgentTools(s,java.time.YearMonth.now(),emptyList(),emptyList())
        val result=tools.execute(com.google.ai.edge.litertlm.ToolCall("load_skill",mapOf("name" to "prepare_transaction"))) as Map<*,*>
        assertFalse(tools.lastExecutionFailed);assertEquals(false,result["saved"]);assertNotNull(result["instructions"])
        assertNull(tools.proposal);assertTrue(tools.lastRead.isEmpty())
        tools.execute(com.google.ai.edge.litertlm.ToolCall("load_skill",mapOf("name" to "../../outside")))
        assertTrue(tools.lastExecutionFailed);assertNull(tools.proposal)
    }
    @Test fun adjustmentIsAuditedIdempotentAndNeverChangesOpeningOrSpending()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java).build()
        try {
            val bank=Account(id="a",name="Synthetic bank",opening=10000000)
            db.ledger().put(bank);db.ledger().put(Entry(id="expense",account=bank.id,amount=100000))
            val review=BalanceReview("adjustment",bank.id,9900000,9400000,"Synthetic statement")
            val first=BalanceReconciliation.confirm(db,review)
            assertEquals(first,BalanceReconciliation.confirm(db,review))
            assertEquals(1,db.agentState().adjustments().size)
            assertEquals(bank.opening,db.ledger().allAccounts().single().opening)
            assertEquals(9400000L,Finance.balance(bank,db.ledger().currentEntries()))
            assertEquals(100000L,Finance.total(db.ledger().currentEntries(),"Expense"))
            assertTrue(runCatching {BalanceReconciliation.confirm(db,review.copy(requestId="stale",actual=9300000))}.isFailure)
        } finally {db.close()}
    }

    @Test fun sqlRetentionDeletesChatChildrenButNotFinancialRecordsOrCommitAudit()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        val legacy=File(context.noBackupFilesDir,"ai-chat.bin");val intermediate=File(context.noBackupFilesDir,"ai-sessions-v2.bin")
        require(!legacy.exists()&&!intermediate.exists()) {"Use a clean isolated QA install"}
        val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java).build()
        try {
            val bank=Account(id="a",name="Synthetic bank",opening=10000000);db.ledger().put(bank)
            val entry=Entry(id="saved",account=bank.id,amount=100000);db.ledger().put(entry)
            db.agentState().insertCommit(FinancialCommit("kept-audit","transaction","hash",entry.id,1))
            AiChatJournal.save(context,listOf(AiChatMessage("You","Synthetic legacy message")))
            val repository=SqlChatSessions(context,db)
            assertEquals("legacy-journal",repository.load().single().id)
            repeat(6){repository.save("s$it",listOf(AiChatMessage("You","Synthetic $it")))}
            val proposal=AiProposal(action="transaction",type="Expense",amount="12500",requestId="draft")
            val contextState=ActiveTaskContext(lastSavedEntryId=entry.id,replyLanguage="id",lastReadArguments=mapOf("scope" to "bills","period" to "this_month"),pendingRequestId="draft")
            repository.save("s5",listOf(AiChatMessage("arq.","",proposal)),contextState)
            assertEquals(1,db.agentState().draft("s5|draft")?.version)
            repository.save("s5",listOf(AiChatMessage("arq.","",proposal.copy(amount="15000"))),contextState)
            assertEquals(2,db.agentState().draft("s5|draft")?.version)
            assertEquals(contextState,SqlChatSessions(context,db).context("s5"))
            db.agentState().insertCommit(FinancialCommit("draft","transaction","confirmed-hash",entry.id,2))
            val recovered=SqlChatSessions(context,db).context("s5")!!
            assertEquals(entry.id,recovered.lastSavedEntryId);assertNull(recovered.pendingRequestId)
            val retained=SqlChatSessions(context,db).load()
            assertEquals(5,retained.size);assertFalse(retained.any {it.id=="legacy-journal"||it.id=="s0"})
            retained.forEach {repository.delete(it.id)}
            assertTrue(repository.load().isEmpty())
            assertEquals(entry,db.ledger().entry(entry.id))
            assertEquals(setOf("kept-audit","draft"),db.agentState().commits().map {it.requestId}.toSet())
            db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM ai_messages").use {assertTrue(it.moveToFirst());assertEquals(0,it.getInt(0))}
            assertNull(db.agentState().task("s5"));assertNull(db.agentState().draft("s5|draft"))
        } finally {db.close();legacy.delete();intermediate.delete()}
    }
}
