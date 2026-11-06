package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class ConversationLanguageTest {
    @Test fun latestLanguageCanSwitchWhileAmountsAndShortCorrectionsKeepContext() {
        assertEquals("en",ConversationLanguage.detect("Please transfer from bank to wallet",null,"id"))
        assertEquals("id",ConversationLanguage.detect("tolong bayar tagihan pakai dompet","en","en"))
        assertEquals("en",ConversationLanguage.detect("100.000","en","id"))
        assertEquals("id",ConversationLanguage.detect("yes","id","en"))
        assertEquals("en",ConversationLanguage.detect("BCA",null,"en"))
        assertEquals("id",ConversationLanguage.detect("Yang harus kubayar paling dekat apa ya?",null,"en"))
        assertEquals("id",ConversationLanguage.detect("Pengeluaranku minggu ini gimana?",null,"en"))
        assertEquals("en",ConversationLanguage.detect("Jelaskan pengeluaranku in English","id","id"))
    }
}
