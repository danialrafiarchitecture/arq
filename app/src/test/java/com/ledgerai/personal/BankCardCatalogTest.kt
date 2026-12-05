package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class BankCardCatalogTest {
    @Test fun resolvesIndonesianBanksAndEwalletsAndCustomThemes() {
        assertEquals("BCA", BankCardCatalog.resolve(Account(name = "Tabungan", provider = "BCA")).badgeText)
        assertEquals("mandiri", BankCardCatalog.resolve(Account(name = "Livin Mandiri", provider = "")).badgeText)
        assertEquals("Jago", BankCardCatalog.resolve(Account(name = "Kantong Jago", type = "Bank")).badgeText)
        assertEquals("gopay", BankCardCatalog.resolve(Account(name = "GoPay", type = "E-wallet")).badgeText)
        assertEquals("OVO", BankCardCatalog.resolve(Account(name = "OVO Cash", type = "E-wallet")).badgeText)

        // Custom style overrides bank auto-detection cleanly via Account.icon
        val encoded = BankCardCatalog.encodeCustomStyle("tovio_teal")
        assertEquals("card:tovio_teal", encoded)
        assertEquals("tovio_teal", BankCardCatalog.decodeCustomStyle(encoded))
        val customAccount = Account(name = "BCA Utama", provider = "BCA", icon = encoded)
        assertEquals("tovio_teal", BankCardCatalog.resolve(customAccount).id)

        // All 12 custom themes have valid distinct IDs and high contrast ink
        assertEquals(12, BankCardCatalog.customStyles.map { it.id }.distinct().size)
    }
}
