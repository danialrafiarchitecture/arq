package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ReceiptParserAndQualityTest {
    @Test
    fun indonesianReceiptParsesTotalBelanjaAndTextDate() {
        val text = """
            INDOMARET POINT
            JL. SUDIRMAN NO 10
            21 Nov 2026 14:22
            Kopi Susu 18.000
            Roti Coklat 12.000
            Sub Total 30.000
            Total Belanja Rp 30.000
            Tunai Rp 50.000
            Kembali Rp 20.000
        """.trimIndent()

        val entry = ReceiptParser.parse(text, "GoPay", emptyList())
        assertEquals(3_000_000L, entry.amount)
        assertEquals("2026-11-21", entry.date)
        assertEquals("INDOMARET POINT", entry.merchant)
        assertEquals("GoPay", entry.account)
        assertEquals("receipt_scan", entry.method)
    }

    @Test
    fun shortYearDateAndTotalTagihanAreParsedCleanly() {
        val text = """
            PLN PASCABAYAR
            Tanggal 05/11/26
            Total Tagihan IDR 498.500
        """.trimIndent()

        val entry = ReceiptParser.parse(text, "BCA", emptyList())
        assertEquals(49_850_000L, entry.amount)
        assertEquals("2026-11-05", entry.date)
        assertEquals("PLN PASCABAYAR", entry.merchant)
    }

    @Test
    fun ambiguousDualGrandTotalsStayZeroForManualReview() {
        val text = """
            CAFE EXAMPLE
            Total Bayar Rp 45.000
            Total Bayar Rp 55.000
        """.trimIndent()

        val entry = ReceiptParser.parse(text, "", emptyList())
        assertEquals(0L, entry.amount)
        assertEquals(LocalDate.now().toString(), entry.date)
        assertTrue(entry.note.contains("total"))
        assertTrue(entry.note.contains("payment account"))
    }

    @Test
    fun cropBoundsClampAndDetectFullFrame() {
        assertTrue(ReceiptCropBounds.FULL.isFull)
        assertFalse(ReceiptCropBounds.RECEIPT_FRAME.isFull)

        val clamped = ReceiptCropBounds(left = -0.2f, top = 0.9f, right = 0.92f, bottom = 0.95f).normalized()
        assertTrue(clamped.left >= 0f)
        assertTrue(clamped.right > clamped.left)
        assertTrue(clamped.bottom > clamped.top)
        assertTrue(clamped.bottom <= 1f)
    }
}
