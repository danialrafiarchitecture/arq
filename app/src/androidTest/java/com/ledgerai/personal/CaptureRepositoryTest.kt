package com.ledgerai.personal

import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.Assert.*
import org.junit.Test

/** Encrypted disposable databases and synthetic evidence only. */
class CaptureRepositoryTest {
    private fun fixture(test:suspend (LedgerDatabase,CaptureRepository,Account,Account)->Unit)=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext;check(context.packageName=="com.ledgerai.personal.benchmark")
        val name="capture-qa-${uid()}.db";System.loadLibrary("sqlcipher")
        val db=Room.databaseBuilder(context,LedgerDatabase::class.java,name).openHelperFactory(SupportOpenHelperFactory(Vault.key(context))).build()
        try {val bank=Account(id="qa-bank",name="QA bank",opening=100000000);val wallet=Account(id="qa-wallet",name="QA wallet",type="E-wallet")
            db.ledger().put(bank);db.ledger().put(wallet);Taxonomy.initialize(db.ledger())
            listOf("com.gojek.gopay","com.gojek.app","com.jago.digitalBanking").forEach {db.capture().put(CaptureBinding(it,bank.id,wallet.id,"verified-route",accountHint="Funding QA bank"))}
            test(db,CaptureRepository(db),bank,wallet)
        }finally{db.close();context.deleteDatabase(name)}
    }
    private fun event(source:String="com.gojek.gopay",key:String="n1",ref:String="TX100",amount:String="45.000",posted:Long=System.currentTimeMillis(),merchant:String="Kopi Kenangan")=CapturedEvent(source,key,posted,"Payment successful","QRIS payment Rp$amount at $merchant Ref: $ref Funding QA bank")
    private suspend fun approve(db:LedgerDatabase,repo:CaptureRepository,c:CaptureCandidate,amount:Long?=null):Entry {
        val row=repo.entry(c).copy(amount=amount?:repo.entry(c).amount,category="Food & Dining")
        repo.draft(c.id,row,"IDR",true);CaptureTransactionWriter.commit(db,row,ReviewedWrite.confirm("capture:${c.id}",row,null,0,false));return row
    }
    @Test fun threeProvidersCreateOneCanonicalCandidateAndInboxItem()=fixture {db,repo,_,_->
        val t=System.currentTimeMillis();val a=repo.ingest(event(posted=t))!!;val b=repo.ingest(event("com.gojek.app","n2",posted=t+2000))!!;val c=repo.ingest(event("com.jago.digitalBanking","n3",posted=t+6000))!!
        assertEquals(a.id,b.id);assertEquals(a.id,c.id);assertEquals(3,repo.dao.evidenceFor(a.id).size);assertEquals(1,repo.dao.page(50,0).size);assertTrue(db.ledger().currentEntries().isEmpty())
    }
    @Test fun callbacksAndConfirmedSavesAreIdempotent()=fixture {db,repo,bank,_->
        val e=event();val c=repo.ingest(e)!!;assertEquals(c.id,repo.ingest(e)!!.id);val row=approve(db,repo,c)
        repeat(2){CaptureTransactionWriter.commit(db,row,ReviewedWrite.confirm("capture:${c.id}",row,null,0,false))}
        assertEquals(1,db.ledger().currentEntries().size);assertEquals(bank.opening-row.amount,Finance.balance(bank,db.ledger().currentEntries()));assertEquals("SAVED",repo.resolve(c.id)!!.state);assertEquals("SAVED",repo.dao.notice("capture:${c.id}")!!.state)
    }
    @Test fun similarPaymentsAndRecycledNotificationKeysRemainSeparate()=fixture {_,repo,_,_->
        val a=repo.ingest(event())!!;val b=repo.ingest(event(key="n1",ref="TX200"))!!;val c=repo.ingest(event(key="n3",ref="TX300",merchant="Other store"))!!
        assertNotEquals(a.id,b.id);assertNotEquals(b.id,c.id);assertEquals(3,repo.dao.allCandidates().size)
    }
    @Test fun changedSuccessfulAmountWithReusedKeyAndNoReferenceCreatesSecondDraft()=fixture {db,repo,_,_->
        val first=event(ref="",posted=System.currentTimeMillis()).let {it.copy(text=it.text.substringBefore(" Ref:"))}
        val second=first.copy(posted=first.posted+1000,text=first.text.replace("45.000","49.000"))
        val a=repo.ingest(first)!!
        val b=repo.ingest(second)!!
        assertNotEquals(a.id,b.id)
        assertEquals(a.id,repo.ingest(first)!!.id)
        assertEquals(b.id,repo.ingest(second)!!.id)
        assertEquals(2,repo.dao.allCandidates().size)
        assertTrue(db.ledger().currentEntries().isEmpty())
    }
    @Test fun userDraftSurvivesRepositoryRecreationAndLateEvidence()=fixture {db,repo,_,_->
        val c=repo.ingest(event())!!;repo.beginReview(c.id);val draft=repo.entry(c).copy(amount=4600000,merchant="User corrected merchant",category="Food & Dining")
        repo.draft(c.id,draft,"IDR",true);repo.ingest(event("com.gojek.app","late"))
        val restored=CaptureRepository(db).resolve(c.id)!!;assertEquals(draft,repo.entry(restored));assertTrue(restored.edited)
    }
    @Test fun pendingCannotBeAcknowledgedAndReadExpiresAtCompletionBoundary()=fixture {db,repo,bank,_->
        val input=event()
        val c=repo.ingest(input)!!
        val id="capture:${c.id}"
        repo.beginReview(c.id)
        assertEquals(0,repo.dao.acknowledge(id,System.currentTimeMillis()))
        assertEquals(listOf(id),repo.dao.notices(50,false,0).first().map {it.id})
        approve(db,repo,c)
        val completed=repo.dao.notice(id)!!.completedAt
        assertTrue(completed>1)
        repo.ingest(input)
        assertEquals(completed,repo.dao.notice(id)!!.completedAt)
        assertTrue(repo.dao.notices(50,false,0).first().isEmpty())
        val after23h59=completed+NOTICE_RETENTION_MS-60_000
        assertEquals(listOf(id),repo.dao.notices(50,true,after23h59-NOTICE_RETENTION_MS).first().map {it.id})
        assertTrue(repo.dao.notices(50,true,completed).first().isEmpty())
        assertTrue(repo.dao.notices(50,true,completed+1).first().isEmpty())
        assertNotNull(repo.dao.notice(id))
        val saved=repo.resolve(c.id)!!
        assertEquals(bank.opening-repo.entry(saved).amount,Finance.balance(bank,db.ledger().currentEntries()))
        assertEquals(1,repo.dao.evidenceFor(c.id).size)
    }
    @Test fun informationalAcknowledgementAndBillResolutionAreSeparate()=fixture {db,repo,bank,_->
        val now=System.currentTimeMillis()
        val bill=Bill(name="QA bill",amount=5000,account=bank.id)
        db.ledger().put(bill)
        repo.dao.put(AppNotice("bill-qa","BILL",bill.id,createdAt=now,updatedAt=now))
        repo.dao.put(AppNotice("info-qa","SYSTEM","tracking-qa",createdAt=now,updatedAt=now))
        assertEquals(0,repo.dao.acknowledge("bill-qa",now+1))
        assertEquals(1,repo.dao.acknowledge("info-qa",now+1))
        repo.dao.completeResolvedBills(now+1)
        assertEquals(0L,repo.dao.notice("bill-qa")!!.completedAt)
        db.ledger().put(bill.copy(status="Paid"))
        repo.dao.completeResolvedBills(now+2)
        assertEquals(now+2,repo.dao.notice("bill-qa")!!.completedAt)
        assertEquals("Paid",db.ledger().bill(bill.id)!!.status)
    }
    @Test fun reusedKeySameAmountDifferentMerchantsAndRealStatusUpdate()=fixture {_,repo,_,_->
        val t=System.currentTimeMillis()
        val pending=event(posted=t).copy(title="Payment pending",text="QRIS payment Rp45.000 at Coffee pending")
        val confirmed=pending.copy(posted=t+1000,title="Payment successful",text="QRIS payment Rp45.000 at Coffee successful")
        val distinct=confirmed.copy(posted=t+2000,text="QRIS payment Rp45.000 at Lunch successful")
        val a=repo.ingest(pending)!!
        val b=repo.ingest(confirmed)!!
        assertEquals(a.id,b.id)
        assertEquals("SUCCESS",repo.dao.evidenceFor(a.id).single().status)
        assertEquals(b.id,repo.ingest(confirmed.copy(posted=t+1500))!!.id)
        assertNotEquals(a.id,repo.ingest(distinct)!!.id)
        assertEquals(2,repo.dao.allCandidates().size)
    }
    @Test fun conflictPreservesAlreadySavedFinancialValues()=fixture {db,repo,_,_->
        val c=repo.ingest(event())!!;val saved=approve(db,repo,c);repo.ingest(event(amount="49.000"))
        val after=repo.resolve(c.id)!!;assertEquals(saved,db.ledger().entry(saved.id));assertEquals("CONFLICT",after.state);assertEquals(saved.id,after.entryId)
    }
    @Test fun pendingCannotBeCommittedWithoutExplicitReview()=fixture {db,repo,_,_->
        val c=repo.ingest(event().copy(title="Payment pending",text="QRIS payment Rp45.000 at Kopi Kenangan pending Ref: TX100"))!!;val row=repo.entry(c).copy(category="Food & Dining")
        var blocked=false;try{CaptureTransactionWriter.commit(db,row,ReviewedWrite.confirm("capture:${c.id}",row,null,0,false))}catch(e:IllegalArgumentException){blocked=true}
        assertTrue(blocked);assertTrue(db.ledger().currentEntries().isEmpty())
    }
    @Test fun linkedExistingManualTransactionHasZeroExtraImpact()=fixture {db,repo,bank,_->
        val c=repo.ingest(event())!!;val existing=repo.entry(c).copy(id="manual-existing",category="Food & Dining",method="manual");db.ledger().put(existing)
        repo.linkExisting(c.id,existing.id);assertEquals(existing.id,repo.resolve(c.id)!!.entryId);assertEquals(1,db.ledger().currentEntries().size);assertEquals(bank.opening-existing.amount,Finance.balance(bank,db.ledger().currentEntries()))
    }
    @Test fun atomicRollbackKeepsCandidateAndLedgerConsistent()=fixture {db,repo,_,_->
        val c=repo.ingest(event())!!;val row=repo.entry(c).copy(category="Food & Dining")
        runCatching {db.withTransaction {CaptureTransactionWriter.commit(db,row,ReviewedWrite.confirm("capture:${c.id}",row,null,0,false));error("Synthetic interrupted transaction")}}
        assertTrue(db.ledger().currentEntries().isEmpty());assertNull(db.agentState().commit("capture:${c.id}"));assertEquals("NEEDS_REVIEW",repo.resolve(c.id)!!.state)
    }
    @Test fun mergedOldTargetResolvesToSurvivor()=fixture {_,repo,_,_->
        val a=repo.ingest(event(ref="TX100"))!!;val b=repo.ingest(event(key="n2",ref="TX200"))!!;repo.merge(a.id,b.id)
        assertEquals(b.id,repo.resolve(a.id)!!.id);assertEquals(1,repo.dao.page(50,0).size);assertEquals(2,repo.dao.evidenceFor(b.id).size)
    }
    @Test fun smartAutoRequiresAnApprovedPatternAndStableSuccessfulEvidence()=fixture {db,repo,_,_->
        val a=repo.ingest(event(ref="TX100",posted=System.currentTimeMillis()-24*60*60*1000L))!!;assertNull(repo.automatic(a.id));approve(db,repo,a);repo.remember(a.id)
        val b=repo.ingest(event(key="n2",ref="TX200"))!!;repo.dao.put(b.copy(createdAt=System.currentTimeMillis()-20000,updatedAt=System.currentTimeMillis()-20000))
        assertNotNull(repo.automatic(b.id));assertFalse(CaptureTransactionWriter.commitAutomatic(db,b.id){false})
        repo.beginReview(b.id) // A user opening review invalidates the previously eligible snapshot.
        assertFalse(CaptureTransactionWriter.commitAutomatic(db,b.id){true});assertNull(db.ledger().entry(repo.entry(b).id))
        val c=repo.ingest(event(key="n3",ref="TX300"))!!;repo.dao.put(c.copy(createdAt=System.currentTimeMillis()-20000,updatedAt=System.currentTimeMillis()-20000))
        assertTrue(CaptureTransactionWriter.commitAutomatic(db,c.id){true})
        assertEquals(2,db.ledger().currentEntries().size);assertEquals("SAVED",repo.resolve(c.id)!!.state)
    }
    @Test fun transferConservesAssetsExceptFee()=fixture {db,repo,bank,wallet->
        val c=repo.ingest(event().copy(text="Top up Rp100.000 at GoPay successful Ref: TOP100"))!!
        val row=repo.entry(c).copy(transferFee=250000,category="Other Expense");repo.draft(c.id,row,"IDR",true)
        CaptureTransactionWriter.commit(db,row,ReviewedWrite.confirm("capture:${c.id}",row,null,0,false))
        val rows=db.ledger().currentEntries();assertEquals(2,rows.size);assertEquals(10000000L,Finance.balance(wallet,rows));assertEquals(bank.opening-250000,Finance.balance(bank,rows)+Finance.balance(wallet,rows))
    }
}
