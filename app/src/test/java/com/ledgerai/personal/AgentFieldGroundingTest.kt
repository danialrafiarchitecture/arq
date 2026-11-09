package com.ledgerai.personal

import com.google.ai.edge.litertlm.ToolCall
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class AgentFieldGroundingTest {
    private val snapshot=FinancialSnapshot(listOf(Account(id="bank",name="BCA"),Account(id="wallet",name="GoPay")),emptyList(),emptyList(),emptyList(),emptyList(),emptyList(),LocalDate.of(2026,11,6))
    private val categories=Taxonomy.defaults.map {Category(it,if(it in Taxonomy.income)"Income"else"Expense")}
    private val pending=AiProposal(action="transaction",requestId="pending",account="wallet",amount="52750",merchant="Kedai Vantara",category="Food & Dining",date="2026-11-06")

    @Test fun inventedCategoryCannotEscapeCorrectionValidation() {
        val tools=AgentTools(snapshot,YearMonth.of(2026,11),categories,emptyList(),pending=pending,request="Nominalnya 54250 dan pakainya BCA, merchant tetap")
        tools.execute(ToolCall("change_record",mapOf("kind" to "transaction","target" to "active_draft","amount" to "54250","source" to "BCA","category" to "Food & Makan")))
        assertTrue(tools.lastExecutionFailed);assertNull(tools.proposal)
        assertEquals("Food & Dining",pending.category);assertTrue(snapshot.entries.isEmpty())
    }
    @Test fun legitimateCatalogCategoryChangeStillWorks() {
        val tools=AgentTools(snapshot,YearMonth.of(2026,11),categories,emptyList(),pending=pending,request="Ganti kategorinya jadi Health")
        tools.execute(ToolCall("change_record",mapOf("kind" to "transaction","target" to "active_draft","category" to "Health")))
        assertFalse(tools.lastExecutionFailed);assertEquals(pending.requestId,tools.proposal!!.requestId)
        assertEquals("Health",tools.proposal!!.category);assertEquals(pending.amount,tools.proposal!!.amount)
    }
    @Test fun priceClauseAndCurrencyAreNotPartOfAnUnfamiliarEnglishMerchant() {
        val text="Lunch at Dapur Vantara ZQHT cost IDR 52750, paid with GoPay. Please log it."
        for(modelMerchant in listOf("Dapur Vantara ZQHT","wrong example")) {
            val grounded=AgentLanguage.ground(pending.copy(merchant=modelMerchant),text,snapshot,emptyList())
            assertEquals("Dapur Vantara ZQHT",grounded.merchant)
        }
        assertEquals("Kedai Vantara ZQHT",CaptureFields.merchant("Bought at Kedai Vantara ZQHT cost IDR 52750, paid using GoPay."))
        assertEquals("Kedai Langit Pagi EHCI",CaptureFields.merchant("Tadi makan di Kedai Langit Pagi EHCI, habis 49750 rupiah pakai GoPay."))
        assertEquals("Kedai Vantara, Cabang B",CaptureFields.merchant("Bought at Kedai Vantara, Cabang B cost IDR 52750, paid using GoPay."))
    }
}
