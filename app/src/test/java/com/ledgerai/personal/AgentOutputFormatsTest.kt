package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test
import java.time.YearMonth

class AgentOutputFormatsTest {
    private val tools=AgentTools(FinancialSnapshot(listOf(Account(id="bank",name="BCA"),Account(id="wallet",name="GoPay")),emptyList(),emptyList(),emptyList(),emptyList(),emptyList()),YearMonth.of(2026,11),listOf(Category("Food & Dining","Expense")),emptyList())
    @Suppress("UNCHECKED_CAST") private fun properties(schema:Map<String,Any>)=schema["properties"] as Map<String,Map<String,Any>>
    @Suppress("UNCHECKED_CAST") private fun alternatives(schema:Map<String,Any>)=schema["oneOf"] as List<Map<String,Any>>

    @Test fun plannerOnlyExposesRegisteredCallsAndPaymentCannotInventBillAmount() {
        val branches=alternatives(AgentOutputFormats.planner(tools,"review"))
        val allowed=SkillKind.entries.map {it.wireName}.toSet()+"answer"
        branches.forEach {branch->assertEquals(false,branch["additionalProperties"]);assertTrue((properties(branch).getValue("name")["enum"] as List<*>).single() in allowed)}
        val payment=branches.first {(properties(it).getValue("name")["enum"] as List<*>).single()=="prepare_bill_payment"}
        val args=properties(payment).getValue("arguments")
        assertTrue(properties(args).containsKey("target"));assertFalse(properties(args).containsKey("amount"))
        val capture=alternatives(AgentOutputFormats.planner(tools,"capture")).map {(properties(it).getValue("name")["enum"] as List<*>).single()}
        assertTrue("prepare_transaction" in capture);assertFalse("prepare_bill" in capture)
    }

    @Test fun captureConstrainsOwnedReferencesAndDatesWithoutChangingStoredIds() {
        val fields=properties(AgentOutputFormats.transaction(tools))
        val sources=fields.getValue("source")["enum"] as List<*>
        assertTrue("BCA" in sources);assertTrue("GoPay" in sources);assertTrue("" in sources)
        assertTrue(tools.accountReference("bank") in sources);assertFalse("fabricated-bank" in sources)
        val date=Regex(fields.getValue("date")["pattern"] as String)
        assertTrue(date.matches("2026-11-08"));assertTrue(date.matches(""));assertFalse(date.matches("2026-111-08"))
        assertEquals(listOf("bank","wallet"),tools.snapshot.accounts.map {it.id})
    }

    @Test fun correctionCannotRegenerateRequestIdentityOrSelectAnotherRecord() {
        val fields=properties(AgentOutputFormats.correction(tools))
        assertTrue(fields.containsKey("fee"));assertFalse(fields.containsKey("requestId"));assertFalse(fields.containsKey("target"))
        assertTrue(Regex(AgentOutputFormats.goalPattern).matches("revise"));assertFalse(Regex(AgentOutputFormats.goalPattern).matches("run_sql"))
    }
}
