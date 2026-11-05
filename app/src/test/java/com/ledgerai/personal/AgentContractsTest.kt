package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class AgentContractsTest {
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
