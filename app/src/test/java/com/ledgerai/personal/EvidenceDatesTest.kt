package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class EvidenceDatesTest {
    @Test fun isoAndHumanDatesNormalizeButImpossibleOrCorruptedYearsAreNotAccepted() {
        listOf("2026-11-08","8 November 2026","November 8, 2026","8 Nov 2026").forEach {assertEquals(it,"2026-11-08",EvidenceDates.claims(it).single().iso)}
        assertNull(EvidenceDates.claims("02026-01-08").single().iso)
        assertNull(EvidenceDates.claims("2026-02-30").single().iso)
        assertTrue(AgentTools.hasNumericClaims("Proteksi jatuh tempo 2026-11-08"))
        assertFalse(AgentTools.hasNumericClaims("Contoh tanggal 2026-11-08","jelaskan 2026-11-08"))
    }
    @Test fun dueDateAnswerRequiresActualReadEvidenceAndRejectsChangedMonth() {
        val s=FinancialSnapshot(emptyList(),emptyList(),listOf(Bill(name="Proteksi",due="2026-11-08",amount=15000000)),emptyList(),emptyList(),emptyList(),LocalDate.of(2026,11,6))
        val tools=AgentTools(s,YearMonth.of(2026,11),emptyList(),emptyList())
        tools.read("bills","upcoming")
        assertEquals("Jatuh tempo 8 November 2026.",tools.render("Jatuh tempo 8 November 2026."))
        listOf("02026-01-08","2026-01-08","8 Januari 2026").forEach {assertTrue(it,runCatching {tools.render("Jatuh tempo $it.")}.isFailure)}
    }
    @Test fun monthlyAnchorAcceptsCommonIndonesianVariantsWithoutMatchingEveryTwoMonths() {
        assertEquals(10,ExplicitFinancialTerms.recurringDay("tiap tanggal 10"))
        assertEquals(10,ExplicitFinancialTerms.recurringDay("setiap tgl. 10"))
        assertNull(ExplicitFinancialTerms.recurringDay("setiap 2 bulan"))
    }
}
