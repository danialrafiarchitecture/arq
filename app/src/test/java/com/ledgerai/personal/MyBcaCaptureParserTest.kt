package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class MyBcaCaptureParserTest {
    private fun parseMyBca(title: String, text: String) =
        CaptureParser.parse(CapturedEvent("com.bca.mybca.omni.android", "mybca-1", 1_795_200_000_000L, title, text))

    @Test
    fun qrisPaymentStripsRemainingBalanceClauseAndExtractsAmount() {
        val p = parseMyBca(
            "Pembayaran QRIS Berhasil",
            "Transaksi QRIS Rp35.000 di Kopi Kenangan berhasil. Sisa saldo Rp1.465.000 Ref: QR2026112101"
        )
        assertNotNull(p)
        assertEquals("Expense", p!!.kind)
        assertEquals(3_500_000L, p.amount)
        assertEquals("Kopi Kenangan", p.merchant)
        assertEquals("QR2026112101", p.reference)
        assertEquals("QRIS", p.method)
        assertEquals("SUCCESS", p.status)
    }

    @Test
    fun bifastTransferIncludesDestinationAndRef() {
        val p = parseMyBca(
            "Transfer BI-FAST Berhasil",
            "Transfer Rp1.200.000 ke BANK JAGO - Rina berhasil. Saldo Anda Rp5.800.000 No. Ref: BF99887766"
        )
        assertNotNull(p)
        assertEquals("Transfer", p!!.kind)
        assertEquals(120_000_000L, p.amount)
        assertEquals("BF99887766", p.reference)
        assertEquals("BI-FAST", p.method)
        assertEquals("SUCCESS", p.status)
    }

    @Test
    fun incomingTransferIsClassifiedAsIncomeNotTransfer() {
        val p = parseMyBca(
            "Dana Masuk",
            "Anda menerima transfer masuk IDR 500,000.00 dari PT Maju Jaya. Sisa saldo IDR 3,500,000.00 Ref: INC7788"
        )
        assertNotNull(p)
        assertEquals("Income", p!!.kind)
        assertEquals(50_000_000L, p.amount)
        assertEquals("INC7788", p.reference)
    }

    @Test
    fun idrRpMixedFormatWithKopiMerchantAndRrn() {
        val p = parseMyBca(
            "Transaksi Debit BCA",
            "Pembayaran IDR Rp 75.000 pada Starbucks Grand Indonesia berhasil, RRN: 123456789012"
        )
        assertNotNull(p)
        assertEquals("Expense", p!!.kind)
        assertEquals(7_500_000L, p.amount)
        assertEquals("123456789012", p.reference)
        assertEquals("Starbucks Grand Indonesia", p.merchant)
    }

    @Test
    fun realSuccessfulCashbackMentionDoesNotSuppressValidDebit() {
        // Explicit success + non-marketing notification with merchant
        val p = parseMyBca(
            "Pembayaran QRIS Berhasil",
            "Pembayaran Rp50.000 di HokBen berhasil"
        )
        assertNotNull(p)
        assertEquals(5_000_000L, p!!.amount)
    }

    @Test
    fun marketingPromoAndOtpRemainRejected() {
        assertNull(parseMyBca("Promo myBCA", "Promo cashback hingga Rp100.000 pakai QRIS myBCA!"))
        assertNull(parseMyBca("Kode Keamanan", "OTP 882190 untuk transaksi Rp250.000 di myBCA"))
        assertNull(parseMyBca("Pembayaran Gagal", "Pembayaran QRIS Rp75.000 ke merchant gagal"))
    }

    @Test
    fun referenceNormalizationConsolidatesHyphenatedAndSpacedRefs() {
        assertEquals("BF99887766", CaptureMatching.normalizeReference("bf-9988 7766"))
        val a = CaptureEvidence("e1", "c1", "com.bca.mybca.omni.android", "h1", 1000L, 3500000L, "IDR", "Expense", "Kopi Kenangan", "QR-2026-01", "global", "BCA", "", "SUCCESS", "v1")
        val b = CaptureEvidence("e2", "c1", "id.co.bank.other", "h2", 2000L, 3500000L, "IDR", "Expense", "Kopi Kenangan", "qr202601", "global", "BCA", "", "SUCCESS", "v1")
        assertTrue(CaptureMatching.exact(a, b))
    }
}
