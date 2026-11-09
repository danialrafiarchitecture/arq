package com.ledgerai.personal

import com.google.gson.Gson
import com.google.ai.edge.litertlm.ToolCall
import org.junit.Assert.*
import org.junit.Test
import java.time.YearMonth

class ReviewBindingTest {
    private val accounts=listOf(Account(id="bank",name="BCA"),Account(id="wallet",name="GoPay",type="E-wallet"),Account(id="credit",name="Card",type="Credit"))
    private val categories=Taxonomy.defaults.map {Category(it,if(it in Taxonomy.income)"Income"else"Expense")}
    private val plan=InstallmentPlan(id="plan",name="Laptop Ilustrasi",loanAccount="credit",sourceAccount="bank",principal=30000000,interest=600000,months=3,firstDue="2026-11-10",originEntry="original-purchase",interestMethod="Monthly reducing",monthlyRate="2")
    private val bill=Bill(id="bill",name="Proteksi Sehat",amount=15000000,account="bank",category="Health",due="2026-11-10",recurrence="Monthly",anchor=10)

    @Test fun merchantCorrectionPreservesIdentityAndUnmentionedMoneyAndAccounts() {
        val pending=AiProposal(action="transaction",requestId="same-draft",merchant="Kedai Lama",amount="52750",account="wallet",category="Food & Dining",date="2026-11-06")
        val snapshot=FinancialSnapshot(accounts,emptyList(),emptyList(),emptyList(),emptyList(),emptyList())
        val changes=DraftChanges.decode("""{"merchant":"Kedai Vantara"}""",pending).apply {put("kind","transaction");put("target","active_draft")}
        val tools=AgentTools(snapshot,YearMonth.of(2026,11),categories,emptyList(),pending=pending,request="Namanya Kedai Vantara, bukan Kedai Lama")
        tools.execute(ToolCall("change_record",changes))
        assertFalse(tools.lastExecutionFailed);assertEquals(pending.copy(merchant="Kedai Vantara"),tools.proposal)
        tools.execute(ToolCall("change_record",mapOf("kind" to "transaction","target" to "active_draft","merchant" to "Invented shop")))
        assertTrue(tools.lastExecutionFailed);assertNull(tools.proposal)
    }
    @Test fun explicitMethodOnlyChangeAndPaymentDateAccountReachUnpaidPlanReview() {
        val p=AiProposal(action="loan_edit",targetId=plan.id,account="wallet",date="2026-12-12",months=4,interestMethod="Total percentage",changedFields=listOf("source","date","months","interestMethod"))
        val changed=PlanReviewBinding.prepare(p,plan,accounts,emptyList()).plan
        assertEquals("wallet",changed.sourceAccount);assertEquals("2026-12-12",changed.firstDue)
        assertEquals("Total percentage",changed.interestMethod);assertEquals(plan.monthlyRate,changed.monthlyRate);assertEquals(4,changed.months)
        PlanReviewBinding.requireSameIdentity(plan,changed)
        assertEquals(plan.originEntry,changed.originEntry);assertEquals(plan.principal,changed.principal)
        val legacy=PlanReviewBinding.prepare(p.copy(changedFields=null,interestMethod="Monthly flat"),plan,accounts,emptyList()).plan
        assertEquals("Legacy default method must not reset a rate-less edit",plan.interestMethod,legacy.interestMethod)
    }
    @Test fun nativeInterestEvidenceAddsItsSuppliedSlotAndPlanNameNeverBecomesAnId() {
        val snapshot=FinancialSnapshot(accounts,emptyList(),emptyList(),emptyList(),emptyList(),listOf(plan))
        val tools=AgentTools(snapshot,YearMonth.of(2026,11),categories,emptyList(),request="Ubah bunga cicilan Laptop Ilustrasi jadi 2% flat bulanan")
        tools.execute(ToolCall("change_record",mapOf("kind" to "loan","target" to plan.id,"rate" to "2")))
        assertFalse(tools.lastExecutionFailed)
        val p=requireNotNull(tools.proposal)
        assertEquals(plan.name,p.merchant);assertTrue(p.changedFields!!.contains("interestMethod"))
        assertEquals("Monthly flat",PlanReviewBinding.prepare(p,plan,accounts,emptyList()).plan.interestMethod)
        val fields=(ProposalCompatibilityAdapter.adapt(p) as ActionProposalV2.Edit).fields
        assertNull(fields.amountMinor);assertNull(fields.merchant);assertEquals("Monthly flat",fields.interestMethod)
    }
    @Test fun paidHistoryKeepsItsFirstDueCountAndPrincipalWhileUnpaidDateCanChange() {
        val paid=bill.copy(id="paid",installmentId=plan.id,status="Paid")
        val active=bill.copy(id="active",installmentId=plan.id,due="2026-12-10")
        val p=AiProposal(action="loan_edit",targetId=plan.id,date="2026-12-15",account="wallet",changedFields=listOf("source","date"))
        val review=PlanReviewBinding.prepare(p,plan,accounts,listOf(paid,active))
        assertTrue(review.retainAmounts)
        assertEquals(plan.firstDue,review.plan.firstDue);assertEquals(plan.months,review.plan.months);assertEquals("2026-12-15",review.firstUnpaidDue)
        assertThrows(IllegalArgumentException::class.java){PlanReviewBinding.prepare(p.copy(months=2),plan,accounts,listOf(paid,active))}
        assertThrows(IllegalArgumentException::class.java){PlanReviewBinding.prepare(p.copy(amount="400000"),plan,accounts,listOf(paid,active))}
        assertThrows(IllegalArgumentException::class.java){PlanReviewBinding.prepare(p.copy(account="credit"),plan,accounts,listOf(paid,active))}
        assertThrows(IllegalArgumentException::class.java){PlanReviewBinding.requireSameIdentity(plan,plan.copy(principal=40000000))}
        assertEquals("Paid",paid.status)
    }
    @Test fun accountDateOnlyReviewPreservesAmountsAndRecalculationKeepsExistingFees() {
        val rows=listOf(bill.copy(id="one",principalAmount=10000000,interestAmount=200000,feeAmount=50000),bill.copy(id="two",due="2026-12-10",principalAmount=10000000,interestAmount=200000,feeAmount=75000))
        val retained=PlanScheduleReview.retain(rows,java.time.LocalDate.parse("2026-11-15"))
        assertEquals("2026-11-15",retained.first().due.toString());assertEquals("2026-12-10",retained.last().due.toString())
        assertEquals(rows.map {it.principalAmount},retained.map {it.principal});assertEquals(rows.map {it.interestAmount},retained.map {it.interest});assertEquals(rows.map {it.feeAmount},retained.map {it.fee})
        val changed=PlanScheduleReview.calculate(20000000,3,java.time.LocalDate.parse("2026-11-15"),"Fixed interest","0",400000,rows)
        assertEquals(125000L,changed.sumOf {it.fee});assertEquals(20000000L,changed.sumOf {it.principal})
    }
    @Test fun bankOnlyBillEditRetainsTheActualOccurrencePriceAndCategory() {
        val p=AiProposal(action="bill_edit",targetId=bill.id,account="wallet",changedFields=listOf("source"))
        val edit=BillReviewBinding.prepare(p,bill,accounts,categories)
        assertNull(edit.amount);assertNull(edit.category);assertNull(edit.due)
        val occurrence=bill.copy(id="future",amount=19000000,due="2026-12-10")
        val changed=BillReviewBinding.apply(occurrence,edit)
        assertEquals("wallet",changed.account);assertEquals(occurrence.amount,changed.amount);assertEquals(occurrence.category,changed.category)
    }
    @Test fun dueDateAndPriceEffectiveDateRemainDifferentEvenOnTheSameDay() {
        val p=AiProposal(action="bill_edit",targetId=bill.id,amount="175000",date="2026-12-08",effectiveFrom="2026-12-08",changedFields=listOf("amount","date","effectiveFrom"))
        val edit=BillReviewBinding.prepare(p,bill,accounts,categories)
        assertEquals("2026-12-08",edit.due);assertEquals("2026-12-08",edit.effectiveFrom)
        val changed=BillReviewBinding.apply(bill,edit);assertEquals(8,changed.anchor);assertEquals(17500000L,changed.amount)
        val legacy=BillReviewBinding.prepare(p.copy(changedFields=null),bill,accounts,categories)
        assertNull(legacy.due);assertEquals(listOf(17500000L,"2026-12-08"),legacy.payload())
    }
    @Test fun directBillOverridesStillCannotChangePaidOrLinkedRowsOrCreateNegativeAmounts() {
        val edit=BillReviewBinding.Edit(17500000,null,null,null,bill.due)
        assertThrows(IllegalArgumentException::class.java){BillReviewBinding.apply(bill.copy(status="Paid"),edit)}
        assertThrows(IllegalArgumentException::class.java){BillReviewBinding.apply(bill.copy(installmentId=plan.id),edit)}
        assertThrows(IllegalArgumentException::class.java){BillReviewBinding.apply(bill,edit.copy(amount=-1))}
        assertEquals(15000000L,bill.amount)
    }
    @Test fun oldSerializedProposalHasNoMaskAndNewTypedEditContainsOnlyRequestedFields() {
        val stored=Gson().toJsonTree(AiProposal(action="bill_edit",amount="175000",targetId="bill",merchant="Proteksi Sehat",requestId="old")).asJsonObject.also {it.remove("changedFields")}
        val old=Gson().fromJson(stored,AiProposal::class.java)
        assertNull(old.changedFields);assertEquals(17500000L,(ProposalCompatibilityAdapter.adapt(old) as ActionProposalV2.Edit).fields.amountMinor)
        val masked=old.copy(account="wallet",changedFields=listOf("source"))
        assertEquals(masked,Gson().fromJson(Gson().toJson(masked),AiProposal::class.java))
        val fields=(ProposalCompatibilityAdapter.adapt(masked) as ActionProposalV2.Edit).fields
        assertEquals("wallet",fields.source);assertNull(fields.amountMinor);assertNull(fields.merchant);assertNull(fields.feeMinor);assertNull(fields.interestMethod)
    }
    @Test fun savedBillFollowupPreservesPriorPriceAndEffectiveDateButSupersedesReviewId() {
        val pending=AiProposal(action="bill_edit",targetId=bill.id,requestId="old-review",merchant=bill.name,amount="190000",effectiveFrom="2026-12-01",changedFields=listOf("amount","effectiveFrom"))
        val snapshot=FinancialSnapshot(accounts,emptyList(),listOf(bill),emptyList(),emptyList(),emptyList())
        val tools=AgentTools(snapshot,YearMonth.of(2026,11),categories,emptyList(),pending=pending,request="Bayarnya lewat GoPay aja, harga tetap")
        tools.execute(ToolCall("change_record",mapOf("kind" to "bill","target" to "active_draft","source" to "wallet")))
        assertFalse(tools.lastExecutionFailed)
        val next=requireNotNull(tools.proposal)
        assertEquals("bill_edit",next.action);assertEquals(bill.id,next.targetId);assertNotEquals(pending.requestId,next.requestId)
        assertEquals("190000",next.amount);assertEquals("2026-12-01",next.effectiveFrom);assertEquals("wallet",next.account)
        assertEquals(setOf("amount","effectiveFrom","source"),next.changedFields!!.toSet())
        assertEquals("",next.date)
    }
    @Test fun savedTransactionFollowupKeepsCorrectedMerchantWithoutRequiringItAgain() {
        val entry=Entry(id="saved",account="bank",amount=4400000,merchant="Old shop")
        val pending=AiProposal(action="transaction_edit",targetId=entry.id,requestId="old-edit",merchant="Kedai Vantara",amount="52750",changedFields=listOf("merchant","amount"))
        val snapshot=FinancialSnapshot(accounts,listOf(entry),emptyList(),emptyList(),emptyList(),emptyList())
        val tools=AgentTools(snapshot,YearMonth.of(2026,11),categories,emptyList(),pending=pending,request="Rekeningnya GoPay aja")
        tools.execute(ToolCall("change_record",mapOf("kind" to "transaction","target" to "active_draft","source" to "wallet")))
        assertFalse(tools.lastExecutionFailed)
        val next=requireNotNull(tools.proposal)
        assertEquals("transaction_edit",next.action);assertEquals(entry.id,next.targetId);assertNotEquals(pending.requestId,next.requestId)
        assertEquals("Kedai Vantara",next.merchant);assertEquals("52750",next.amount);assertEquals("wallet",next.account)
    }
    @Test fun pendingSelectionNeverResurrectsAnOlderCaptureBehindNewerOrCommittedTask() {
        val capture=AiProposal(action="transaction",requestId="old-capture",amount="25000")
        val edit=AiProposal(action="bill_edit",requestId="latest-edit",targetId=bill.id,amount="175000")
        val messages=listOf(AiChatMessage("arq.","",proposal=capture),AiChatMessage("arq.","",proposal=edit))
        assertEquals(edit,DraftChanges.pending(messages,emptySet(),emptyList()))
        assertNull(DraftChanges.pending(messages,setOf(edit.requestId),emptyList()))
        assertNull(DraftChanges.pending(messages+AiChatMessage("arq.","",proposal=AiProposal(action="bill_new",requestId="new-bill")),emptySet(),emptyList()))
    }
    @Test fun repeatedEffectiveDateCannotBecomeAnUnrequestedDueChange() {
        val pending=AiProposal(action="bill_edit",targetId=bill.id,amount="190000",effectiveFrom="2026-12-01",changedFields=listOf("amount","effectiveFrom"))
        val raw="""{"source":"bank","date":"2026-12-01"}"""
        assertFalse(DraftChanges.decode(raw,pending,"Bayar lewat BCA aja, harga dan mulai berlakunya tetap").containsKey("date"))
        assertEquals("2026-12-01",DraftChanges.decode(raw,pending,"Jatuh tempo pindah ke 2026-12-01")["date"])
    }
    @Test fun knownCategorySmartDefaultIsNotAnExplicitPriceEdit() {
        val snapshot=FinancialSnapshot(accounts,emptyList(),listOf(bill.copy(category="Home & Utilities")),emptyList(),emptyList(),emptyList())
        val tools=AgentTools(snapshot,YearMonth.of(2026,11),categories,emptyList(),request="Harga Proteksi Sehat jadi 190000 mulai 2026-12-01")
        tools.execute(ToolCall("change_record",mapOf("kind" to "bill","target" to bill.id,"amount" to "190000","effectiveFrom" to "2026-12-01","category" to "Health")))
        assertFalse(tools.lastExecutionFailed);assertEquals("",tools.proposal!!.category);assertFalse(tools.proposal!!.changedFields!!.contains("category"))
    }
    @Test fun existingLoanCannotBecomeANewBillWithInventedZeroPrincipal() {
        val snapshot=FinancialSnapshot(accounts,emptyList(),emptyList(),emptyList(),emptyList(),listOf(plan))
        val tools=AgentTools(snapshot,YearMonth.of(2026,11),categories,emptyList(),request="Cicilan Laptop Ilustrasi bayarnya lewat GoPay aja, tanggal berikutnya 2026-12-15")
        tools.execute(ToolCall("prepare_bill",mapOf("name" to "Cicilan Laptop Ilustrasi","amount" to "0","source" to "wallet","date" to "2026-12-15")))
        assertTrue(tools.lastExecutionFailed);assertNull(tools.proposal);assertTrue(tools.attempts.last().error!!.contains("existing loan plan"))
    }
    @Test fun explicitLoanPaymentAccountIsRetainedWhenModelOmitsIt() {
        val snapshot=FinancialSnapshot(accounts,emptyList(),emptyList(),emptyList(),emptyList(),listOf(plan))
        val tools=AgentTools(snapshot,YearMonth.of(2026,11),categories,emptyList(),request="Cicilan Laptop Ilustrasi bayarnya pakai GoPay; berikutnya pindah ke 2026-12-15")
        tools.execute(ToolCall("change_record",mapOf("kind" to "loan","target" to plan.id,"date" to "2026")))
        assertFalse(tools.lastExecutionFailed)
        assertEquals("wallet",tools.proposal!!.account);assertEquals("2026-12-15",tools.proposal!!.date)
        assertTrue(tools.proposal!!.changedFields!!.contains("source"))
    }
    @Test fun preservingOtherTermsDoesNotNegateAnExplicitPaymentAccount() {
        val snapshot=FinancialSnapshot(accounts,emptyList(),emptyList(),emptyList(),emptyList(),listOf(plan))
        val text="Cicilan Laptop Ilustrasi bayarnya GoPay ya. Geser ke 2026-12-15; nominal jangan diutak-atik."
        val tools=AgentTools(snapshot,YearMonth.of(2026,11),categories,emptyList(),request=text)
        tools.execute(ToolCall("change_record",mapOf("kind" to "loan","target" to plan.id,"source" to "bank")))
        assertFalse(tools.lastExecutionFailed);assertEquals("wallet",tools.proposal!!.account);assertEquals("2026-12-15",tools.proposal!!.date)
        val negative=AgentTools(snapshot,YearMonth.of(2026,11),categories,emptyList(),request="Jangan pakai GoPay")
        assertNull(negative.explicitLoanPaymentAccount())
    }
    @Test fun accountHandleEchoIsNotAChangedFieldAndPriceDateCannotMoveUnchangedDue() {
        val pending=AiProposal(action="bill_edit",targetId=bill.id,account="bank")
        val ref=AgentReferences.token("a","bank")
        assertTrue(DraftChanges.decode("""{"source":"$ref"}""",pending,"Harga tetap"){if(it==ref)"bank"else null}.isEmpty())
        val snapshot=FinancialSnapshot(accounts,emptyList(),listOf(bill),emptyList(),emptyList(),emptyList())
        val tools=AgentTools(snapshot,YearMonth.of(2026,11),categories,emptyList(),request="Harga Proteksi Sehat jadi 22750 mulai 2026-12-01, jatuh temponya tetap")
        tools.execute(ToolCall("change_record",mapOf("kind" to "bill","target" to bill.id,"amount" to "227","date" to "20202111","effectiveFrom" to "20202111")))
        assertFalse(tools.lastExecutionFailed);assertEquals("2026-12-01",tools.proposal!!.effectiveFrom);assertEquals("",tools.proposal!!.date);assertEquals(2275000L,Money.parse(tools.proposal!!.amount))
    }
}
