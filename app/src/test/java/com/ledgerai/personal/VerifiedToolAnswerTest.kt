package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class VerifiedToolAnswerTest {
    @Test fun factualFallbackUsesOriginalNativeNameAndDueDate() {
        val s=FinancialSnapshot(emptyList(),emptyList(),listOf(Bill(name="Klinik Pinus",amount=17625000,due="2026-11-08")),emptyList(),emptyList(),emptyList(),LocalDate.of(2026,11,6))
        val tools=AgentTools(s,YearMonth.of(2026,11),emptyList(),emptyList())
        val facts=tools.read("bills","upcoming")
        val text=VerifiedToolAnswer.render(facts,"id")!!
        assertTrue(text.contains("Klinik Pinus"));assertTrue(text.contains("2026-11-08"));assertTrue(text.contains("Rp.176.250,00"))
        assertEquals(text,tools.render(text))
        listOf("202-111-08","206-118.08","02026-11-08","2026-99-99").forEach {date->assertTrue(date,runCatching {tools.render("Jatuh tempo $date.")}.isFailure)}
        assertEquals("Due 08/11/2026.",tools.render("Due 08/11/2026."))
        assertFalse(EvidenceDates.claims("Rp.100.500.000,00").isNotEmpty())
    }
    @Test fun hypotheticalResultStaysLabelledAndUnknownDomainsDoNotGuessAnAnswer() {
        val result=VerifiedToolAnswer.render(mapOf("expression" to "100000*2/100","result" to "Rp.2.000,00"),"en")!!
        assertTrue(result.contains("Scenario"));assertTrue(result.contains("Rp.2.000,00"))
        assertNull(VerifiedToolAnswer.render(mapOf("scope" to "unregistered"),"id"))
    }
}
