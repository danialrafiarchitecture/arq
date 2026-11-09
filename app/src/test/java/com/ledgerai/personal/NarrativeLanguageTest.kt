package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class NarrativeLanguageTest {
    @Test fun irrelevantCategoryHeadingIsRemovedWithoutChangingAUserRecordTitle() {
        val text="Business & Freelance: Laptop Ilustrasi has 0 of 3 payments recorded. Reserve Rp100.000."
        assertEquals("Laptop Ilustrasi has 0 of 3 payments recorded. Reserve Rp100.000.",NarrativeLanguage.withoutCategoryHeading(text,listOf("Business & Freelance"),listOf("Laptop Ilustrasi")))
        assertEquals(text,NarrativeLanguage.withoutCategoryHeading(text,listOf("Business & Freelance"),listOf("Business & Freelance: Laptop Ilustrasi")))
    }
    @Test fun shortThreeClauseFindingRetainsItsActionNamesAndAmountsWithoutAnExtraModelPass() {
        val original="Sewa rumah menyerap Rp.700.000,00. Pisahkan kebutuhan rutin dari belanja fleksibel. Buat daftar kebutuhan wajib bulanan."
        val compact=NarrativeLanguage.compactParagraph(original)
        assertTrue(NarrativeLanguage.compactCard(compact))
        assertTrue(compact.contains("Sewa rumah menyerap Rp.700.000,00."))
        assertTrue(compact.contains("Pisahkan kebutuhan rutin dari belanja fleksibel"))
        assertTrue(compact.contains("Buat daftar kebutuhan wajib bulanan."))
        assertFalse(NarrativeLanguage.compactCard("Alokasikan dana untuk melun\n giat kewajiban."))
        assertFalse(NarrativeLanguage.compactCard("Alokasikan dana \u0016 untuk tagihan."))
        assertTrue(NarrativeLanguage.compactCard(NarrativeLanguage.compactParagraph("Cadangkan tagihan.\nSisihkan Rp.100.000,00.")))
        val question="Tagihan tercatat. Apakah semua kebutuhan sudah tercakup? Periksa dahulu."
        assertEquals(question,NarrativeLanguage.compactParagraph(question))
    }
    @Test fun namedObligationsCannotBeReplacedWithTranslatedOrPartialTitles() {
        assertFalse(NarrativeLanguage.hasRecordReference("Reserve Rp150.000 for Health.",listOf("Proteksi Sehat")))
        assertFalse(NarrativeLanguage.hasRecordReference("Health is due for Rp150.000. Reserve Rp150.000 for Proteksi Sehat.",listOf("Proteksi Sehat")))
        assertTrue(NarrativeLanguage.hasRecordReference("Reserve Rp150.000 for Proteksi Sehat.",listOf("Proteksi Sehat")))
        assertTrue(NarrativeLanguage.hasRecordReference("Dr. Sehat is due tomorrow. Reserve its payment.",listOf("Dr. Sehat")))
        assertFalse(NarrativeLanguage.hasRecordReference("Tinjau Dana Darurat Baru.",listOf("Dana Darurat Baru Sekali")))
        assertTrue(NarrativeLanguage.hasRecordReference("No active obligations recorded.",emptyList()))
    }
    @Test fun rejectsAssuranceFromIncompleteBalancesButAllowsExplicitLimitationsAndNames() {
        assertFalse(NarrativeLanguage.avoidsUnsupportedAssurance("Cadangkan tagihan. Ini memastikan dana bebas Anda terjamin."))
        assertFalse(NarrativeLanguage.avoidsUnsupportedAssurance("You have Rp500.000 left. These funds are safe to spend."))
        assertFalse(NarrativeLanguage.avoidsUnsupportedAssurance("Sisa saldo aman dibelanjakan setelah membayar tagihan."))
        assertTrue(NarrativeLanguage.avoidsUnsupportedAssurance("Cadangkan kewajiban itu; saldo rekening belum berarti dana bebas dibelanjakan."))
        assertTrue(NarrativeLanguage.avoidsUnsupportedAssurance("An account balance is not automatically free to spend."))
        assertTrue(NarrativeLanguage.avoidsUnsupportedAssurance("No guarantee is possible from one recorded income receipt."))
        assertTrue(NarrativeLanguage.avoidsUnsupportedAssurance("Pengeluaran di Dana Bebas Studio meningkat; tinjau belanja fleksibel.",listOf("Dana Bebas Studio")))
    }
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
