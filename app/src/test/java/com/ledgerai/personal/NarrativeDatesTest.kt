package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class NarrativeDatesTest {
    @Test fun twoPurchasesDoNotEstablishAHabit() {
        assertTrue(runCatching {NarrativeDates.validateSample("Kedai Pelangi adalah pengeluaran rutin dalam periode ini.",2)}.isFailure)
        NarrativeDates.validateSample("Kedai Pelangi muncul dua kali dalam catatan bulan ini.",2)
    }
    @Test fun contradictoryRelativeDateCannotSurvive() {
        val today=LocalDate.of(2026,11,2)
        assertEquals("jatuh tempo 2026-11-04",NarrativeDates.ground("jatuh tempo besok, 2026-11-04",today))
        assertEquals("due 2026-11-04",NarrativeDates.ground("due tomorrow, 2026-11-04",today))
        assertEquals("besok, 2026-11-03",NarrativeDates.ground("besok, 2026-11-03",today))
    }
}
