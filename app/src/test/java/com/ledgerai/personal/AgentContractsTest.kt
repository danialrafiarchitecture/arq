package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class AgentContractsTest {
    @Test fun fundedOwnedAccountWithSeparateFeeRequiresMovementTypeAndKeepsLiteralFee() {
        val day=LocalDate.of(2026,11,6)
        val s=FinancialSnapshot(listOf(Account(id="bank",name="BCA"),Account(id="wallet",name="GoPay",type="E-wallet")),emptyList(),emptyList(),emptyList(),emptyList(),emptyList(),day)
        val tools=AgentTools(s,java.time.YearMonth.from(day),Taxonomy.defaults.map {Category(it,if(it in Taxonomy.income)"Income"else"Expense")},emptyList(),request="Top up GoPay 110000 dari BCA, biaya adminnya 2500")
        val args=mapOf("type" to "Expense","source" to "bank","destination" to "wallet","amount" to "112500","fee" to "25000")
        assertTrue(assertThrows(IllegalArgumentException::class.java){tools.prepare(args)}.message!!.contains("Transfer"))
        tools.prepare(args+("type" to "Transfer"))
        assertEquals(11000000L,Money.parse(tools.proposal!!.amount));assertEquals(250000L,Money.parse(tools.proposal!!.fee))
    }
    @Test fun explicitFinancingTermsAreCanonicalizedBeforeRejectingModelAliases() {
        val day=LocalDate.of(2026,11,6)
        val s=FinancialSnapshot(listOf(Account(id="credit",name="GoPay Later",type="Credit")),emptyList(),emptyList(),emptyList(),emptyList(),emptyList(),day)
        val tools=AgentTools(s,java.time.YearMonth.from(day),Taxonomy.defaults.map {Category(it,if(it in Taxonomy.income)"Income"else"Expense")},emptyList(),request="Beli makan 50750 pakai GoPay Later, cicil 3 bulan bunga flat bulanan 2%, cashback 5% masih menunggu.")
        tools.prepare(mapOf("type" to "Expense","source" to "credit","amount" to "50750","category" to "Food & Dining","months" to "3.0","rate" to "2%","interestMethod" to "flat","cashback" to "5%"))
        val draft=tools.proposal!!
        assertEquals(3,draft.months);assertEquals("2",draft.rate);assertEquals("Monthly flat",draft.interestMethod);assertEquals("5",draft.cashbackPercent)
        assertEquals(5075000L,Money.parse(draft.amount))
    }
    @Test fun accountCommitmentShareUsesNativeLiquidBalancesAndHasNoZeroDenominatorRatio() {
        val day=LocalDate.of(2026,11,6)
        val s=FinancialSnapshot(listOf(Account(id="bank",name="Bank",opening=100000000)),emptyList(),listOf(Bill(name="Past due",amount=5000000,due="2026-11-04"),Bill(name="Soon",amount=10000000,due="2026-11-08"),Bill(name="Later",amount=90000000,due="2026-12-01")),emptyList(),emptyList(),emptyList(),day)
        val tools=AgentTools(s,java.time.YearMonth.from(day),emptyList(),emptyList())
        val facts=tools.read("accounts")
        assertEquals(Money.format(15000000),facts["bills_overdue_or_due_next_seven_days"])
        assertEquals("15.0%",facts["commitments_share_of_liquid"])
        assertEquals("Bills use 15% of liquid balances.",tools.render("Bills use 15% of liquid balances."))
        val zero=AgentTools(s.copy(accounts=listOf(Account(id="credit",type="Credit",opening=100000000))),java.time.YearMonth.from(day),emptyList(),emptyList()).read("accounts")
        assertFalse(zero.containsKey("commitments_share_of_liquid"))
    }
    @Test fun canonicalReadContextRetainsActualUpcomingRangeForFollowups() {
        val day=LocalDate.of(2026,11,6)
        val bill=Bill(id="health",name="Health",amount=15150000,due="2026-11-08")
        val snapshot=FinancialSnapshot(emptyList(),emptyList(),listOf(bill),emptyList(),emptyList(),emptyList(),day)
        val tools=AgentTools(snapshot,java.time.YearMonth.from(day),emptyList(),emptyList(),request="Tagihan paling dekat?")
        tools.read("bills","this_week")
        assertEquals("upcoming",tools.resolvedReadArguments["period"])
        assertEquals("Health",(tools.lastRead["next_unpaid"] as Map<*,*>)["name"])
        assertEquals("Health",(tools.read("bills","upcoming","all")["next_unpaid"] as Map<*,*>)["name"])
        assertEquals("Jatuh tempo 8 November 2026.",tools.render("Jatuh tempo 8 November 2026."))
        assertTrue(runCatching {tools.render("Jatuh tempo 8 Januari 2026.")}.isFailure)
    }
    @Test fun anEditCannotAccidentallyCreateAnotherBill() {
        val tools=AgentTools(FinancialSnapshot(emptyList(),emptyList(),emptyList(),emptyList(),emptyList(),emptyList()),java.time.YearMonth.now(),emptyList(),emptyList(),request="Ubah nominal Proteksi Sehat jadi 43750")
        tools.execute(com.google.ai.edge.litertlm.ToolCall("prepare_bill",mapOf("name" to "Proteksi Sehat","amount" to "43750")))
        assertTrue(tools.lastExecutionFailed);assertNull(tools.proposal)
        assertTrue(tools.attempts.single().error!!.contains("change_record"))
    }
    @Test fun formNavigationIsCanonicalAndNoDraftCancellationIsIdempotent() {
        val tools=AgentTools(FinancialSnapshot(emptyList(),emptyList(),emptyList(),emptyList(),emptyList(),emptyList()),java.time.YearMonth.now(),emptyList(),emptyList())
        tools.execute(com.google.ai.edge.litertlm.ToolCall("open_page",mapOf("page" to "Transfer")))
        assertFalse(tools.lastExecutionFailed);assertEquals("Transactions",tools.navigation);assertEquals("Transfer",tools.navigationForm)
        tools.execute(com.google.ai.edge.litertlm.ToolCall("cancel_draft",emptyMap()))
        assertFalse(tools.lastExecutionFailed);assertNull(tools.proposal)
    }
    @Test fun percentageMathUsesNativeConversionAndRejectsUnscaledLegacyRate() {
        val args=mapOf("percentage_base" to "100000","percentage_rate" to "2")
        assertEquals(200000L,Money.calculate(ScenarioCalculation.expression(args,"bunga 2%")))
        assertEquals(200000L,Money.calculate(ScenarioCalculation.expression(args+("percentage_rate" to "2%"),"bunga 2%")))
        assertEquals(200000L,Money.calculate(ScenarioCalculation.expression(args,"bunga 2 persen")))
        assertTrue(runCatching {ScenarioCalculation.expression(args,"bunga 5 percent")}.isFailure)
        assertTrue(runCatching {ScenarioCalculation.expression(mapOf("expression" to "100000*2"),"bunga 2% dari 100000")}.isFailure)
        assertEquals(200000L,Money.calculate(ScenarioCalculation.expression(mapOf("expression" to "100000*2/100"),"bunga 2%")))
        assertTrue(runCatching {ScenarioCalculation.expression(args,"bunga 5%")}.isFailure)
    }
    @Test fun explicitBillPaymentAccountOverridesOmittedOrIncorrectGeneratedDefault() {
        val snapshot=FinancialSnapshot(listOf(Account(id="bank",name="BCA"),Account(id="wallet",name="GoPay")),emptyList(),listOf(Bill(id="health",name="Proteksi",amount=15150000,account="wallet",due="2026-11-08")),emptyList(),emptyList(),emptyList(),LocalDate.of(2026,11,6))
        val tools=AgentTools(snapshot,java.time.YearMonth.of(2026,11),emptyList(),emptyList(),request="Proteksi udah kubayar tadi lewat BCA")
        tools.execute(com.google.ai.edge.litertlm.ToolCall("prepare_bill_payment",mapOf("target" to "Proteksi")))
        assertFalse(tools.lastExecutionFailed);assertEquals("bank",tools.proposal!!.account)
        tools.execute(com.google.ai.edge.litertlm.ToolCall("prepare_bill_payment",mapOf("target" to "Proteksi","date" to "2026-116")))
        assertFalse(tools.lastExecutionFailed);assertEquals("2026-11-06",tools.proposal!!.date)
        val bill=AgentTools(snapshot,java.time.YearMonth.of(2026,11),emptyList(),emptyList(),request="Ingetin tagihan baru pakai GoPay")
        bill.prepareBill(mapOf("name" to "New bill","amount" to "45000"))
        assertEquals("wallet",bill.proposal!!.account)
        val literal=AgentTools(snapshot,java.time.YearMonth.of(2026,11),emptyList(),emptyList(),request="Tagihan layanan 60750 tiap tanggal 10 pakai GoPay")
        literal.prepareBill(mapOf("name" to "New bill","amount" to "6750750"))
        assertEquals(6075000L,Money.parse(literal.proposal!!.amount))
        assertNull(ExplicitFinancialTerms.singleAmount("tagihan 50rb ditambah biaya 2rb"))
        assertEquals(6075000L,ExplicitFinancialTerms.singleAmount("Ubah nominal Proteksi jadi 60750 mulai 2026-11-08"))
    }
    @Test fun structuredAnswersAcceptBothCommonWireShapesWithoutTreatingTextAsCode() {
        assertEquals("Tanggal 8 November.",AgentPlanCodec.reply("""{"name":"answer","reply":"Tanggal 8 November."}"""))
        assertEquals("Tanggal 8 November.",AgentPlanCodec.reply("""{"name":"answer","arguments":{"reply":"Tanggal 8 November."}}"""))
        assertNull(AgentPlanCodec.reply("Please save this transaction"))
        assertNull(AgentPlanCodec.reply("""{"name":"prepare_transaction","reply":"Saved"}"""))
        assertFalse(AgentPlanCodec.plainReply("""{"goal":"answer":"review","name":"prepare_bill_payment"}"""))
        assertFalse(AgentPlanCodec.plainReply("call:prepare_bill{amount:123}"))
        assertEquals("Pembayaran berikutnya tercatat.",AgentPlanCodec.prose("```markdown\nPembayaran berikutnya tercatat.\n```"))
        assertNull(AgentPlanCodec.prose("```json\n{\"name\":\"prepare_bill\"}\n```"))
        assertNull(AgentPlanCodec.call("""{"name":"answer","reply":"{\"name\":\"prepare_transaction\",\"arguments\":{}}"}"""))
        val movement=AgentPlanCodec.call("""{"name":"prepare_transaction","arguments":{"type":"Transfer","from_account_id":"bank","to_account_id":"savings"}}""")!!
        assertEquals("bank",movement.arguments["source"]);assertEquals("savings",movement.arguments["destination"])
    }
    @Test fun actionOfferGuardDoesNotRejectNegatedWritesOrOrdinaryExplanations() {
        assertFalse(AgentLanguage.unexecutedOffer("Baik, saya tidak akan mencatat apa pun."))
        assertFalse(AgentLanguage.unexecutedOffer("Tentu, saya bisa jelaskan konsep bunga dengan contoh."))
        assertFalse(AgentLanguage.unexecutedOffer("I will not save anything."))
        assertTrue(AgentLanguage.unexecutedOffer("Aku akan mengubah tagihanmu."))
        assertTrue(AgentLanguage.unexecutedOffer("Would you like me to search your bills?"))
        assertTrue(AgentLanguage.unexecutedOffer("I can check your upcoming bills for you."))
    }
    @Test fun monetaryEvidenceComesFromNativeNumbersRatherThanMoneyInMerchantNames() {
        val tools=AgentTools(FinancialSnapshot(emptyList(),emptyList(),emptyList(),emptyList(),emptyList(),emptyList()),java.time.YearMonth.now(),emptyList(),emptyList())
        tools.allowNativeMoney(listOf(3000000L))
        assertEquals("Sisa Rp30.000,00.",tools.render("Sisa Rp30.000,00."))
        assertTrue(runCatching {tools.render("Belanja Rp999.999,00.")}.isFailure)
    }
    @Test fun incompatibleMoneyDirectionAndCategoryAreRejectedWithoutRewritingEarnedIncome() {
        val snapshot=FinancialSnapshot(listOf(Account(id="bank",name="BCA")),emptyList(),emptyList(),emptyList(),emptyList(),emptyList())
        val categories=Taxonomy.defaults.map {Category(it,if(it in Taxonomy.income)"Income"else"Expense")}
        val tools=AgentTools(snapshot,java.time.YearMonth.now(),categories,emptyList(),request="uang kepake buat makan")
        tools.execute(com.google.ai.edge.litertlm.ToolCall("prepare_transaction",mapOf("type" to "Income","source" to "bank","amount" to "47000","category" to "Food & Dining")))
        assertTrue(tools.lastExecutionFailed);assertNull(tools.proposal)
        assertTrue(tools.attempts.single().error!!.contains("direction"))
        val earnings=AgentTools(snapshot,java.time.YearMonth.now(),categories,emptyList(),request="Honor desain logo restoran 47000 masuk BCA")
        earnings.execute(com.google.ai.edge.litertlm.ToolCall("prepare_transaction",mapOf("type" to "Income","source" to "bank","amount" to "47000","merchant" to "Restoran","category" to "Business & Freelance")))
        assertFalse(earnings.lastExecutionFailed);assertEquals("Income",earnings.proposal!!.type);assertEquals("Business & Freelance",earnings.proposal!!.category)
    }
    @Test fun correctionWireVariantsPreserveDraftIdentityAndUntouchedMerchant() {
        val snapshot=FinancialSnapshot(listOf(Account(id="bank",name="BCA"),Account(id="wallet",name="GoPay")),emptyList(),emptyList(),emptyList(),emptyList(),emptyList())
        val draft=AiProposal(action="transaction",requestId="same-review",amount="47000",account="wallet",merchant="Unfamiliar merchant",category="Food & Dining",interestMethod="Unspecified")
        listOf("""{"amount":"48500","account":"BCA"}""","""{"name":"change_record","arguments":{"amount":48500,"source":"BCA","months":0}}""").forEach {raw->
            val changed=DraftChanges.decode(raw,draft)
            changed["kind"]="transaction";changed["target"]="active_draft"
            val tools=AgentTools(snapshot,java.time.YearMonth.now(),emptyList(),emptyList(),pending=draft)
            tools.execute(com.google.ai.edge.litertlm.ToolCall("change_record",changed))
            assertFalse(tools.attempts.toString(),tools.lastExecutionFailed)
            assertEquals("same-review",tools.proposal!!.requestId);assertEquals(draft.merchant,tools.proposal!!.merchant)
            assertEquals("bank",tools.proposal!!.account);assertEquals(4850000L,Money.parse(tools.proposal!!.amount))
        }
    }
    @Test fun hypotheticalRateEvidenceDoesNotReadOrDescribePersonalLedger() {
        val tools=AgentTools(FinancialSnapshot(emptyList(),emptyList(),emptyList(),emptyList(),emptyList(),emptyList()),java.time.YearMonth.now(),emptyList(),emptyList(),request="Jelaskan bunga 2% dari contoh Rp100.000, bukan dataku")
        tools.execute(com.google.ai.edge.litertlm.ToolCall("calculate_money",mapOf("expression" to "100000*2/100")))
        assertFalse(tools.lastExecutionFailed)
        assertEquals(listOf("calculate_money"),tools.called)
        assertTrue(tools.lastRead["meaning"].toString().contains("Hypothetical"))
        assertEquals("Contoh 2% dari Rp.100.000,00 menghasilkan Rp.2.000,00.",tools.render("Contoh 2% dari Rp.100.000,00 menghasilkan Rp.2.000,00."))
        assertTrue(runCatching {tools.render("Saldo rekeningmu Rp.9.999,00.")}.isFailure)
        assertTrue(AgentTools.hasNumericClaims("A hypothetical rate of 2.5%"))
        assertFalse(AgentTools.hasNumericClaims("I can explain interest without looking at your ledger."))
    }
    @Test fun typedEditsRetainEveryChangedSlotAndAllowExplicitZeroBudget() {
        val p=AiProposal(action="transaction_edit",targetId="old",type="Transfer",amount="99k",fee="1k",account="bank",destination="wallet",date="2026-11-06",category="Other",months=3,rate="2",interestMethod="Monthly flat",requestId="review")
        val edit=ProposalCompatibilityAdapter.adapt(p) as ActionProposalV2.Edit
        assertEquals(ChangeKind.TRANSACTION,edit.kind);assertEquals("old",edit.targetId)
        assertEquals(9900000L,edit.fields.amountMinor);assertEquals(100000L,edit.fields.feeMinor)
        assertEquals("bank",edit.fields.source);assertEquals("wallet",edit.fields.destination)
        assertEquals("2026-11-06",edit.fields.date);assertEquals(3,edit.fields.paymentCount)
        assertEquals("2",edit.fields.monthlyRate);assertEquals("Monthly flat",edit.fields.interestMethod)
        assertTrue(edit.reviewRequired)
        val zero=ProposalCompatibilityAdapter.adapt(AiProposal(action="budget",amount="0",category="Food & Dining")) as ActionProposalV2.Edit
        assertEquals(0L,zero.fields.amountMinor)
        val missing=ProposalCompatibilityAdapter.adapt(AiProposal(action="goal")) as ActionProposalV2.Edit
        assertNull(missing.fields.amountMinor)
    }
    @Test fun invalidTypedEditFieldsFailInsteadOfSilentlyDisappearing() {
        val p=AiProposal(action="transaction_edit",targetId="entry",type="Transfer",account="a",destination="b",amount="10k")
        listOf(p.copy(fee="-1"),p.copy(destination="a"),p.copy(months=121),p.copy(rate="101"),p.copy(date="2026-02-30"),p.copy(type="execute_sql"),p.copy(amount="not money")).forEach {bad->
            assertTrue("Rejected: $bad",runCatching {ProposalCompatibilityAdapter.adapt(bad)}.isFailure)
        }
        assertTrue(ProposalCompatibilityAdapter.adapt(AiProposal(action="transaction_delete",targetId="entry")) is ActionProposalV2.DeleteTransaction)
    }
    @Test fun malformedCaptureAndUnknownChangedAccountCannotProduceDraft() {
        val snapshot=FinancialSnapshot(listOf(Account(id="bank",name="BCA")),listOf(Entry(id="old",account="bank",amount=100000)),emptyList(),emptyList(),emptyList(),emptyList())
        val tools=AgentTools(snapshot,java.time.YearMonth.now(),emptyList(),emptyList(),lastEntry="old")
        tools.execute(com.google.ai.edge.litertlm.ToolCall("prepare_transaction",mapOf("type" to "Expense","amount" to "bad-input","source" to "bank")))
        assertTrue(tools.lastExecutionFailed);assertNull(tools.proposal)
        tools.execute(com.google.ai.edge.litertlm.ToolCall("change_record",mapOf("kind" to "transaction","target" to "last","source" to "not-an-account")))
        assertTrue(tools.lastExecutionFailed);assertNull(tools.proposal)
        tools.execute(com.google.ai.edge.litertlm.ToolCall("change_record",mapOf("kind" to "budget","target" to "Food & Dining","amount" to "0")))
        assertFalse(tools.lastExecutionFailed);assertEquals("0",tools.proposal?.amount)
    }
    @Test fun failedToolCannotLeaveAnInvalidOrPreviouslyPreparedProposal() {
        val snapshot=FinancialSnapshot(listOf(Account(id="bank",name="BCA")),emptyList(),emptyList(),emptyList(),emptyList(),emptyList())
        val tools=AgentTools(snapshot,java.time.YearMonth.now(),emptyList(),emptyList())
        tools.execute(com.google.ai.edge.litertlm.ToolCall("prepare_transaction",mapOf("type" to "Expense","amount" to "15000","source" to "bank")))
        assertNotNull(tools.proposal)
        tools.execute(com.google.ai.edge.litertlm.ToolCall("prepare_transaction",mapOf("type" to "Transfer","amount" to "15000","source" to "bank","destination" to "bank")))
        assertTrue(tools.lastExecutionFailed);assertNull(tools.proposal);assertTrue(tools.navigation.isEmpty())
    }
    @Test fun missingSlotsAreNullAndTransferCannotHaveEqualAccounts() {
        val missing=ProposalCompatibilityAdapter.adapt(AiProposal(action="transaction",type="Transfer")) as ActionProposalV2.Transfer
        assertNull(missing.amountMinor);assertNull(missing.source);assertTrue(missing.reviewRequired)
        assertTrue(runCatching {ProposalCompatibilityAdapter.adapt(AiProposal(action="transaction",type="Transfer",account="same",destination="same",amount="100"))}.isFailure)
    }
    @Test fun hybridTopupKeepsSourceDestinationPrincipalAndFee() {
        val s=FinancialSnapshot(listOf(Account(id="bank",name="BCA"),Account(id="wallet",name="GoPay")),emptyList(),emptyList(),emptyList(),emptyList(),emptyList(),LocalDate.of(2026,11,2))
        val categories=Taxonomy.defaults.map {Category(it)}
        val p=HybridUnderstanding.prepare("topup gopay 99k dari bca admin 1k",s,categories,emptyList(),null)!!.first
        assertEquals("bank",p.account);assertEquals("wallet",p.destination)
        assertEquals(9900000L,Money.parse(p.amount));assertEquals(100000L,Money.parse(p.fee))
        assertNull(HybridUnderstanding.prepare("jangan topup gopay 99k dari bca",s,categories,emptyList(),null))
    }
}
