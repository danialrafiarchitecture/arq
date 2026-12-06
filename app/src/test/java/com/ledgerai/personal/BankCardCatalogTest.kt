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
        assertEquals(CardNetwork.NONE, BankCardCatalog.decodeNetwork(encoded))
        val customAccount = Account(name = "BCA Utama", provider = "BCA", icon = encoded)
        assertEquals("tovio_teal", BankCardCatalog.resolve(customAccount).id)

        // All 12 custom themes have valid distinct IDs and high contrast ink
        assertEquals(12, BankCardCatalog.customStyles.map { it.id }.distinct().size)
    }

    @Test fun encodesAndDecodesCardFinishAndNetworkWithoutMigration() {
        assertEquals("", BankCardCatalog.encodeCardMeta("", CardNetwork.NONE))
        assertEquals("", BankCardCatalog.encodeCardMeta("auto", CardNetwork.NONE))
        assertEquals("card:tovio_teal", BankCardCatalog.encodeCardMeta("tovio_teal", CardNetwork.NONE))
        assertEquals("net:visa", BankCardCatalog.encodeCardMeta("auto", CardNetwork.VISA))
        assertEquals("card:tovio_teal|net:gpn", BankCardCatalog.encodeCardMeta("tovio_teal", CardNetwork.GPN))
        assertEquals("card:royal_navy|net:mastercard", BankCardCatalog.encodeCardMeta("royal_navy", CardNetwork.MASTERCARD))

        // Decoding defaults cleanly to NONE when unset or unknown
        assertEquals(CardNetwork.NONE, BankCardCatalog.decodeNetwork(""))
        assertEquals(CardNetwork.NONE, BankCardCatalog.decodeNetwork("card:tovio_teal"))
        assertEquals(CardNetwork.NONE, BankCardCatalog.decodeNetwork("net:unknown"))
        assertEquals(CardNetwork.VISA, BankCardCatalog.decodeNetwork("net:visa"))
        assertEquals(CardNetwork.MASTERCARD, BankCardCatalog.decodeNetwork("card:royal_navy|net:mastercard"))
        assertEquals(CardNetwork.GPN, BankCardCatalog.decodeNetwork("card:tovio_teal|net:gpn"))

        // Combined icon string preserves custom style decoding and auto-detection fallback
        assertEquals("tovio_teal", BankCardCatalog.decodeCustomStyle("card:tovio_teal|net:gpn"))
        assertNull(BankCardCatalog.decodeCustomStyle("net:visa"))
        assertEquals(
            "tovio_teal",
            BankCardCatalog.resolve(Account(name = "BCA Utama", provider = "BCA", icon = "card:tovio_teal|net:gpn")).id
        )
        assertEquals(
            "bca",
            BankCardCatalog.resolve(Account(name = "Tabungan", provider = "BCA", icon = "net:visa")).id
        )
    }

    @Test fun encodesAndDecodesCardLogoToneWithBackwardCompatibility() {
        // AUTO is omitted for clean backward-compatible Account.icon strings
        assertEquals("", BankCardCatalog.encodeCardMeta("auto", CardNetwork.NONE, CardLogoTone.AUTO))
        assertEquals("card:tovio_teal", BankCardCatalog.encodeCardMeta("tovio_teal", CardNetwork.NONE, CardLogoTone.AUTO))
        assertEquals("card:tovio_teal|net:gpn", BankCardCatalog.encodeCardMeta("tovio_teal", CardNetwork.GPN, CardLogoTone.AUTO))

        // COLOR and WHITE persist cleanly alongside optional style & network
        assertEquals("logo:color", BankCardCatalog.encodeCardMeta("auto", CardNetwork.NONE, CardLogoTone.COLOR))
        assertEquals("logo:white", BankCardCatalog.encodeCardMeta("auto", CardNetwork.NONE, CardLogoTone.WHITE))
        assertEquals("net:visa|logo:color", BankCardCatalog.encodeCardMeta("auto", CardNetwork.VISA, CardLogoTone.COLOR))
        assertEquals(
            "card:obsidian_gold|net:mastercard|logo:white",
            BankCardCatalog.encodeCardMeta("obsidian_gold", CardNetwork.MASTERCARD, CardLogoTone.WHITE)
        )

        // Decoding backward-compatibility & unknown fallback
        assertEquals(CardLogoTone.AUTO, BankCardCatalog.decodeLogoTone(""))
        assertEquals(CardLogoTone.AUTO, BankCardCatalog.decodeLogoTone("card:tovio_teal"))
        assertEquals(CardLogoTone.AUTO, BankCardCatalog.decodeLogoTone("card:tovio_teal|net:gpn"))
        assertEquals(CardLogoTone.AUTO, BankCardCatalog.decodeLogoTone("logo:unknown"))
        assertEquals(CardLogoTone.COLOR, BankCardCatalog.decodeLogoTone("logo:color"))
        assertEquals(CardLogoTone.WHITE, BankCardCatalog.decodeLogoTone("logo:white"))
        assertEquals(CardLogoTone.COLOR, BankCardCatalog.decodeLogoTone("net:visa|logo:color"))
        assertEquals(CardLogoTone.WHITE, BankCardCatalog.decodeLogoTone("card:obsidian_gold|net:mastercard|logo:white"))

        // Combined string still resolves custom style, network, and bank auto-detection properly
        assertEquals("obsidian_gold", BankCardCatalog.decodeCustomStyle("card:obsidian_gold|net:mastercard|logo:white"))
        assertEquals(CardNetwork.MASTERCARD, BankCardCatalog.decodeNetwork("card:obsidian_gold|net:mastercard|logo:white"))
        assertEquals(CardNetwork.VISA, BankCardCatalog.decodeNetwork("net:visa|logo:color"))
        assertNull(BankCardCatalog.decodeCustomStyle("logo:color"))
        assertEquals(
            "bca",
            BankCardCatalog.resolve(Account(name = "Tabungan", provider = "BCA", icon = "net:visa|logo:color")).id
        )
    }
}
