package com.ledgerai.personal
import org.junit.Assert.*
import org.junit.Test
class MoneyDisplayTest {
    @Test fun decimalPreferenceNeverChangesCanonicalMoneyOrParsing() {
        try {
            DisplayMoney.decimals=false
            assertFalse(DisplayMoney.format(1234567).endsWith(",67"))
            assertEquals("Rp.12.345,67",Money.format(1234567))
            assertEquals(1234567L,Money.parse("12.345,67"))
            DisplayMoney.decimals=true
            assertEquals(Money.format(1234567),DisplayMoney.format(1234567))
        } finally {DisplayMoney.decimals=true}
    }
}

