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

    @Test
    fun myBcaDebetPemindahbukuanAndMonetaryFormatsCaptureProperly() {
        val debet = parseMyBca(
            "myBCA",
            "Mutasi Debet IDR 50,000 di Indomaret Sudirman. Ref: DBT1002"
        )
        assertNotNull(debet)
        assertEquals("Expense", debet!!.kind)
        assertEquals(5_000_000L, debet.amount)
        assertEquals("Indomaret Sudirman", debet.merchant)
        assertEquals("DBT1002", debet.reference)

        val pemindahbukuan = parseMyBca(
            "myBCA",
            "Pemindahbukuan Rp. 35.000,- ke BCA - Andi berhasil. Ref: PB9988"
        )
        assertNotNull(pemindahbukuan)
        assertEquals("Transfer", pemindahbukuan!!.kind)
        assertEquals(3_500_000L, pemindahbukuan.amount)
        assertEquals("SUCCESS", pemindahbukuan.status)

        val dotDecimal = parseMyBca(
            "Debet Kartu",
            "Pembayaran IDR 500.00 di Kopi Kenangan berhasil"
        )
        assertNotNull(dotDecimal)
        assertEquals("Expense", dotDecimal!!.kind)
        assertEquals(50_000L, dotDecimal.amount)
    }

    @Test
    fun selectedSourceMinimalMonetaryNotificationIsKeptForReviewAndDiagnosed() {
        val minimal = parseMyBca("Notifikasi myBCA", "Transaksi Rp 35.000")
        assertNotNull(minimal)
        assertEquals("Unknown", minimal!!.kind)
        assertEquals(3_500_000L, minimal.amount)
        assertEquals("Transaction type is unconfirmed", minimal.reason)

        val bareMonetary = parseMyBca("Notifikasi myBCA", "Rp 35.000 tercatat pada akun Anda")
        assertNotNull(bareMonetary)
        assertEquals("Unknown", bareMonetary!!.kind)
        assertEquals(3_500_000L, bareMonetary.amount)

        val voucherPayment = parseMyBca(
            "Pembayaran Berhasil",
            "Pembayaran voucher Tokopedia Rp50.000 berhasil"
        )
        assertNotNull(voucherPayment)
        assertEquals("Expense", voucherPayment!!.kind)
        assertEquals(5_000_000L, voucherPayment.amount)

        val promoVoucher = parseMyBca(
            "Promo Spesial",
            "Klaim promo voucher gratis Rp50.000 di myBCA sekarang!"
        )
        assertNull(promoVoucher)

        val (diagParsed, diagLabel) = CaptureParser.diagnose(
            CapturedEvent("com.bca.mybca.omni.android", "k2", 1_795_200_000_000L, "Info myBCA", "Selamat pagi dari BCA")
        )
        assertNull(diagParsed)
        assertEquals("No monetary amount", diagLabel)
    }

    @Test
    fun captureExtractorDeduplicatesTruncatedSummaryAndBigText() {
        val (title, body) = CaptureExtractor.extractText(
            titleBig = "Pembayaran QRIS Berhasil",
            title = "Pembayaran QRIS",
            subText = "myBCA",
            bigText = "Pembayaran QRIS Rp35.000 di Kopi Kenangan berhasil. Sisa saldo Rp1.465.000",
            text = "Pembayaran QRIS Rp35.000 di Kopi…",
            infoText = "",
            lines = emptyList()
        )
        assertEquals("Pembayaran QRIS Berhasil · myBCA", title)
        assertEquals("Pembayaran QRIS Rp35.000 di Kopi Kenangan berhasil. Sisa saldo Rp1.465.000", body)
        val parsed = parseMyBca(title, body)
        assertNotNull(parsed)
        assertEquals(3_500_000L, parsed!!.amount)
    }
}
