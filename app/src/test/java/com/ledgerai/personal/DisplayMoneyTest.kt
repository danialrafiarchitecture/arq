package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class DisplayMoneyTest {
    @Test fun decimalsArePresentationOnlyIncludingNegativeNarrativeAmounts() {
        val precise=1234567L
        try {
            DisplayMoney.decimals=false
            assertEquals("Rp.12.346",DisplayMoney.format(precise))
            assertEquals("Sisa Rp.-12.346. Bunga 2% pada 2026-11-06.",DisplayMoney.prose("Sisa Rp.-12.345,67. Bunga 2% pada 2026-11-06."))
            assertEquals("Rp.12.346",DisplayMoney.prose("Rp12.345,67"))
            assertEquals("Rp.12.346",DisplayMoney.prose("rp 12.345,67"))
            assertEquals("Rp.12.345,67",Money.format(precise))
            assertEquals(precise,Money.parse("12.345,67"))
            DisplayMoney.decimals=true
            assertEquals("Rp.12.345,67",DisplayMoney.prose("Rp.12.345,67"))
            assertEquals("Rp.12.346",DisplayMoney.format(precise,false))
        } finally {DisplayMoney.decimals=true}
    }
}
