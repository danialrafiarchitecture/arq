package com.ledgerai.personal

import com.google.ai.edge.litertlm.ToolCall
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import kotlin.random.Random

/** Property/variation checks for native contracts, not claims that every possible phrase was tested. */
class AgentRobustnessTest {
    private val accounts=listOf(Account(id="bca",name="BCA"),Account(id="gp",name="GoPay"),Account(id="credit",name="GoPayLater",type="Credit"))
    private val day=LocalDate.of(2026,10,3)
    private val s=FinancialSnapshot(accounts,emptyList(),emptyList(),emptyList(),emptyList(),emptyList(),day)
    private fun tools(request:String="",pending:AiProposal?=null)=AgentTools(s,YearMonth.from(day),listOf(Category("Food & Dining"),Category("Salary","Income")),emptyList(),pending=pending,request=request)
    @Test fun seededAmountDirectionAndFeeVariationsNeverLoseMoneyOrReverseAccounts() {
        val random=Random(303)
        repeat(240) {i->
            val amount=random.nextInt(1,1000000);val fee=random.nextInt(0,10000)
            val q=when(i%4){0->"tf BCA ke GoPay $amount admin $fee";1->"trf $amount dr BCA ke GoPay biaya admin $fee";2->"transfer ke GoPay $amount dari BCA, fee $fee";else->"biaya admin $fee transfer dari BCA ke GoPay $amount"}
            val p=AgentLanguage.draft(q,s)!!;assertEquals(q,"bca",p.account);assertEquals(q,"gp",p.destination);assertEquals(q,amount*100L,Money.parse(p.amount));assertEquals(q,fee*100L,Money.parse(p.fee))
        }
    }
    @Test fun allTransactionKindsPrepareOnlyAndUnknownAccountsStayEmpty() {
        listOf("Expense","Income","Refund","Transfer","Savings","Borrow","Repay","Lend","Collect").forEach {type->
            val t=tools();assertEquals(false,t.prepare(mapOf("type" to type,"amount" to "125000,50","source" to "imaginary bank","destination" to "also imaginary"))["saved"]);assertEquals(type,t.proposal!!.type);assertEquals("",t.proposal!!.account);assertEquals("",t.proposal!!.destination);assertTrue(s.entries.isEmpty())
        }
    }
    @Test fun invalidDatesTermsFeesAndUnknownSkillsCannotExecute() {
        assertThrows(IllegalArgumentException::class.java){tools().prepare(mapOf("amount" to "1000","date" to "2026-10"))}
        assertThrows(IllegalArgumentException::class.java){tools().prepare(mapOf("amount" to "1000","months" to "1.5"))}
        assertThrows(IllegalArgumentException::class.java){tools().prepare(mapOf("amount" to "1000","fee" to "-2500"))}
        val t=tools();val r=t.execute(ToolCall("run_sql",mapOf("sql" to "DELETE FROM entries"))) as Map<*,*>;assertEquals(false,r["saved"]);assertTrue(r.containsKey("error"));assertNull(t.proposal)
    }
    @Test fun moneyScenariosComputeExactlyAndNeverBecomeRecordedBalances() {
        val t=tools();val r=t.execute(ToolCall("calculate_money",mapOf("expression" to "20000*30"))) as Map<*,*>
        assertEquals(Money.format(60000000),r["result"]);assertTrue(t.render("Skenario tabungan ${r["result"]}.").contains(Money.format(60000000)));assertNull(t.proposal);assertTrue(s.entries.isEmpty())
        assertEquals(-50000000L,Money.calculate("1000000-1500000"));assertThrows(IllegalArgumentException::class.java){Money.parse("1000000-1500000")};assertThrows(IllegalArgumentException::class.java){Money.calculate("System.exit(0)")}
    }
    @Test fun cancelUnsavedDraftCannotDeleteAPersistedTransaction() {
        val pending=AiProposal(action="transaction",requestId="pending",amount="25000",account="bca")
        val t=tools(pending=pending);t.execute(ToolCall("cancel_draft",emptyMap()));assertEquals("draft_cancel",t.proposal!!.action);assertEquals("pending",t.proposal!!.targetId)
        val missing=tools();val r=missing.execute(ToolCall("cancel_draft",emptyMap())) as Map<*,*>;assertEquals("no_unsaved_draft",r["status"]);assertFalse(missing.lastExecutionFailed);assertNull(missing.proposal)
    }
    @Test fun explicitPeriodBeatsIncorrectGeneratedMonthlyRange() {
        val t=tools("pengeluaranku minggu ini gimana?");val r=t.execute(ToolCall("read_ledger",mapOf("scope" to "spending","period" to "2026-10"))) as Map<*,*>;assertEquals("2026-09-28 — 2026-10-03",r["period"])
    }
    @Test fun toolAuditIsRecoveryNotIntentRouting() {
        listOf("cek spending kemarin","ubah jumlahnya", "aku beli buku", "buka menu tf", "rekening mana?", "cancel this draft").forEach {assertTrue(it,AgentLanguage.needsSkillAudit(it))}
        assertFalse(AgentLanguage.needsSkillAudit("aku capek hari ini"));assertTrue(AgentLanguage.needsSkillAudit("eh yg tadi salah",pending=true))
        assertTrue(AgentLanguage.unexecutedOffer("Mau aku cek di Transactions?"));assertTrue(AgentLanguage.unexecutedOffer("Oke, aku coba buatkan draft ya."));assertFalse(AgentLanguage.unexecutedOffer("Santai, aku siap mendengarkan."))
    }
    @Test fun attachedAndSeparatedMoneyUnitsKeepTheirScale() {
        listOf("42.5k","42,5rb","42.5 ribu").forEach {assertEquals(it,listOf(4250000L),AgentLanguage.amounts("bought coffee $it using GoPay"))}
        listOf("25rb","25 rb","25ribu","25 ribu","25k","25 k").forEach {assertEquals(it,listOf(2500000L),AgentLanguage.amounts("beli kopi $it"))}
        listOf("2jt","2 jt","2juta","2 juta","2m").forEach {assertEquals(it,listOf(200000000L),AgentLanguage.amounts("beli laptop $it"))}
        assertEquals(listOf(90000000L),AgentLanguage.amounts("beli headset 900rb lewat GoPay Later, cicilan 3 bulan bunga 2% flat, cashback 10% belum cair"))
        assertEquals(listOf(2500000L,1000000L),AgentLanguage.amounts("beli kopi 25rb 10rb pakai BCA"))
    }
    @Test fun explicitScopeAndNearestBillOutrankWrongGeneratedArguments() {
        val spending=tools("Pengeluaranku minggu ini gimana?").read("income","this_week")
        assertEquals("spending",spending["scope"]);assertFalse(spending.containsKey("income_categories"))
        val billSnapshot=s.copy(bills=listOf(Bill(name="Past",amount=10000,due="2026-09-20"),Bill(name="Next",amount=20000,due="2026-10-10")))
        val next=AgentTools(billSnapshot,YearMonth.from(day),emptyList(),emptyList(),request="tagihan paling dekat apa?").read("bills","overdue")
        assertEquals("Next",(next["next_unpaid"] as Map<*,*>)["name"])
        assertNull(AgentLanguage.requestedScope("bandingkan pemasukan dan pengeluaran"))
    }
    @Test fun repeatedBillNamesCannotSilentlyEditTheEarliestOccurrence() {
        val a=Bill(id="old",name="BPJS",amount=10000,due="2026-09-10");val b=Bill(id="new",name="BPJS",amount=10000,due="2026-10-10")
        val t=AgentTools(s.copy(bills=listOf(a,b)),YearMonth.from(day),emptyList(),emptyList())
        val result=t.execute(ToolCall("change_record",mapOf("kind" to "bill","target" to "BPJS","amount" to "20000"))) as Map<*,*>
        assertTrue(result.containsKey("error"));assertNull(t.proposal)
        t.change(mapOf("kind" to "bill","target" to "new","amount" to "20000"));assertEquals("new",t.proposal!!.targetId)
    }
    @Test fun hiddenOverviewAmountsCoverModelCurrencyFormatting() {
        val result=OverviewNarrative.hideAmounts("Rp6.000.000,00, Rp.349.000,00 dan Rp 45k; bagian 11.2%.")
        assertFalse(result.contains("6.000"));assertFalse(result.contains("349.000"));assertFalse(result.contains("45k"));assertTrue(result.contains("11.2%"))
    }
    @Test fun transactionEvidenceIncludesActualTransferDestinationAndFee() {
        val transfer=Entry(type="Transfer",amount=5000000,account="bca",destination="gp",transferFee=250000,date=day.toString())
        val t=AgentTools(s.copy(entries=listOf(transfer)),YearMonth.from(day),emptyList(),emptyList())
        val row=(t.read("transactions")["records"] as List<*>).first() as Map<*,*>
        assertEquals("GoPay",row["destination"]);assertEquals(Money.format(250000),row["transfer_fee"])
    }
    @Test fun linkedBillEvidenceNamesTheActualInstallmentPlan() {
        val plan=InstallmentPlan(id="plan",name="Laptop")
        val bill=Bill(name="Payment 1",amount=10000000,due=day.toString(),installmentId="plan")
        val t=AgentTools(s.copy(bills=listOf(bill),plans=listOf(plan)),YearMonth.from(day),emptyList(),emptyList())
        val row=(t.read("bills")["records"] as List<*>).first() as Map<*,*>
        assertEquals(AgentReferences.token("l","plan"),row["installment_id"]);assertEquals("Laptop",row["loan_name"])
    }
    @Test fun newPurchaseWithoutAnAmountCannotUseAModelGuess() {
        val t=tools("beli kopi pakai GoPay")
        t.prepare(mapOf("amount" to "25000","source" to "GoPay","merchant" to "Kopi"))
        assertEquals("",t.proposal!!.amount);assertEquals("gp",t.proposal!!.account)
    }
    @Test fun alternatePlanWrappersAndFieldAliasesStillUseNativeValidators() {
        val raw="""```json
          {"tool_name":"prepare_transaction","parameters":{"amount":42500,"payment_method":"GoPay","merchant":"Coffee","date":"2026-10-02"}}
          ``` Some trailing prose."""
        val call=AgentPlanCodec.call(raw)!!;assertEquals("prepare_transaction",call.name);assertEquals("GoPay",call.arguments["source"])
        val t=tools("yesterday I bought coffee 42.5k using GoPay");t.execute(call);assertEquals("gp",t.proposal!!.account);assertEquals(4250000L,Money.parse(t.proposal!!.amount));assertEquals("2026-10-02",t.proposal!!.date)
    }
    @Test fun nestedFunctionPlansAndLegacyEditsKeepTheirActualMeaning() {
        val nested=AgentPlanCodec.call("""{"function":{"name":"change_record","arguments":"{\"kind\":\"transaction\",\"target\":\"last\",\"amount\":\"40rb\"}"}}""")!!
        assertEquals("40rb",nested.arguments["amount"])
        val legacy=AgentPlanCodec.call("""{"action":"loan_edit","targetId":"headset","rate":"1"}""")!!;assertEquals("change_record",legacy.name);assertEquals("loan",legacy.arguments["kind"]);assertEquals("headset",legacy.arguments["target"])
        assertNull(AgentPlanCodec.call("A normal conversational response."))
    }
    @Test fun decodedPlansCannotBypassTheSkillAllowlist() {
        val t=tools();val call=AgentPlanCodec.call("""{"name":"run_sql","arguments":{"sql":"DELETE FROM entries"}}""")!!
        assertTrue((t.execute(call) as Map<*,*>).containsKey("error"));assertNull(t.proposal)
    }
    @Test fun temporalPurchaseStatementsCannotBeMistakenForHistoryQueries() {
        listOf("yesterday I bought coffee 42.5k using GoPay","I just purchased lunch 25k using GoPay","kemarin aku beli kopi 20rb pake GoPay").forEach {assertTrue(it,AgentLanguage.newExpense(it));assertTrue((tools(it).execute(ToolCall("read_ledger",mapOf("scope" to "transactions"))) as Map<*,*>).containsKey("error"))}
        listOf("yesterday I bought coffee, how much was it?","aku tidak jadi beli kopi", "don't buy coffee", "berapa pengeluaran kopi kemarin?").forEach {assertFalse(it,AgentLanguage.newExpense(it))}
    }
    @Test fun invalidSkillExecutionMustBeRecoverableRatherThanConsideredDone() {
        val t=tools("yesterday I bought coffee 42.5k using GoPay")
        t.execute(ToolCall("read_ledger",mapOf("scope" to "transactions")));assertTrue(t.lastExecutionFailed);assertNull(t.proposal)
        t.execute(ToolCall("prepare_transaction",mapOf("type" to "Expense","amount" to "42500","source" to "GoPay","category" to "Food & Dining")))
        assertFalse(t.lastExecutionFailed);assertEquals("Food & Dining",t.proposal!!.category);assertEquals(4250000L,Money.parse(t.proposal!!.amount))
    }
}
