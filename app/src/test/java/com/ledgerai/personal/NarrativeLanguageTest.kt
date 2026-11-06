package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class NarrativeLanguageTest {
    @Test fun compactCardRejectsExtraSentencesWithoutSplittingCurrency() {
        assertTrue(NarrativeLanguage.compactCard("Total Rp.250.000,00 sudah tercatat. Sisihkan dana untuk tagihan berikutnya."))
        assertFalse(NarrativeLanguage.compactCard("Temuan pertama. Temuan kedua. Tindakan ketiga."))
        assertFalse(NarrativeLanguage.compactCard("kata ".repeat(46)))
    }
    @Test fun strictCardLanguagePreservesNamesAndLocalizesOnlyBuiltInCategories() {
        assertFalse(NarrativeLanguage.consistent("Alokasikan dana untuk melun by kewajiban.","id",strict=true))
        assertTrue(NarrativeLanguage.consistent("Pemasukan dari Your Studio sudah diterima.","id",listOf("Your Studio"),strict=true))
        val labels=mapOf("Home & Utilities" to "Rumah & Utilitas","Salary" to "Gaji")
        assertEquals("Rumah & Utilitas Rp250.000; Salary Studio.",NarrativeLanguage.localizedCategories("Home & Utilities Rp250.000; Salary Studio.",labels,listOf("Salary Studio")))
    }
    @Test fun rejectsMixedParagraphButPreservesAnIsolatedCustomName() {
        assertFalse(NarrativeLanguage.consistent("The category is over budget. Untuk menyeimbangkan tagihan, sisihkan dan tinjau anggaran.","en"))
        assertTrue(NarrativeLanguage.consistent("Set aside this bill for Tagihan Jaya before your next purchase.","en"))
        assertFalse(NarrativeLanguage.consistent("Pengeluaran tertinggi dari your recorded spending and remaining allocation.","id"))
        assertTrue(NarrativeLanguage.consistent("Pemasukan dari merchant Your Studio sudah diterima; sisihkan untuk tagihan.","id"))
    }
}
