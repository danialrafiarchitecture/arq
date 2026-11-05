package com.ledgerai.personal

import com.google.ai.edge.litertlm.ToolCall
import org.junit.Assert.*
import org.junit.Test

class SkillRegistryTest {
    @Test fun closedRegistryNeverOffersUnreviewedWriteOrArbitraryExecution() {
        assertTrue(SkillKind.entries.none {it.mutatesLedger})
        assertEquals(SkillKind.PREPARE_BILL_PAYMENT,SkillRegistry.decode(ToolCall("prepare_bill_payment",mapOf("target" to "existing"))).kind)
        assertTrue(runCatching {SkillRegistry.decode(ToolCall("exec",mapOf("code" to "anything")))}.isFailure)
        assertTrue(runCatching {SkillRegistry.decode(ToolCall("prepare_transaction",mapOf("amount" to mapOf("nested" to "bad"))))}.isFailure)
    }
    @Test fun staleOrSupersededDraftCannotIssueCurrentConfirmation() {
        val p=AiProposal(action="transaction",type="Expense",amount="12500",requestId="draft")
        val e=Entry(id="draft",amount=1250000)
        val review=ReviewedWrite.confirm("draft",e,null,0,false,"session",p)
        val row=StoredActionDraft("session|draft","session",1,com.google.gson.Gson().toJson(p),"pending")
        review.verifyDraft(row)
        assertTrue(runCatching {review.verifyDraft(row.copy(status="superseded"))}.isFailure)
        assertTrue(runCatching {review.verifyDraft(row.copy(payload=com.google.gson.Gson().toJson(p.copy(amount="15000"))))}.isFailure)
        assertTrue(runCatching {review.verifyDraft(null)}.isFailure)
    }
}
