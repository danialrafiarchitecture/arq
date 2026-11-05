package com.ledgerai.personal

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import java.time.LocalDate

class V030IntegrationTest {
    @Test fun pendingCashbackPostsExactlyOnceWithoutReducingDebt()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext;val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java).build()
        try {val dao=db.ledger();val cash=Account(id="cash",name="Cash");val credit=Account(id="credit",name="Credit",type="Credit");dao.put(cash);dao.put(credit);dao.put(Entry(id="purchase",amount=20000000,account="credit",merchant="McD"));val reward=PendingReward(id="reward",entryId="purchase",merchant="McD",amount=9000000);dao.put(reward);assertEquals(0L,Finance.total(dao.currentEntries(),"Income"));assertTrue(runCatching {RewardPosting.receive(db,reward,credit.id,9000000,LocalDate.now().toString())}.isFailure);RewardPosting.receive(db,reward,cash.id,9000000,LocalDate.now().toString());assertEquals(9000000L,Finance.balance(cash,dao.currentEntries()));assertEquals(-20000000L,Finance.balance(credit,dao.currentEntries()));assertTrue(runCatching {RewardPosting.receive(db,reward,cash.id,9000000,LocalDate.now().toString())}.isFailure);assertEquals(1,dao.currentEntries().count {it.type=="Income"})}finally {db.close()}
    }
    @Test fun linkedDeletionRemovesRewardAndReceivedIncomeAtomically()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java).build()
        try {val dao=db.ledger();dao.put(Account(id="cash",name="Cash"));dao.put(Account(id="credit",name="Credit",type="Credit"));dao.put(Entry(id="purchase",amount=20000000,account="credit",merchant="McD"));dao.put(Entry(id="received",type="Income",amount=9000000,account="cash"));dao.put(PendingReward(id="reward",entryId="purchase",merchant="McD",amount=9000000,status="Received",receivedEntry="received"));dao.put(InstallmentPlan(id="plan",originEntry="purchase",principal=20000000,loanAccount="credit",sourceAccount="cash"));dao.put(Bill(id="payment",installmentId="plan",loanAccount="credit",account="cash",amount=20000000));LoanPlanDeletion.delete(db,"plan");assertTrue(dao.currentRewards().isEmpty());assertTrue(dao.allEntries().isEmpty());assertTrue(dao.currentBills().isEmpty());assertTrue(dao.currentInstallments().isEmpty())}finally {db.close()}
    }
    @Test fun xlsxReaderPreservesQuotedTextAndDecimalMoney() {
        val bytes=ByteArrayOutputStream();ZipOutputStream(bytes).use {zip->fun add(name:String,value:String){zip.putNextEntry(ZipEntry(name));zip.write(value.toByteArray());zip.closeEntry()};add("xl/sharedStrings.xml","<sst><si><t>amount</t></si><si><t>merchant</t></si><si><t>Bu Pur</t></si></sst>");add("xl/worksheets/sheet1.xml","<worksheet><sheetData><row><c r=\"A1\" t=\"s\"><v>0</v></c><c r=\"B1\" t=\"s\"><v>1</v></c></row><row><c r=\"A2\"><v>25500.56</v></c><c r=\"B2\" t=\"s\"><v>2</v></c></row></sheetData></worksheet>")};val table=LocalDocuments.xlsx(bytes.toByteArray()).single();assertEquals("amount",table[0][0]);assertEquals(2550056L,Money.parse(table[1][0]));assertEquals("Bu Pur",table[1][1])
    }
}
