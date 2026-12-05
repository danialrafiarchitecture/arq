package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class AndroidCalendarSyncTest {
    @Test fun buildsPrivacySafeGenericAndDetailedPayloadsWithStableTags() {
        val today = LocalDate.of(2026, 11, 10)
        val bills = listOf(
            Bill(id = "b1", name = "Internet Biznet", amount = 35_000_000L, due = "2026-11-20", recurrence = "Once", status = "Active"),
            Bill(id = "b2", name = "Paid Bill", amount = 10_000_000L, due = "2026-11-15", recurrence = "Once", status = "Paid")
        )
        val privatePayloads = AndroidCalendarSync.buildEventPayloads(bills, showDetails = false, language = "id", today = today)
        assertEquals(1, privatePayloads.size)
        val p = privatePayloads.single()
        assertEquals("Tagihan jatuh tempo · arq.", p.title)
        assertFalse(p.title.contains("Biznet"))
        assertFalse(p.title.contains("350"))
        assertTrue(p.description.contains("[arq-bill:b1:2026-11-20]"))

        val detailedPayloads = AndroidCalendarSync.buildEventPayloads(bills, showDetails = true, language = "id", today = today)
        assertEquals(1, detailedPayloads.size)
        assertTrue(detailedPayloads.single().title.contains("Internet Biznet"))
        assertTrue(detailedPayloads.single().title.contains("Rp.350.000"))
    }
}
