package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class MoneyDisplayTest {
    @Test fun displayRoundsWholeRupiahWhileCanonicalMoneyStaysExact() {
        assertFalse(DisplayMoney.format(1234567).endsWith(",67"))
        assertEquals("Rp.12.346", DisplayMoney.format(1234567))
        assertEquals("Rp.12.345,67", Money.format(1234567))
        assertEquals(1234567L, Money.parse("12.345,67"))
        assertEquals(1234600L, Money.parseRoundedRupiah("12.345,67"))
    }
}
