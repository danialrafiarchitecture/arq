package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class FinancialAgentTest {
    private val month=YearMonth.of(2026,9)
    private val wallet=Account(id="gopay",name="GoPay",opening=100000000)
    private val entry=Entry(id="bubur",merchant="Bubur",amount=2550000,account="gopay",category="Food & Dining",date="2026-09-20")
    private fun data(entries:List<Entry> = listOf(entry),bills:List<Bill> = emptyList())=FinancialSnapshot(listOf(wallet),entries,bills,emptyList(),emptyList(),emptyList(),LocalDate.of(2026,9,23))
    @Test fun billTotalIncludesEveryRecordAndMatchesNativeSummary() {
        val bills=(1..12).map {Bill(id="$it",name="Bill $it",amount=it*100L,due="2026-09-20",recurrence="Once")}+Bill(name="Paid",amount=320,status="Paid",due="2026-09-01")+Bill(name="Future",amount=99999,due="2026-10-01")
        val answer=FinancialAgent.billsAnswer(data(bills=bills),month,"Berapa total tagihan bulan ini?")
        val summary=BillOccurrences.summary(bills,month,LocalDate.of(2026,9,23))
        assertTrue(answer.contains(Money.format(summary.unpaid)));assertTrue(answer.contains(Money.format(summary.total)));assertTrue(answer.contains("Bill 12"));assertFalse(answer.contains("Future"))
    }
    @Test fun explicitAllBillsIncludesAllUnpaidDates() {val s=data(bills=listOf(Bill(name="Old",amount=100,due="2026-08-01"),Bill(name="Next",amount=200,due="2026-10-01")));val answer=FinancialAgent.billsAnswer(s,month,"Semua tagihan apa yang harus aku bayar?");assertTrue(answer.contains(Money.format(300)));assertTrue(answer.contains("Old"));assertTrue(answer.contains("Next"))}
    @Test fun pausedAndDeletedBillsDoNotBecomePayable() {val s=data(bills=listOf(Bill(amount=100,status="Paused",due="2026-09-01"),Bill(amount=200,status="Deleted",due="2026-09-01")));assertTrue(FinancialAgent.billsAnswer(s,month,"total bills this month").contains(Money.format(0)))}
    @Test fun periodUsesSelectionAndSupportsNamedMonths() {val selected=YearMonth.of(2026,7);val today=LocalDate.of(2026,10,3);assertEquals(selected,FinancialAgent.period("analyze",selected,today));assertEquals(month,FinancialAgent.period("bulan lalu",selected,today));assertEquals(YearMonth.of(2025,10),FinancialAgent.period("Oktober 2025",selected,today))}
    @Test fun createCannotBeMisroutedAsSearch() {val p=FinancialAgent.route(AiProposal(action="search",query="Bubur"),"Beli makan di Bubur 25.500 pakai GoPay.",data(),"");assertEquals("transaction",p.action);assertEquals("Bubur",p.merchant);assertEquals(2550000L,Money.parse(p.amount));assertEquals("gopay",p.account)}
    @Test fun searchDoesNotCreateARecordAndAcceptsAnAmountFilter() {val p=FinancialAgent.route(AiProposal(action="transaction"),"Cari transaksi Bubur 25.500.",data(),"");assertEquals("search",p.action);assertEquals(listOf(entry),FinancialAgent.search(listOf(entry,entry.copy(id="other",amount=3000000)),p.query))}
    @Test fun followupEditResolvesLatestSuccessfulEntry() {val p=FinancialAgent.route(AiProposal(),"Yang tadi ubah jadi 30 ribu",data(),entry.id);assertEquals("transaction_edit",p.action);assertEquals(entry.id,p.targetId);assertEquals(3000000L,Money.parse(p.amount))}
    @Test fun deletedFollowupTargetIsNotInvented() {val p=FinancialAgent.route(AiProposal(),"hapus yang barusan",data(emptyList()),entry.id);assertEquals("answer",p.action);assertTrue(p.reply.contains("Transaksi mana"))}
    @Test fun pendingFollowupRetainsDraftIdentity() {val draft=AiProposal(action="transaction",amount="25500",requestId="pending");val p=FinancialAgent.route(AiProposal(),"yang tadi ubah jadi 30 ribu",data(emptyList()),"",draft);assertEquals("pending",p.requestId);assertEquals(3000000L,Money.parse(p.amount))}
    @Test fun ambiguousTargetsRequireClarification() {val s=data(listOf(entry,entry.copy(id="two",date="2026-09-21")));assertNull(FinancialAgent.target("hapus Bubur",s,""));assertEquals(entry.id,FinancialAgent.target("hapus Bubur tanggal 2026-09-20",s,"")?.id)}
    @Test fun spokenIndonesianAmountPreservesEntityValue() {assertEquals(2550000L,FinancialAgent.amount("Beli makan di Bubur dua puluh lima ribu lima ratus pakai GoPay"));assertEquals(125000000L,FinancialAgent.amount("satu juta dua ratus lima puluh ribu"))}
    @Test fun datesAndTermsDoNotReplacePurchaseAmount() {assertEquals(20000000L,FinancialAgent.amount("Pada 20 September 2026 beli McD 200.000 cicil 3 bulan bunga 2%"));assertEquals(2550000L,FinancialAgent.amount("Beli Bubur 25.500 tanggal 2026-09-20"))}
    @Test fun gopayLaterDoesNotMatchGopay() {val s=data().copy(accounts=listOf(wallet,Account(id="later",name="GoPayLater",type="Credit")));assertEquals("later",FinancialAgent.route(AiProposal(),"beli McD 200000 pakai GoPayLater",s,"").account)}
    @Test fun generatedFiguresAndUnknownInsightIdsAreRejected() {val candidates=FinancialAgent.insights(data(),"Transactions",month);assertThrows(IllegalArgumentException::class.java){FinancialAgent.select("{\"insightIds\":[\"invented\"]}",candidates)};val selected=FinancialAgent.select("{\"insightIds\":[\"cashflow\"],\"amount\":999999}",candidates);assertTrue(selected.first().detail.contains(Money.format(entry.amount)));assertFalse(selected.first().detail.contains("999999"))}
    @Test fun historicalPeriodsNeverShowCurrentPaceProjection() {assertFalse(FinancialAgent.insights(data().copy(today=LocalDate.of(2026,10,3)),"Spending",month).any {it.projection})}
    @Test fun emptyPeriodsDoNotInventTrends() {assertTrue(FinancialAgent.insights(data(emptyList()),"Income",month).any {it.id=="empty"});assertFalse(FinancialAgent.insights(data(emptyList()),"Income",month).any {it.id=="forecast"})}
    @Test fun accountBalanceAnswerUsesTheActualAccount() {assertTrue(FinancialAgent.exactAnswer(data(),month,"Accounts","Berapa saldo GoPay?")!!.contains(Money.format(wallet.opening-entry.amount)))}
    @Test fun staleListLimitsCannotChangeContextTotal() {val bills=(1..20).map {Bill(name="Bill $it",amount=10000,due="2026-09-20")};val s=data(bills=bills);val json=AgentOrchestrator.facts(s,month,"Bills","",emptyList(),emptyList());val facts=com.google.gson.JsonParser.parseString(json).asJsonObject;assertEquals(Money.edit(200000),facts.getAsJsonObject("completeBillTotals").get("unpaid").asString);assertEquals(10,facts.getAsJsonArray("bills").size())}
    @Test fun cacheKeyDoesNotDependOnDatabaseRowOrder() {val s=data().copy(accounts=listOf(wallet,wallet.copy(id="second")),entries=listOf(entry,entry.copy(id="two")));assertEquals(FinancialAgent.key(s,"Transactions",month),FinancialAgent.key(s.copy(accounts=s.accounts.reversed(),entries=s.entries.reversed()),"Transactions",month))}
    @Test fun analysisModesAreExplicit() {assertEquals(AnalysisMode.COMPARE,FinancialAgent.mode("bandingkan bulan ini"));assertEquals(AnalysisMode.FORECAST,FinancialAgent.mode("forecast spending"));assertEquals(AnalysisMode.RECOMMEND,FinancialAgent.mode("sebaiknya alokasikan uang"));assertEquals(AnalysisMode.CALCULATE,FinancialAgent.mode("hitung 25000 + 30000"))}
    @Test fun duplicateAccountNamesNeverBecomeAnArbitraryModelChoice() {val s=data().copy(accounts=listOf(wallet,wallet.copy(id="duplicate")));assertEquals("",FinancialAgent.route(AiProposal(account="duplicate"),"Beli Bubur 25500 pakai GoPay",s,"").account)}
    @Test fun unqualifiedBillQuestionUsesSelectedPeriod() {val s=data(bills=listOf(Bill(name="Next month",amount=123400,due="2026-10-01")));assertFalse(FinancialAgent.billsAnswer(s,month,"Tagihan apa harus aku bayar?").contains("Next month"))}
    @Test fun visualAccountCannotUseAnUnsupportedModelGuess() {assertEquals("",AiSkills.visualAccount(AiProposal(account="GoPay"),listOf(wallet)).account);assertEquals("",AiSkills.visualAccount(AiProposal(account="GoPay",accountEvidence="GoPay QRIS terminal"),listOf(wallet)).account);assertEquals(wallet.id,AiSkills.visualAccount(AiProposal(account="GoPay",accountEvidence="Paid with GoPay"),listOf(wallet)).account)}

    @Test fun newestUnsavedDraftTakesPrecedenceOverTheLastSavedTransaction() {val pending=AiProposal(action="transaction",merchant="New purchase",requestId="new");val changed=FinancialAgent.route(AiProposal(),"yang makan tadi ubah jadi 28 ribu",data(),entry.id,pending);assertEquals("transaction",changed.action);assertEquals("new",changed.requestId);assertEquals(2800000L,Money.parse(changed.amount))}
    @Test fun alreadySavedDraftCannotBeCreatedAgainByFollowup() {val saved=AiProposal(action="transaction",requestId=entry.id);assertEquals("transaction_edit",FinancialAgent.route(AiProposal(),"yang tadi ubah jadi 28 ribu",data(),entry.id,saved).action)}

}
