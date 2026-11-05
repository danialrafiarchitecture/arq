package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class AgentToolsTest {
    private val month=YearMonth.of(2026,10)
    private val accounts=listOf(Account(id="bca",name="BCA"),Account(id="gopay",name="GoPay",type="E-money"))
    private val entries=listOf(Entry(id="pln",merchant="PLN",amount=34900000,account="bca",date="2026-10-02",category="Home & Utilities"),Entry(id="food",merchant="Tobys",amount=3450000,account="gopay",date="2026-09-30"),Entry(amount=99900000,date="2026-10-04"),Entry(amount=99900000,date="2026-10-01",deleted=true),Entry(amount=2000000,date="2026-09-23"))
    private val snapshot=FinancialSnapshot(accounts,entries,listOf(Bill(name="BPJS",amount=15150000,due="2026-10-10"),Bill(name="Google One",amount=3552000,due="2026-10-12"),Bill(name="Next month",amount=100000,due="2026-11-01")),emptyList(),emptyList(),emptyList(),LocalDate.of(2026,10,3))
    private fun tools()=AgentTools(snapshot,month,listOf(Category("Food & Dining"),Category("Salary","Income")),emptyList())
    @Test fun transferShorthandKeepsAdminFeeSeparate() {val p=AgentLanguage.draft("tf bca ke gopay 45k biaya admin 1k",snapshot)!!;assertEquals("Transfer",p.type);assertEquals(4500000L,Money.parse(p.amount));assertEquals(100000L,Money.parse(p.fee));assertEquals("bca",p.account);assertEquals("gopay",p.destination)}
    @Test fun transferDirectionAndFeeOrderAreExplicit() {val p=AgentLanguage.draft("biaya admin 1k transfer ke gopay 45k dari bca",snapshot)!!;assertEquals("bca",p.account);assertEquals("gopay",p.destination);assertEquals(4500000L,Money.parse(p.amount))}
    @Test fun millionSuffixDoesNotBecomeSixRupiah() {assertEquals(600000000L,Money.parse(AgentLanguage.draft("gajian 6m bca",snapshot)!!.amount))}
    @Test fun salaryAbbreviationResolvesAccountAndAmount() {val p=AgentLanguage.draft("gajian 6jt bca",snapshot)!!;assertEquals("Income",p.type);assertEquals(600000000L,Money.parse(p.amount));assertEquals("bca",p.account)}
    @Test fun gopayLaterSpacingDoesNotSelectGopay() {val both=accounts+Account(id="later",name="GoPayLater",type="Credit");assertEquals(listOf("later"),AgentLanguage.accounts("makan pakai GoPay Later 200k",both).map {it.id})}
    @Test fun explicitAccountAndMerchantOverrideModelExampleBias() {val t=AgentTools(snapshot,month,emptyList(),emptyList(),request="makan tobys 34.5k gopay");t.prepare(mapOf("amount" to "45000","source" to "BCA","destination" to "GoPay"));assertEquals("gopay",t.proposal!!.account);assertEquals("tobys",t.proposal!!.merchant);assertEquals("",t.proposal!!.destination);assertEquals(3450000L,Money.parse(t.proposal!!.amount))}
    @Test fun newPurchaseCannotBeMisclassifiedAsTransferByModel() {val t=AgentTools(snapshot,month,emptyList(),emptyList(),request="beli makan Warung 32rb pake GoPay");t.prepare(mapOf("type" to "Transfer","amount" to "32000","source" to "GoPay"));assertEquals("Expense",t.proposal!!.type);assertEquals("",t.proposal!!.destination)}
    @Test fun backdatedShorthandKeepsYesterday() {assertEquals("2026-10-02",AgentLanguage.draft("kmrn tf bca ke gopay 45k",snapshot)!!.date)}
    @Test fun questionsAndMissingAccountsNeverBecomeAnInventedDraft() {assertNull(AgentLanguage.draft("berapa total transfer bca ke gopay 45k",snapshot));assertNull(AgentLanguage.draft("buka menu tf",snapshot));assertNull(AgentLanguage.draft("tf bca ke cash 45k",snapshot))}
    @Test fun weekCrossesMonthAndExcludesFutureDeletedRows() {val t=tools();val r=t.read("spending","this_week");assertEquals("2026-09-28 — 2026-10-03",r["period"]);assertEquals(Money.format(38350000),t.render(r["spending"].toString()));assertEquals(Money.format(2000000),t.render(r["previous_week_same_days_spending"].toString()))}
    @Test fun nextBillLooksAheadAndSelectedMonthIncludesUpcomingDays() {val t=tools();val r=t.read("bills","selected");assertEquals(2,r["unpaid_count"]);assertEquals("BPJS",(r["next_unpaid"] as Map<*,*>)["name"]);assertEquals(1,t.read("bills","2026-11")["unpaid_count"])}
    @Test fun amountFollowupFindsMatchingRecord() {val r=tools().read("transactions","all","349k");val records=r["records"] as List<*>;assertEquals(1,records.size);assertEquals("PLN",(records[0] as Map<*,*>)["merchant"])}
    @Test fun accountFilterAppliesToTotalsNotJustVisibleRows() {val t=tools();val r=t.read("spending","this_week","GoPay");assertEquals(Money.format(3450000),t.render(r["spending"].toString()));assertEquals(1,r["record_count"])}
    @Test fun unknownBillAmountIncludesActualTransactionEvidence() {val r=tools().read("bills","selected","349k");assertEquals(0,r["record_count"]);assertEquals("PLN",((r["matching_transactions"] as List<*>)[0] as Map<*,*>)["merchant"])}
    @Test fun exactEvidenceRendersAndInventedCurrencyIsRejected() {val t=tools();val r=t.read("spending");assertTrue(t.render("Pengeluaranmu ${r["spending"]}.").contains(Money.format(34900000)));assertThrows(IllegalArgumentException::class.java){t.render("Rp900.000")};assertThrows(IllegalArgumentException::class.java){t.render("[[m999]]")};assertThrows(IllegalArgumentException::class.java){t.render("50% lebih tinggi")}}
    @Test fun preparingDraftDoesNotChangeLedgerAndRejectsInvalidTerms() {val t=tools();assertEquals(false,t.prepare(mapOf("type" to "Transfer","amount" to "45k","source" to "BCA","destination" to "GoPay","fee" to "1k"))["saved"]);assertEquals("bca",t.proposal!!.account);assertEquals(entries,snapshot.entries);assertThrows(IllegalArgumentException::class.java){tools().prepare(mapOf("amount" to "100","months" to "121"))};assertThrows(IllegalArgumentException::class.java){tools().prepare(mapOf("amount" to "100","fee" to "-1"))}}
    @Test fun abbreviatedFollowupKeepsDraftIdentity() {val p=AiProposal(action="transaction",requestId="pending",amount="45000");val changed=FinancialAgent.route(p,AgentLanguage.normalize("yg tadi ubah jd 50k"),snapshot,"",p);assertEquals("pending",changed.requestId);assertEquals(5000000L,Money.parse(changed.amount))}
    @Test fun editUnsavedDraftPreservesRequestIdentity() {val p=AiProposal(action="transaction",requestId="pending",amount="45000");val t=AgentTools(snapshot,month,emptyList(),emptyList(),pending=p);t.change(mapOf("kind" to "transaction","target" to "last","amount" to "50k"));assertEquals("pending",t.proposal!!.requestId);assertEquals(5000000L,Money.parse(t.proposal!!.amount))}
    @Test fun correctingDraftInstallmentsPreservesPrincipalAndReward() {
        val p=AiProposal(action="transaction",requestId="pending",amount="90000",months=3,rate="2",cashbackPercent="45",account="bca")
        val t=AgentTools(snapshot,month,emptyList(),emptyList(),pending=p)
        t.change(mapOf("kind" to "transaction","target" to "last","months" to "4","rate" to "1.5"))
        assertEquals(4,t.proposal!!.months);assertEquals("1.5",t.proposal!!.rate);assertEquals("90000",t.proposal!!.amount);assertEquals("45",t.proposal!!.cashbackPercent);assertEquals("pending",t.proposal!!.requestId)
    }
}
