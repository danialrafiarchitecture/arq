package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class DisplayMoneyTest {
    @Test fun alwaysDisplaysWholeRupiahRoundedHalfUpIncludingNegativeNarrativeAmounts() {
        val precise = 1234567L
        assertEquals("Rp.12.346", DisplayMoney.format(precise))
        assertEquals("Rp.12.345", DisplayMoney.format(1234549L))
        assertEquals("Sisa Rp.-12.346. Bunga 2% pada 2026-11-06.", DisplayMoney.prose("Sisa Rp.-12.345,67. Bunga 2% pada 2026-11-06."))
        assertEquals("Rp.12.346", DisplayMoney.prose("Rp12.345,67"))
        assertEquals("Rp.12.346", DisplayMoney.prose("rp 12.345,67"))
        assertEquals("Rp.12.345,67", Money.format(precise))
        assertEquals(precise, Money.parse("12.345,67"))
        assertEquals(1234600L, Money.parseRoundedRupiah("12.345,67"))
        assertEquals(1234500L, Money.parseRoundedRupiah("12.345,40"))
    }
}
