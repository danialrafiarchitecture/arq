package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class CaptureAiFilterTest {
    private val accounts = listOf(
        Account(id = "acc-bca", name = "BCA", type = "Bank", provider = "BCA"),
        Account(id = "wallet", name = "GoPay", type = "E-wallet", provider = "GoPay"),
        Account(id = "jago", name = "Kantong Utama", type = "Bank", provider = "Bank Jago"),
        Account(id = "seabank", name = "SeaBank", type = "Bank", provider = "SeaBank")
    )
    private val categories = Taxonomy.defaults.map {
        Category(name = it, group = if (it in Taxonomy.income) "Income" else "Expense")
    }

    private fun parse(source: String, title: String, text: String): ParsedCapture? =
        CaptureParser.parse(CapturedEvent(source, "k-${source.hashCode()}", 1_796_000_000_000L, title, text))

    // --- 13 Real-world Indonesian Bank & E-Wallet Transaction Tests (Tier 1) ---

    @Test
    fun t01_myBcaQrisPaymentExtractsCleanMerchant() {
        val p = parse(
            "com.bca.mybca.omni.android",
            "Pembayaran QRIS Berhasil",
            "Transaksi QRIS Rp35.000 di Kopi Kenangan berhasil. Sisa saldo Rp1.465.000 Ref: QR20261201"
        )
        assertNotNull(p)
        assertEquals("Expense", p!!.kind)
        assertEquals(3_500_000L, p.amount)
        assertEquals("Kopi Kenangan", p.merchant)
        assertEquals("QRIS", p.method)
        assertEquals("QR20261201", p.reference)
    }

    @Test
    fun t02_myBcaBifastTransferExtractsDestination() {
        val p = parse(
            "com.bca.mybca.omni.android",
            "Transfer BI-FAST Berhasil",
            "Transfer Rp1.200.000 ke BANK JAGO - Rina berhasil. Saldo Anda Rp5.800.000 No. Ref: BF99887766"
        )
        assertNotNull(p)
        assertEquals("Transfer", p!!.kind)
        assertEquals(120_000_000L, p.amount)
        assertEquals("BANK JAGO - Rina", p.merchant)
        assertEquals("BI-FAST", p.method)
    }

    @Test
    fun t03_myBcaIncomingTransferIsIncome() {
        val p = parse(
            "com.bca.mybca.omni.android",
            "Dana Masuk",
            "Anda menerima transfer masuk IDR 500,000.00 dari PT Maju Jaya. Sisa saldo IDR 3,500,000.00 Ref: INC7788"
        )
        assertNotNull(p)
        assertEquals("Income", p!!.kind)
        assertEquals(50_000_000L, p.amount)
        assertEquals("PT Maju Jaya", p.merchant)
    }

    @Test
    fun t04_bcaMobileMTransferStripsDateAndTime() {
        val p = parse(
            "com.bca",
            "BCA mobile",
            "m-Transfer: Rp500.000 ke BRI - BUDI SANTOSO pada 06/12/2026 10:15:00 berhasil"
        )
        assertNotNull(p)
        assertEquals("Transfer", p!!.kind)
        assertEquals(50_000_000L, p.amount)
        assertEquals("BRI - BUDI SANTOSO", p.merchant)
        assertEquals("SUCCESS", p.status)
    }

    @Test
    fun t05_livinMandiriQrisStripsDateTimeAndRef() {
        val p = parse(
            "id.bmri.livin",
            "Livin' by Mandiri",
            "Pembayaran QRIS sebesar Rp45.000 di Sushi Tei berhasil pada 06 Des 2026 12:30 WIB. No. Ref 2612061234"
        )
        assertNotNull(p)
        assertEquals("Expense", p!!.kind)
        assertEquals(4_500_000L, p.amount)
        assertEquals("Sushi Tei", p.merchant)
        assertEquals("2612061234", p.reference)
    }

    @Test
    fun t06_wondrBniQrisSenilaiExtractsCleanMerchant() {
        val p = parse(
            "id.bni.wondr",
            "wondr by BNI",
            "Transaksi QRIS di Bakmi GM senilai Rp55.000 berhasil. Ref: WNDR9911"
        )
        assertNotNull(p)
        assertEquals("Expense", p!!.kind)
        assertEquals(5_500_000L, p.amount)
        assertEquals("Bakmi GM", p.merchant)
        assertEquals("WNDR9911", p.reference)
    }

    @Test
    fun t07_brimoQrisStripsTrailingAmountAndExclamation() {
        val p = parse(
            "id.co.bri.brimo",
            "BRImo",
            "Pembayaran QRIS di Warteg Bahari Rp22.000 berhasil! Ref: BRI889900"
        )
        assertNotNull(p)
        assertEquals("Expense", p!!.kind)
        assertEquals(2_200_000L, p.amount)
        assertEquals("Warteg Bahari", p.merchant)
        assertEquals("BRI889900", p.reference)
    }

    @Test
    fun t08_bankJagoDebitAndIncomingWorkCleanly() {
        val debit = parse(
            "com.jago.digitalBanking",
            "Bank Jago",
            "Transaksi debit di Tokopedia Rp125.000 berhasil"
        )
        assertNotNull(debit)
        assertEquals("Expense", debit!!.kind)
        assertEquals(12_500_000L, debit.amount)
        assertEquals("Tokopedia", debit.merchant)

        val incoming = parse(
            "com.jago.digitalBanking",
            "Bank Jago",
            "Uang masuk Rp2.500.000 dari PT Nusantara Karya. Kantong Utama"
        )
        assertNotNull(incoming)
        assertEquals("Income", incoming!!.kind)
        assertEquals(250_000_000L, incoming.amount)
        assertEquals("PT Nusantara Karya", incoming.merchant)
    }

    @Test
    fun t09_seaBankIncomingStripsAccountSuffix() {
        val p = parse(
            "id.co.bankbkemobile.digitalbank",
            "SeaBank",
            "Uang masuk Rp150.000 dari DANA - Budi ke rekening SeaBankmu"
        )
        assertNotNull(p)
        assertEquals("Income", p!!.kind)
        assertEquals(15_000_000L, p.amount)
        assertEquals("DANA - Budi", p.merchant)
    }

    @Test
    fun t10_goPayPaymentAndTopUpExtractMerchantWithoutWalletNoise() {
        val pay = parse(
            "com.gojek.gopay",
            "GoPay",
            "Pembayaran Rp32.000 di Chatime pakai GoPay berhasil!"
        )
        assertNotNull(pay)
        assertEquals("Expense", pay!!.kind)
        assertEquals(3_200_000L, pay.amount)
        assertEquals("Chatime", pay.merchant)

        val topUp = parse(
            "com.gojek.gopay",
            "GoPay",
            "Top up Rp100.000 ke GoPay berhasil"
        )
        assertNotNull(topUp)
        assertEquals("Transfer", topUp!!.kind)
        assertEquals(10_000_000L, topUp.amount)
        assertEquals("GoPay", topUp.merchant)
    }

    @Test
    fun t11_ovoPaymentAndTopUpExtractCleanTarget() {
        val pay = parse(
            "ovo.id",
            "OVO",
            "Pembayaran di Grab Rp27.000 berhasil dengan OVO Cash"
        )
        assertNotNull(pay)
        assertEquals("Expense", pay!!.kind)
        assertEquals(2_700_000L, pay.amount)
        assertEquals("Grab", pay.merchant)

        val topUp = parse(
            "ovo.id",
            "OVO",
            "Top up OVO Cash Rp150.000 dari Mandiri berhasil"
        )
        assertNotNull(topUp)
        assertEquals("Transfer", topUp!!.kind)
        assertEquals(15_000_000L, topUp.amount)
        assertEquals("OVO Cash", topUp.merchant)
    }

    @Test
    fun t12_danaQrisAndIncomingSaldoWorkCleanly() {
        val pay = parse(
            "id.dana",
            "DANA",
            "Pembayaran QRIS di Indomaret Rp38.500 pakai DANA berhasil"
        )
        assertNotNull(pay)
        assertEquals("Expense", pay!!.kind)
        assertEquals(3_850_000L, pay.amount)
        assertEquals("Indomaret", pay.merchant)

        val incoming = parse(
            "id.dana",
            "DANA",
            "Saldo DANA masuk Rp250.000 dari BCA"
        )
        assertNotNull(incoming)
        assertEquals("Income", incoming!!.kind)
        assertEquals(25_000_000L, incoming.amount)
        assertEquals("BCA", incoming.merchant)
    }

    @Test
    fun t13_shopeePayPaymentExtractsCleanMerchant() {
        val p = parse(
            "com.shopeepay.id",
            "ShopeePay",
            "Pembayaran di Shopee Rp89.000 dengan ShopeePay berhasil"
        )
        assertNotNull(p)
        assertEquals("Expense", p!!.kind)
        assertEquals(8_900_000L, p.amount)
        assertEquals("Shopee", p.merchant)
    }

    // --- 10 Tricky Promo / Marketing / OTP / Login Notifications WITH "berhasil" + "Rp" ---

    @Test
    fun t14_promoCashbackBerhasilDibukaIsRejected() {
        val (parsed, reason) = CaptureParser.diagnose(
            CapturedEvent("com.gojek.gopay", "p1", 1000L, "Promo Spesial", "Selamat! Promo cashback Rp25.000 berhasil dibuka untuk transaksi QRIS!")
        )
        assertNull(parsed)
        assertEquals("Promotional or non-transaction notification", reason)
    }

    @Test
    fun t15_voucherDiskonDiterimaIsRejectedEvenWithRpAndDiterima() {
        val parsed = parse(
            "id.dana",
            "Voucher Diterima",
            "Voucher diskon Rp50.000 diterima! Klaim sekarang sebelum kehabisan."
        )
        assertNull(parsed)
    }

    @Test
    fun t16_kredivoOrBankLimitBerhasilDisetujuiIsRejected() {
        val parsed = parse(
            "id.bmri.livin",
            "Penawaran Limit",
            "Selamat! Limit Kredivo Rp30.000.000 berhasil disetujui. Aktifkan sekarang!"
        )
        assertNull(parsed)
    }

    @Test
    fun t17_voucherBerhasilDiklaimIsRejected() {
        val parsed = parse(
            "com.shopeepay.id",
            "ShopeePay",
            "Voucher gratis ongkir Rp20.000 berhasil diklaim. S&K berlaku."
        )
        assertNull(parsed)
    }

    @Test
    fun t18_bonusPoinAndTukarPoinWithBerhasilIsRejected() {
        val parsed = parse(
            "com.bca.mybca.omni.android",
            "BCA Poin",
            "Selamat, 5.000 bonus poin senilai Rp50.000 berhasil diterima! Tukar poin di aplikasi."
        )
        assertNull(parsed)
    }

    @Test
    fun t19_otpNotificationWithBerhasilAndRpIsRejected() {
        val parsed = parse(
            "id.co.bri.brimo",
            "Kode Keamanan",
            "OTP 882190 untuk pembayaran Rp250.000 berhasil dikirim. Jangan bagikan ke siapapun."
        )
        assertNull(parsed)
    }

    @Test
    fun t20_loginAlertFromNewDeviceWithAmountMentionIsRejected() {
        val parsed = parse(
            "com.jago.digitalBanking",
            "Keamanan Akun",
            "Login berhasil dari perangkat baru. Batas transfer harian Rp50.000.000 aktif."
        )
        assertNull(parsed)
    }

    @Test
    fun t21_eStatementTersediaIsRejected() {
        val parsed = parse(
            "com.bca.mybca.omni.android",
            "myBCA",
            "E-statement tersedia untuk kartu kredit Anda total Rp2.450.000."
        )
        assertNull(parsed)
    }

    @Test
    fun t22_billDueDateReminderIsRejected() {
        val parsed = parse(
            "id.bni.wondr",
            "Pengingat Tagihan",
            "Tagihan akan jatuh tempo sebesar Rp850.000. Segera bayar sebelum denda!"
        )
        assertNull(parsed)
    }

    @Test
    fun t23_cicilan0PercentAndMaintenanceWithRpAreRejected() {
        assertNull(
            parse(
                "ovo.id",
                "Cicilan 0%",
                "Ajukan sekarang! Cicilan 0% bunga mulai 0% hingga Rp15.000.000, syarat & ketentuan berlaku."
            )
        )
        assertNull(
            parse(
                "id.co.bankbkemobile.digitalbank",
                "Pemeliharaan Sistem",
                "Maintenance sistem berhasil dijadwalkan. Transaksi di atas Rp10.000.000 diproses setelah selesai."
            )
        )
    }

    // --- Tier 2 CaptureAiFilter.parseVerdict & Account Invariant Tests ---

    @Test
    fun t24_parseVerdictHandlesValidTransactionJson() {
        val raw = """
            {
              "verdict": "TRANSACTION",
              "kind": "Expense",
              "amount": 35000,
              "merchant": "Kopi Kenangan",
              "category": "Food & Dining",
              "suggested_account": "GoPay",
              "reason": "Pembayaran QRIS selesai"
            }
        """.trimIndent()
        val result = CaptureAiFilter.parseVerdict(
            rawJson = raw,
            accounts = accounts,
            categories = categories,
            evidenceText = "Pembayaran QRIS Rp35.000 di Kopi Kenangan pakai GoPay berhasil",
            bindingAccountId = ""
        )
        assertEquals(CaptureAiVerdict.TRANSACTION, result.verdict)
        assertEquals("Expense", result.kind)
        assertEquals(3_500_000L, result.amount)
        assertEquals("Kopi Kenangan", result.merchant)
        assertEquals("Food & Dining", result.category)
        assertEquals("wallet", result.suggestedAccountId)
    }

    @Test
    fun t25_parseVerdictHandlesPromoAndClearsTransactionFields() {
        val raw = """{"verdict":"PROMO_OR_NOISE","kind":"Expense","amount":50000,"merchant":"Promo","category":"Shopping","suggested_account":"GoPay","reason":"Penawaran voucher diskon"}"""
        val result = CaptureAiFilter.parseVerdict(
            rawJson = raw,
            accounts = accounts,
            categories = categories,
            evidenceText = "Voucher diskon Rp50.000 pakai GoPay",
            bindingAccountId = "wallet"
        )
        assertEquals(CaptureAiVerdict.PROMO_OR_NOISE, result.verdict)
        assertEquals("", result.kind)
        assertEquals(0L, result.amount)
        assertEquals("", result.merchant)
        assertEquals("", result.category)
        assertEquals("", result.suggestedAccountId)
        assertEquals("Penawaran voucher diskon", result.reason)
    }

    @Test
    fun t26_parseVerdictHandlesMarkdownCodeFenceAndRounding() {
        val raw = """
            Berikut hasil klasifikasi:
            ```json
            {"verdict":"TRANSACTION","kind":"expense","amount":45250.6,"merchant":"Bakmi GM","category":"food & dining","suggested_account":"","reason":"QRIS payment"}
            ```
        """.trimIndent()
        val result = CaptureAiFilter.parseVerdict(
            rawJson = raw,
            accounts = accounts,
            categories = categories,
            evidenceText = "Transaksi QRIS di Bakmi GM Rp45.250",
            bindingAccountId = ""
        )
        assertEquals(CaptureAiVerdict.TRANSACTION, result.verdict)
        assertEquals("Expense", result.kind)
        assertEquals(4_525_100L, result.amount)
        assertEquals("Bakmi GM", result.merchant)
        assertEquals("Food & Dining", result.category)
    }

    @Test
    fun t27_parseVerdictFallsBackToUncertainOnMalformedOutputAndUnknownCategory() {
        val garbage = CaptureAiFilter.parseVerdict(
            rawJson = "Maaf saya tidak yakin ini transaksi apa.",
            accounts = accounts,
            categories = categories,
            evidenceText = "Notifikasi Rp10.000",
            bindingAccountId = ""
        )
        assertEquals(CaptureAiVerdict.UNCERTAIN, garbage.verdict)

        val badCat = CaptureAiFilter.parseVerdict(
            rawJson = """{"verdict":"TRANSACTION","kind":"Expense","amount":15000,"merchant":"Toko A","category":"FakeCategory","suggested_account":"","reason":"ok"}""",
            accounts = accounts,
            categories = categories,
            evidenceText = "Pembayaran Rp15.000 di Toko A",
            bindingAccountId = ""
        )
        assertEquals("", badCat.category)
    }

    @Test
    fun t28_strictAccountInvariantRejectsPackageOnlyGuessesAndAcceptsEvidenceOrBound() {
        // 1. Package-only guess ("BCA" / "acc-bca" not in evidenceText, no binding) -> MUST BE REJECTED ("")
        val blindGuess = CaptureAiFilter.parseVerdict(
            rawJson = """{"verdict":"TRANSACTION","kind":"Expense","amount":35000,"merchant":"Kopi Kenangan","category":"Food & Dining","suggested_account":"BCA","reason":"ok"}""",
            accounts = accounts,
            categories = categories,
            evidenceText = "Pembayaran QRIS Rp35.000 di Kopi Kenangan berhasil",
            bindingAccountId = ""
        )
        assertEquals("", blindGuess.suggestedAccountId)

        // 2. Package ID directly in suggested_account -> MUST BE REJECTED ("")
        val packageGuess = CaptureAiFilter.parseVerdict(
            rawJson = """{"verdict":"TRANSACTION","kind":"Expense","amount":35000,"merchant":"Kopi Kenangan","category":"Food & Dining","suggested_account":"com.bca.mybca.omni.android","reason":"ok"}""",
            accounts = accounts,
            categories = categories,
            evidenceText = "Pembayaran QRIS Rp35.000 di Kopi Kenangan berhasil",
            bindingAccountId = ""
        )
        assertEquals("", packageGuess.suggestedAccountId)

        // 3. Literal provider name in evidenceText ("Bank Jago") -> ACCEPTED ("jago")
        val providerInEvidence = CaptureAiFilter.parseVerdict(
            rawJson = """{"verdict":"TRANSACTION","kind":"Expense","amount":125000,"merchant":"Tokopedia","category":"Shopping","suggested_account":"Bank Jago","reason":"ok"}""",
            accounts = accounts,
            categories = categories,
            evidenceText = "Transaksi debit Bank Jago Rp125.000 di Tokopedia berhasil",
            bindingAccountId = ""
        )
        assertEquals("jago", providerInEvidence.suggestedAccountId)

        // 4. Explicit user bindingAccountId -> ACCEPTED ("acc-bca")
        val explicitBinding = CaptureAiFilter.parseVerdict(
            rawJson = """{"verdict":"TRANSACTION","kind":"Expense","amount":35000,"merchant":"Kopi Kenangan","category":"Food & Dining","suggested_account":"acc-bca","reason":"ok"}""",
            accounts = accounts,
            categories = categories,
            evidenceText = "Pembayaran QRIS Rp35.000 di Kopi Kenangan berhasil",
            bindingAccountId = "acc-bca"
        )
        assertEquals("acc-bca", explicitBinding.suggestedAccountId)
    }

    @Test
    fun t29_buildPromptAndExpandedCaptureSourcesContainRequiredEntries() {
        val (system, user) = CaptureAiFilter.buildPrompt(
            candidateText = "Pembayaran QRIS Rp35.000 di Kopi Kenangan berhasil",
            sourceLabel = "myBCA",
            accounts = accounts,
            categories = categories,
            bindingAccountId = ""
        )
        assertTrue(system.contains("PROMO_OR_NOISE"))
        assertTrue(system.contains("suggested_account"))
        assertTrue(user.contains("myBCA"))
        assertTrue(user.contains("Food & Dining"))

        assertEquals("BRImo", CaptureSources.known["id.co.bri.brimo"])
        assertEquals("OVO", CaptureSources.known["ovo.id"])
        assertEquals("SeaBank", CaptureSources.known["id.co.bankbkemobile.digitalbank"])
        assertEquals("blu by BCA", CaptureSources.known["com.bcadigital.blu"])
        assertEquals("Jenius", CaptureSources.known["com.btpn.dc"])
        assertEquals("myBCA", CaptureSources.known["com.bca.mybca.omni.android"])
    }

    @Test
    fun t30_needsAiTriageSkipsClearTier1Transactions() {
        val clearExpense = CaptureCandidate(
            id = "c-clear-1",
            state = "NEEDS_REVIEW",
            payload = "{}",
            reason = "",
            createdAt = 1000L,
            updatedAt = 1000L
        )
        val expenseEntry = Entry(
            id = "e-1",
            type = "Expense",
            amount = 3_500_000L,
            merchant = "Kopi Kenangan"
        )
        assertFalse(
            CaptureAiFilter.needsAiTriage(
                candidate = clearExpense,
                entry = expenseEntry,
                evidenceText = "Pembayaran QRIS Rp35.000 di Kopi Kenangan berhasil"
            )
        )

        val transferEntry = Entry(
            id = "e-2",
            type = "Transfer",
            amount = 120_000_000L,
            merchant = "BANK JAGO - Rina"
        )
        assertFalse(
            CaptureAiFilter.needsAiTriage(
                candidate = clearExpense,
                entry = transferEntry,
                evidenceText = "Transfer Rp1.200.000 ke BANK JAGO - Rina berhasil"
            )
        )

        val pointCoffeeEntry = Entry(
            id = "e-3",
            type = "Expense",
            amount = 2_500_000L,
            merchant = "Point Coffee"
        )
        assertFalse(
            CaptureAiFilter.needsAiTriage(
                candidate = clearExpense,
                entry = pointCoffeeEntry,
                evidenceText = "Pembayaran QRIS Rp25.000 di Point Coffee berhasil"
            )
        )
    }

    @Test
    fun t31_needsAiTriageFlagsAmbiguousUnknownAndBorderlinePromo() {
        val clearEntry = Entry(id = "e-ok", type = "Expense", amount = 5_000_000L, merchant = "Toko Maju")
        val needsReview = CaptureCandidate(id = "c1", state = "NEEDS_REVIEW", payload = "{}", createdAt = 1000L, updatedAt = 1000L)

        assertTrue(CaptureAiFilter.needsAiTriage(needsReview.copy(state = "CONFLICT"), clearEntry, "Transaksi Rp50.000"))
        assertTrue(CaptureAiFilter.needsAiTriage(needsReview, null, "Transaksi Rp50.000"))
        assertTrue(CaptureAiFilter.needsAiTriage(needsReview, clearEntry.copy(type = "Unknown"), "Transaksi Rp50.000"))
        assertTrue(CaptureAiFilter.needsAiTriage(needsReview, clearEntry.copy(amount = 0L), "Pembayaran di Toko Maju"))
        assertTrue(CaptureAiFilter.needsAiTriage(needsReview, clearEntry.copy(merchant = "A"), "Pembayaran Rp50.000"))
        assertTrue(CaptureAiFilter.needsAiTriage(needsReview, clearEntry.copy(merchant = "Pembayaran"), "Pembayaran Rp50.000"))
        assertTrue(
            CaptureAiFilter.needsAiTriage(
                needsReview.copy(reason = "Transaction type is unconfirmed"),
                clearEntry,
                "Mutasi Rp50.000"
            )
        )
        assertTrue(
            CaptureAiFilter.needsAiTriage(
                needsReview,
                clearEntry,
                "Cashback hingga Rp25.000 untuk transaksi hari ini"
            )
        )
        assertTrue(
            CaptureAiFilter.needsAiTriage(
                needsReview,
                clearEntry,
                "Tagihan akan jatuh tempo Rp850.000 segera bayar"
            )
        )
        assertTrue(
            CaptureAiFilter.needsAiTriage(
                needsReview,
                clearEntry,
                "Cicilan 0% hingga Rp10.000.000 S&K berlaku"
            )
        )
    }

    @Test
    fun t32_buildBatchPromptIsCompactAndNumbered() {
        val longText = "Pembayaran QRIS di Merchant Sangat Panjang " + "x".repeat(200)
        val items = listOf(
            BatchTriageItem(1, "cand-1", "myBCA", longText, ""),
            BatchTriageItem(2, "cand-2", "GoPay", "Voucher diskon Rp20.000\nberhasil diklaim!", "wallet")
        )
        val (system, user) = CaptureAiFilter.buildBatchPrompt(items, categories)

        val wordCount = system.trim().split(Regex("\\s+")).size
        assertTrue("Expected compact system prompt (~60 words), got $wordCount", wordCount <= 80)
        assertTrue(system.contains("#N|PROMO|"))
        assertTrue(system.contains("#N|TX|"))
        assertTrue(system.contains("#N|UNSURE|"))

        assertTrue(user.contains("Food & Dining"))
        assertTrue(user.contains("#1 [myBCA] "))
        assertTrue(user.contains("#2 [GoPay] Voucher diskon Rp20.000 berhasil diklaim!"))
        val line1 = user.lines().first { it.startsWith("#1 ") }
        assertTrue(line1.removePrefix("#1 [myBCA] ").length <= 160)
    }

    @Test
    fun t33_parseBatchVerdictsHandlesMixedTxPromoUnsureAndMalformedLines() {
        val items = listOf(
            BatchTriageItem(1, "c1", "myBCA", "Pembayaran QRIS Rp35.000 di Kopi Kenangan.", ""),
            BatchTriageItem(2, "c2", "GoPay", "Voucher diskon Rp25.000 berhasil dibuka", "wallet"),
            BatchTriageItem(3, "c3", "SeaBank", "Mutasi Rp100.000", ""),
            BatchTriageItem(4, "c4", "GoPay", "Pembayaran Rp32.000 di Chatime pakai GoPay", ""),
            BatchTriageItem(5, "c5", "BCA", "Transfer Rp500.000 ke Budi", "acc-bca")
        )
        val rawOutput = """
            ```
            - #1 | TX | Expense | Food & Dining | Kopi Kenangan!
            * #2 | PROMO | Penawaran voucher diskon
            #3 | UNSURE | Keterangan kurang jelas
            #4 | TX | Expense | Food & Dining | Chatime
            #99 | TX | Expense | Shopping | Ghost
            malformed garbage line
            ```
        """.trimIndent()

        val verdicts = CaptureAiFilter.parseBatchVerdicts(rawOutput, items, accounts, categories)

        val v1 = verdicts.getValue("c1")
        assertEquals(CaptureAiVerdict.TRANSACTION, v1.verdict)
        assertEquals("Expense", v1.kind)
        assertEquals("Food & Dining", v1.category)
        assertEquals("Kopi Kenangan", v1.merchant)
        // Strict account invariant: myBCA sourceLabel without literal account in evidenceText -> ""
        assertEquals("", v1.suggestedAccountId)

        val v2 = verdicts.getValue("c2")
        assertEquals(CaptureAiVerdict.PROMO_OR_NOISE, v2.verdict)
        assertEquals("Penawaran voucher diskon", v2.reason)

        val v3 = verdicts.getValue("c3")
        assertEquals(CaptureAiVerdict.UNCERTAIN, v3.verdict)

        val v4 = verdicts.getValue("c4")
        assertEquals(CaptureAiVerdict.TRANSACTION, v4.verdict)
        // Literal "GoPay" in evidenceText -> "wallet"
        assertEquals("wallet", v4.suggestedAccountId)

        // Missing line #5 defaults to UNCERTAIN
        val v5 = verdicts.getValue("c5")
        assertEquals(CaptureAiVerdict.UNCERTAIN, v5.verdict)

        // Also test bindingAccountId accepted when TX line is present
        val boundVerdict = CaptureAiFilter.parseBatchVerdicts(
            "#5 | TX | Transfer | | Budi",
            listOf(items.last()),
            accounts,
            categories
        ).getValue("c5")
        assertEquals("acc-bca", boundVerdict.suggestedAccountId)
        assertEquals("", boundVerdict.category)
    }

    @Test
    fun t34_deterministicEnrichMapsCategoryAndPreservesAccountInvariant() {
        val rules = listOf(Rule(contains = "Susy", category = "Personal"))

        // 1. Rule takes priority over Finance.category keyword fallback
        val ruleMatched = CaptureAiFilter.deterministicEnrich(
            entry = Entry(type = "Expense", amount = 4_000_000L, merchant = "Kopi Susy"),
            evidenceText = "Pembayaran QRIS Rp40.000 di Kopi Susy",
            accounts = accounts,
            categories = categories,
            rules = rules,
            bindingAccountId = ""
        )
        assertEquals("Personal", ruleMatched.category)
        assertEquals("", ruleMatched.account)

        // 2. Finance.category fallback + literal account in evidenceText
        val keywordAndLiteralAccount = CaptureAiFilter.deterministicEnrich(
            entry = Entry(type = "Expense", amount = 3_500_000L, merchant = "Kopi Kenangan"),
            evidenceText = "Pembayaran QRIS Rp35.000 di Kopi Kenangan pakai GoPay",
            accounts = accounts,
            categories = categories,
            rules = rules,
            bindingAccountId = ""
        )
        assertEquals("Food & Dining", keywordAndLiteralAccount.category)
        assertEquals("wallet", keywordAndLiteralAccount.account)

        // 3. Binding account accepted when entry.account is blank
        val bound = CaptureAiFilter.deterministicEnrich(
            entry = Entry(type = "Expense", amount = 5_500_000L, merchant = "Bakmi GM"),
            evidenceText = "Transaksi QRIS Rp55.000 di Bakmi GM",
            accounts = accounts,
            categories = categories,
            rules = emptyList(),
            bindingAccountId = "acc-bca"
        )
        assertEquals("acc-bca", bound.account)

        // 4. Existing account preserved + Transfer category stays blank/unchanged
        val transfer = CaptureAiFilter.deterministicEnrich(
            entry = Entry(type = "Transfer", amount = 10_000_000L, merchant = "GoPay", account = "acc-bca", category = ""),
            evidenceText = "Top up Rp100.000 ke GoPay dari SeaBank",
            accounts = accounts,
            categories = categories,
            rules = rules,
            bindingAccountId = "wallet"
        )
        assertEquals("acc-bca", transfer.account)
        assertEquals("", transfer.category)

        // 5. Ambiguous multiple accounts in evidenceText -> ""
        val multiAccount = CaptureAiFilter.deterministicEnrich(
            entry = Entry(type = "Expense", amount = 2_000_000L, merchant = "Toko A"),
            evidenceText = "Pembayaran di Toko A via BCA atau GoPay",
            accounts = accounts,
            categories = categories,
            rules = emptyList(),
            bindingAccountId = ""
        )
        assertEquals("", multiAccount.account)
    }
}
