package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test
import java.time.YearMonth
import java.util.UUID

class AgentReferencesTest {
    @Test fun stableHandlesRoundTripWithoutChangingFinancialIdsAndRejectUnknownReferences() {
        val bank=Account(id=UUID.nameUUIDFromBytes("qa-bank".toByteArray()).toString(),name="BCA")
        val bill=Bill(id=UUID.nameUUIDFromBytes("qa-bill".toByteArray()).toString(),name="Proteksi",amount=15000000,account=bank.id)
        val snapshot=FinancialSnapshot(listOf(bank),emptyList(),listOf(bill),emptyList(),emptyList(),emptyList())
        val tools=AgentTools(snapshot,YearMonth.now(),emptyList(),emptyList())
        val record=(tools.read("bills")["records"] as List<*>).single() as Map<*,*>
        val ref=record["id"].toString()
        assertTrue(ref.length<bill.id.length);assertEquals(ref,AgentReferences.token("b",bill.id))
        tools.execute(com.google.ai.edge.litertlm.ToolCall("prepare_bill_payment",mapOf("target" to ref,"source" to tools.accountReference(bank.id))))
        assertFalse(tools.lastExecutionFailed);assertEquals(bill.id,tools.proposal!!.targetId);assertEquals(bank.id,tools.proposal!!.account)
        tools.execute(com.google.ai.edge.litertlm.ToolCall("change_record",mapOf("kind" to "goal","target" to "g_000000000000","amount" to "100000")))
        assertTrue(tools.lastExecutionFailed);assertNull(tools.proposal)
    }
}
