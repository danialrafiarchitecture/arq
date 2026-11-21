package com.ledgerai.personal

import org.junit.Assert.assertEquals
import org.junit.Test

class SpokenNumberNormalizerTest {
    @Test
    fun indonesianSpokenAmountsNormalizeAccurately() {
        assertEquals(
            "Tadi gue beli kopi 35000 pakai GoPay.",
            SpokenNumberNormalizer.normalize("Tadi gue beli kopi tiga puluh lima ribu pakai GoPay.")
        )
        assertEquals(
            "Catat pengeluaran 75000 buat makan siang.",
            SpokenNumberNormalizer.normalize("Catat pengeluaran tujuh puluh lima ribu buat makan siang.")
        )
        assertEquals(
            "Gue transfer 1200000 dari BCA ke Jago.",
            SpokenNumberNormalizer.normalize("Gue transfer satu juta dua ratus ribu dari BCA ke Jago.")
        )
        assertEquals(
            "Kemarin bayar listrik PLN sekitar 500000.",
            SpokenNumberNormalizer.normalize("Kemarin bayar listrik PLN sekitar lima ratus ribu.")
        )
    }

    @Test
    fun englishAndCodeSwitchingSentencesNormalizeCleanly() {
        assertEquals(
            "Add an expense of 50000 for coffee.",
            SpokenNumberNormalizer.normalize("Add an expense of fifty thousand for coffee.")
        )
        assertEquals(
            "Gue beli lunch di Starbucks 75000 pakai QRIS.",
            SpokenNumberNormalizer.normalize("Gue beli lunch di Starbucks seventy-five thousand pakai QRIS.")
        )
        assertEquals(
            "Bayar 75000 pakai GoPay",
            SpokenNumberNormalizer.normalize("Bayar 75 thousand pakai GoPay")
        )
    }

    @Test
    fun colloquialHalfAndSingleWordsStaySafe() {
        assertEquals(
            "Kirim 500000 ke tabungan",
            SpokenNumberNormalizer.normalize("Kirim setengah juta ke tabungan")
        )
        assertEquals(
            "Total 1500 rupiah",
            SpokenNumberNormalizer.normalize("Total seribu lima ratus rupiah")
        )
        assertEquals(
            "Ini salah satu contoh transaksi tanpa nominal.",
            SpokenNumberNormalizer.normalize("Ini salah satu contoh transaksi tanpa nominal.")
        )
    }
}
