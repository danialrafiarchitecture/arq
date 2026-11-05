package com.ledgerai.personal

import com.google.ai.edge.litertlm.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class AgentConversationTest {
    @Test fun largeToolEvidenceDoesNotEraseVisibleFollowupContext() {
        val memory=AgentConversation()
        memory.append(listOf(Message.user("Pengeluaran minggu ini dari semua akun?"),Message.model(Contents.of(""),listOf(ToolCall("read_ledger",mapOf("scope" to "spending","period" to "this_week")))),Message.tool(Contents.of(Content.ToolResponse("read_ledger",mapOf("large_sample" to "x".repeat(20000))))),Message.model("Pengeluaran tercatat melalui BCA dan GoPay.")))
        assertTrue(memory.history(1500).isEmpty())
        val visible=memory.dialogue(1500)
        assertEquals(listOf(Role.USER,Role.MODEL),visible.map {it.role})
        assertTrue(visible.first().toString().contains("semua akun"));assertTrue(visible.last().toString().contains("GoPay"))
        assertFalse(visible.any {it.toString().contains("large_sample")})
    }
    private val day=LocalDate.of(2026,10,3)
    private val accounts=listOf(Account(id="bca",name="BCA"),Account(id="gp",name="GoPay"))
    private val s=FinancialSnapshot(accounts,listOf(Entry(merchant="PLN",amount=34900000,account="bca",category="Home & Utilities",date="2026-10-02"),Entry(merchant="Tobys",amount=3450000,account="gp",category="Food & Dining",date="2026-09-30"),Entry(type="Income",amount=600000000,account="bca",category="Salary",date="2026-10-01")),listOf(Bill(name="SD Maid 2",amount=1622800,due="2026-09-20"),Bill(name="BPJS",amount=15150000,due="2026-10-10")),emptyList(),emptyList(),emptyList(),day)
    private fun tools()=AgentTools(s,YearMonth.from(day),emptyList(),emptyList())
    @Test fun roleHistoryKeepsToolEvidenceAndStripsThoughts() {
        val m=AgentConversation();m.append(listOf(Message.user("tagihan terdekat?"),Message.model(Contents.of(""),listOf(ToolCall("read_ledger",mapOf("scope" to "bills")))),Message.tool(Contents.of(Content.ToolResponse("read_ledger",mapOf("next" to "BPJS")))),Message.model(Contents.of("BPJS"),channels=mapOf("thought" to "private reasoning"))))
        val h=m.history(4000);assertEquals(listOf(Role.USER,Role.MODEL,Role.TOOL,Role.MODEL),h.map {it.role});assertTrue(h.last().channels.isEmpty());assertTrue(h[2].toString().contains("BPJS"))
    }
    @Test fun trimmingNeverSplitsUserSkillAnswerTurn() {
        val m=AgentConversation();repeat(8){m.append(listOf(Message.user("question $it"),Message.model("answer $it")))}
        val h=m.history(210);assertTrue(h.isNotEmpty());assertEquals(Role.USER,h.first().role);assertEquals(Role.MODEL,h.last().role);assertEquals(0,h.size%2);m.clear();assertTrue(m.history(4000).isEmpty())
    }
    @Test fun savedEventIncludesExactAccountInsteadOfUnsavedClaim() {val m=AgentConversation();m.saved(Entry(id="saved",merchant="Alfamart",amount=8080000,account="bca"),accounts);assertTrue(m.history(4000).last().toString().contains("BCA"));assertTrue(m.history(4000).last().toString().contains(Money.format(8080000)))}
    @Test fun upcomingBillExcludesHistoricalOverdueButReturnsItSeparately() {val r=tools().read("bills","upcoming");assertEquals("BPJS",(r["next_unpaid"] as Map<*,*>)["name"]);assertEquals(1,r["unpaid_count"]);assertEquals("SD Maid 2",((r["overdue_records"] as List<*>).first() as Map<*,*>)["name"]);assertEquals("SD Maid 2",((tools().read("bills","overdue")["records"] as List<*>).first() as Map<*,*>)["name"])}
    @Test fun incomeFactsContainIncomeCategoriesAndIncomeRowsOnly() {val r=tools().read("income");assertFalse(r.containsKey("spending_share_of_income"));assertFalse(r.containsKey("surplus_before_unpaid_bills"));assertEquals("Salary",((r["categories"] as List<*>).first() as Map<*,*>)["category_name"]);assertTrue((r["records"] as List<*>).all {(it as Map<*,*>)["type"]=="Income"})}
    @Test fun weeklyAccountCoverageUsesBothAccountsAcrossMonthBoundary() {val r=tools().read("spending","this_week");assertEquals(listOf("BCA","GoPay"),r["accounts_with_activity"]);assertEquals(Money.format(38350000),r["spending"]);assertEquals("2026-09-28 — 2026-10-03",r["period"])}
    @Test fun ratiosCannotBeUsedAsCategoryNamesOrInventedAmounts() {val t=tools();t.read("spending","this_week");assertThrows(IllegalArgumentException::class.java){t.render("Fokus kategori 91.0%.")};assertThrows(IllegalArgumentException::class.java){t.render("Kamu hanya menggunakan BCA.")};assertThrows(IllegalArgumentException::class.java){t.render("Rp9.999.999")}}
    @Test fun ambiguousDictationRetainsTwoPrincipalCandidates() {assertEquals(listOf(8000000L,80000L),AgentLanguage.amounts("Belanja di Alfamart 80.000 800 pakai BCA."));assertEquals(listOf(8080000L),AgentLanguage.amounts("Belanja di Alfamart 80800 pake bca"))}
    @Test fun financingTermsAndFeesAreNotPrincipalCandidates() {assertEquals(listOf(20000000L),AgentLanguage.amounts("beli McD 200k pake GoPay Later dicicil 3 bulan bunga 2% cashback 45%"));assertEquals(listOf(4500000L),AgentLanguage.amounts("tf bca ke gopay 45k biaya admin 1k"))}
    @Test fun editPendingDraftByExactIdDoesNotSearchSavedLedger() {val p=AiProposal(action="transaction",requestId="new-draft",merchant="Alfamart",account="bca",amount="80800");val t=AgentTools(s,YearMonth.from(day),emptyList(),emptyList(),pending=p);t.change(mapOf("kind" to "transaction","target" to "new-draft","amount" to "82500"));assertEquals("transaction",t.proposal!!.action);assertEquals("new-draft",t.proposal!!.requestId);assertEquals("bca",t.proposal!!.account);assertEquals(8250000L,Money.parse(t.proposal!!.amount))}
    @Test fun newBillIsPreparedAndNeverPostedByTheSkill() {val t=tools();val r=t.prepareBill(mapOf("name" to "Internet","amount" to "350000","source" to "BCA","date" to "2026-10-10","recurrence" to "Monthly"));assertEquals(false,r["saved"]);assertEquals("bill_new",t.proposal!!.action);assertEquals("bca",t.proposal!!.account);assertEquals("Monthly",t.proposal!!.type);assertEquals(2,s.bills.size)}

}
