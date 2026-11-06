package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class ModelArgumentEnvelopeTest {
    @Test fun completeBareModelContractsUseTheSameValidatedSkills() {
        val transfer=AgentPlanCodec.call("""{"transaction_type":"Transfer","amount":"110000","from_account_id":"BCA","to_account_id":"GoPay","admin_fee":"2500"}""")!!
        assertEquals("prepare_transaction",transfer.name)
        assertEquals("BCA",transfer.arguments["source"])
        assertEquals("GoPay",transfer.arguments["destination"])
        val correction=AgentPlanCodec.call("""{"kind":"transaction","target":"active_draft","fee":"500"}""")!!
        assertEquals("change_record",correction.name)
        assertEquals("500",correction.arguments["fee"])
        val payment=AgentPlanCodec.call("""{"name":"prepare_bill_payment","arguments":{"bill_id":"Existing bill","account_id":"BCA"}}""")!!
        assertEquals("Existing bill",payment.arguments["target"]);assertEquals("BCA",payment.arguments["source"])
    }

    @Test fun incompleteUnknownAndQuotedActionsNeverBecomeExecution() {
        assertNull(AgentPlanCodec.call("""{"type":"Transfer","amount":"110000"}"""))
        assertNull(AgentPlanCodec.call("""{"kind":"arbitrary_code","target":"active_draft"}"""))
        assertNull(AgentPlanCodec.call("Example only: {\"kind\":\"transaction\",\"target\":\"active_draft\",\"fee\":\"500\"}"))
        assertEquals("unknown",AgentPlanCodec.call("""{"name":"unknown","type":"Transfer","amount":"110000","source":"BCA"}""")!!.name)
        assertNull(AgentPlanCodec.call("""{"name":"answer","reply":"Example only","kind":"transaction","target":"active_draft","fee":"500"}"""))
    }
}
