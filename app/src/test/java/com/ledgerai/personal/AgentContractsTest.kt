package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class AgentContractsTest {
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
