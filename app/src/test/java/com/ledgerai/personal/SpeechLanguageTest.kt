package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class SpeechLanguageTest {
    @Test fun installedLanguagesDistinguishReadyOfflineSupportFromOtherLocales() {
        assertFalse(SpeechLanguage.isInstalled("id-ID",listOf("en-US")))
        assertFalse(SpeechLanguage.isInstalled("id-ID",emptyList()))
        assertTrue(SpeechLanguage.isInstalled("id-ID",listOf("in_ID")))
        assertTrue(SpeechLanguage.isInstalled("id-ID",listOf("id")))
        assertTrue(SpeechLanguage.isInstalled("en-US",listOf("en-US")))
        assertFalse(SpeechLanguage.isInstalled("en-US",listOf("en-GB")))
    }
}
