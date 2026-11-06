package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class TransferFeeTermsTest {
    @Test fun labelledLiteralFeesSurviveInflectionsQualifiersAndExplicitZero() {
        listOf("adminnya ternyata 500 aja","biaya administrasinya sebesar Rp500","transfer fee is 500","fee-nya: 500","ADMIN=500","admin sekarang 0.5k").forEach {text->assertEquals(text,50000L,ExplicitFinancialTerms.transferFee(text))}
        listOf("tanpa biaya admin","admin gratis","no transfer fee","fee waived","adminnya 0").forEach {text->assertEquals(text,0L,ExplicitFinancialTerms.transferFee(text))}
    }
    @Test fun ambiguousOrNegatedFeesRemainForSemanticResolution() {
        listOf("bukan admin 500, ternyata 1000","admin 500 plus transfer fee 500","admin gratis tapi adminnya 500","admin panel berisi 500 baris").forEach {text->assertNull(text,ExplicitFinancialTerms.transferFee(text))}
    }
    @Test fun feeOnlyFollowupChangesNoPrincipalOrAccountEvenWhenModelEchoesOldFee() {
        val bank=Account(id="bank",name="BCA");val wallet=Account(id="wallet",name="GoPay")
        val s=FinancialSnapshot(listOf(bank,wallet),emptyList(),emptyList(),emptyList(),emptyList(),emptyList())
        val p=AiProposal(action="transaction",requestId="same",type="Transfer",account=bank.id,destination=wallet.id,amount="42750",fee="1500")
        val tools=AgentTools(s,java.time.YearMonth.now(),emptyList(),emptyList(),pending=p,request="adminnya ternyata 500 aja, nilai kirimnya tetep")
        tools.execute(com.google.ai.edge.litertlm.ToolCall("change_record",mapOf("kind" to "transaction","target" to "active_draft","fee" to "0")))
        assertFalse(tools.lastExecutionFailed)
        assertEquals(50000L,Money.parse(tools.proposal!!.fee));assertEquals(p.amount,tools.proposal!!.amount)
        assertEquals(p.account,tools.proposal!!.account);assertEquals(p.destination,tools.proposal!!.destination);assertEquals(p.requestId,tools.proposal!!.requestId)
    }
}
