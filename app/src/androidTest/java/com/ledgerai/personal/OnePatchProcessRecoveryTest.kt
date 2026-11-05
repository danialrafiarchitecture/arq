package com.ledgerai.personal

import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** The host runs prepare, force-stops ONLY the QA package, then runs recover.
 * A same-process test is not evidence for encrypted database/process recovery.
 */
class OnePatchProcessRecoveryTest {
    private val session="qa-onepatch-process-session"
    private val request="qa-onepatch-process-request"
    private val account=Account(id="qa-onepatch-process-bank",name="Synthetic process bank",opening=10000000)
    private val entry=Entry(id="qa-onepatch-process-entry",account=account.id,amount=1290000,merchant="Synthetic process expense",created=1000)
    private fun context()=InstrumentationRegistry.getInstrumentation().targetContext.also {assertEquals("com.ledgerai.personal.benchmark",it.packageName)}

    @Test fun prepareEncryptedCommittedDraftForProcessDeath():Unit=runBlocking {
        val context=context();val db=(context.applicationContext as LedgerApplication).db
        val proposal=AiProposal(action="transaction",requestId=request,amount="12900",account=account.id,merchant=entry.merchant)
        SqlChatSessions(context,db).save(session,listOf(AiChatMessage("You","Synthetic process capture"),AiChatMessage("arq.","",proposal=proposal)),ActiveTaskContext(pendingRequestId=request))
        val review=ReviewedWrite.confirm(request,entry,null,0,false)
        db.withTransaction {
            assertNull(db.ledger().entry(entry.id))
            db.ledger().put(account);db.ledger().put(entry)
            db.agentState().insertCommit(FinancialCommit(request,"transaction",review.payloadHash,entry.id,1))
        }
        context.getSharedPreferences("qa-process-recovery",0).edit().putInt("preparedPid",android.os.Process.myPid()).commit()
        assertTrue(db.isOpen)
    }

    @Test fun recoverEncryptedCommitAndStaleTaskAfterProcessDeath():Unit=runBlocking {
        val context=context();val db=(context.applicationContext as LedgerApplication).db
        val prefs=context.getSharedPreferences("qa-process-recovery",0)
        val prepared=prefs.getInt("preparedPid",0)
        assertTrue("Run prepare first, then host force-stop before recover",prepared>0)
        assertNotEquals("A new process must load the encrypted data",prepared,android.os.Process.myPid())
        try {
            assertEquals(entry,db.ledger().entry(entry.id))
            assertEquals(account,db.ledger().currentAccounts().single {it.id==account.id})
            assertEquals(8710000L,Finance.balance(account,listOf(entry)))
            assertEquals(1,db.agentState().commits().count {it.requestId==request})
            val store=SqlChatSessions(context,db)
            assertTrue(store.load().any {it.id==session})
            val recovered=store.context(session)!!
            assertEquals(entry.id,recovered.lastSavedEntryId);assertNull(recovered.pendingRequestId)
        } finally {
            SqlChatSessions(context,db).delete(session)
            db.withTransaction {
                db.ledger().removeEntryPermanently(entry.id)
                db.openHelper.writableDatabase.execSQL("DELETE FROM ai_commit_log WHERE requestId=?",arrayOf(request))
                db.openHelper.writableDatabase.execSQL("DELETE FROM accounts WHERE id=?",arrayOf(account.id))
            }
            prefs.edit().clear().commit()
        }
    }
}
