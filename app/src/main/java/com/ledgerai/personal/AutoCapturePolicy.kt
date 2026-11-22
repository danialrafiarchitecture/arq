package com.ledgerai.personal

import java.math.BigDecimal
import java.math.RoundingMode
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId

object CaptureHash {
    fun of(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray())
            .joinToString("") { "%02x".format(it) }
}

data class CapturedEvent(
    val source: String,
    val key: String,
    val posted: Long,
    val title: String,
    val text: String
)

data class ParsedCapture(
    val kind: String,
    val amount: Long,
    val currency: String,
    val merchant: String,
    val reference: String,
    val status: String,
    val method: String,
    val pattern: String = "v1",
    val reason: String = ""
)

object CaptureParser {
    private val sensitive = Regex(
        "(?i)\\b(otp|one.time.password|verification code|kode (?:verifikasi|otp|keamanan)|security code|password|kata sandi|pin|cvv|cvc)\\b"
    )
    private val failureWords = Regex(
        "(?i)\\b(gagal|tidak berhasil|belum berhasil|unsuccessful|not successful|declined|ditolak|failed|cancelled|canceled|dibatalkan)\\b"
    )
    private val promoWords = Regex(
        "(?i)\\b(promo|cashback hingga|diskon|voucher gratis|promo voucher|klaim voucher|penawaran|nikmati promo|dapatkan promo|bonus poin)\\b"
    )
    private val balanceClauseRegex = Regex(
        "(?i)(?:,|\\.|;)?\\s*(?:sisa\\s+saldo|saldo\\s+(?:anda|tersedia|akhir|rekening|efektif)?|remaining\\s+balance|available\\s+balance)\\s*[:=-]?\\s*(?:IDR\\s+)?(?:Rp\\.?|IDR|USD|EUR)?\\s*[0-9][0-9.,]*"
    )
    private val prefixMoneyRegex = Regex(
        "(?i)(?:IDR\\s+)?(Rp\\.?|IDR|USD|EUR)\\s*([0-9][0-9.,]*(?:\\s*(?:rb|ribu|jt|juta|k)\\b)?)"
    )
    private val suffixMoneyRegex = Regex(
        "(?i)\\b([0-9][0-9.,]*(?:\\s*(?:rb|ribu|jt|juta|k)\\b)?)\\s+(IDR|USD|EUR)\\b"
    )

    fun parse(event: CapturedEvent): ParsedCapture? = diagnose(event).first

    fun diagnose(event: CapturedEvent): Pair<ParsedCapture?, String> {
        val raw = (event.title + " " + event.text).take(4096).replace(Regex("\\s+"), " ").trim()
        if (raw.isBlank() || sensitive.containsMatchIn(raw) || raw.contains("content hidden", true)) {
            return null to "Empty or sensitive content"
        }
        val lower = raw.lowercase()
        if (failureWords.containsMatchIn(lower)) return null to "Failure notification"

        val textCompletedSuccess = Regex(
            "(?i)\\b(berhasil|sukses|successful|completed|diterima|received|terdebet|terkirim|mutasi debit|mutasi debet|debet|mutasi kredit|pemindahbukuan)\\b"
        ).containsMatchIn(event.text.lowercase())
        if (promoWords.containsMatchIn(lower) && !textCompletedSuccess) {
            return null to "Promotional notification"
        }

        // Strip remaining-balance clauses so "Sisa saldo Rp5.000.000" does not make the transaction amount ambiguous.
        val transactionText = balanceClauseRegex.replace(raw, " ").trim()

        val prefixMatches = prefixMoneyRegex.findAll(transactionText).map {
            Triple(it.groupValues[1], it.groupValues[2], it.range.first)
        }.toList()
        val suffixMatches = suffixMoneyRegex.findAll(transactionText).mapNotNull { m ->
            val overlap = prefixMatches.any { m.range.first <= it.third && m.range.last >= it.third }
            if (overlap) null else Triple(m.groupValues[2], m.groupValues[1], m.range.first)
        }.toList()

        val moneyMatches = (prefixMatches + suffixMatches).sortedBy { it.third }
        if (moneyMatches.isEmpty()) return null to "No monetary amount"

        val normalizedCurrencies = moneyMatches.map { (cur, _, _) ->
            cur.uppercase().let { if (it.startsWith("RP")) "IDR" else it }
        }
        val currency = normalizedCurrencies.first()
        val mixedCurrencies = normalizedCurrencies.distinct().size > 1

        val amounts = moneyMatches.mapNotNull { (cur, rawNum, _) ->
            parseMonetary(cur, rawNum, currency)
        }.distinct()

        val amount = amounts.singleOrNull()?.takeUnless { mixedCurrencies }?.takeIf { it in 1..Money.MAX } ?: 0L

        val incomingPattern = Regex(
            "(?i)\\b(uang masuk|dana masuk|kredit masuk|mutasi kredit|kredit rekening|masuk rekening|transfer masuk|transfer diterima|masuk ke rekening|dana diterima|pembayaran diterima|setoran|received from|diterima dari)\\b"
        )
        val kind = when {
            Regex("(?i)\\b(refund|pengembalian|dikembalikan|reversal)\\b").containsMatchIn(lower) -> "Refund"
            incomingPattern.containsMatchIn(lower) ||
                (Regex("(?i)\\b(diterima|received)\\b").containsMatchIn(lower) &&
                    !Regex("(?i)\\b(bayar|pembayaran|payment|debit|debet|qris)\\b").containsMatchIn(lower)) -> "Income"
            Regex("(?i)\\b(pembayaran qris|transaksi qris|qris payment)\\b").containsMatchIn(lower) -> "Expense"
            Regex("(?i)\\b(top.?up|isi saldo|transfer|pemindahbukuan|bi-?fast|withdraw|tarik tunai|penarikan|kirim dana|kirim uang)\\b").containsMatchIn(lower) -> "Transfer"
            Regex("(?i)\\b(bayar|pembayaran|pembelian|payment|debit|debet|mutasi debit|mutasi debet|autodebit|dana keluar|mutasi keluar|dibayar|terbayar|purchase|belanja|qris|paid|deducted|terpotong|terdebet|tagihan|virtual account|va|flazz)\\b").containsMatchIn(lower) -> "Expense"
            Regex("(?i)\\btransaksi\\b.{0,80}\\b(?:di|ke|at|pada)\\b").containsMatchIn(lower) -> "Expense"
            else -> "Unknown"
        }

        val status = when {
            Regex("(?i)\\b(pending|diproses|menunggu|processing)\\b").containsMatchIn(lower) -> "PENDING"
            Regex("(?i)\\b(berhasil|sukses|successful|completed|received|diterima|terdebet|terkirim|mutasi debet|mutasi kredit)\\b").containsMatchIn(lower) -> "SUCCESS"
            else -> "UNCONFIRMED"
        }

        val reference = Regex(
            "(?i)\\b(?:no\\.?\\s*ref(?:erensi)?|ref(?:erence|erensi)?|rrn|transaction id|id transaksi|kode ref(?:erensi)?)\\s*(?:[:#]|\\s)\\s*([a-z0-9][a-z0-9_-]{3,63})"
        ).find(raw)?.groupValues?.get(1).orEmpty()

        val rawMerchant = Regex(
            "(?i)\\b(?:di|ke|at|to|dari|from|merchant|penerima|tujuan|pada merchant|pada(?!\\s+(?:\\d|tanggal|pukul|jam)))\\s+([^;\\n]+?)(?=\\s+(?:sebesar|senilai|sejumlah|berhasil|sukses|successful|completed|pending|processing|diproses|menunggu|melalui|via|menggunakan|no\\.?\\s*ref|ref(?:erence|erensi)?|rrn|pada\\s+\\d|on\\s+\\d|tanggal|sisa\\s+saldo|saldo\\b)|[;,.]\\s*(?:sebesar|sejumlah|no\\.?\\s*ref|ref|sisa|saldo)|$)"
        ).find(transactionText)?.groupValues?.get(1)?.trim().orEmpty()

        val merchant = sanitizeMerchant(rawMerchant)

        val reason = when {
            kind == "Unknown" -> "Transaction type is unconfirmed"
            amount == 0L -> "Amount is ambiguous"
            currency != "IDR" -> "Convert to IDR before saving"
            status != "SUCCESS" -> "Payment completion is unconfirmed"
            merchant.isBlank() -> "Merchant is unconfirmed"
            else -> ""
        }
        val method = when {
            lower.contains("qris") -> "QRIS"
            Regex("(?i)bi-?fast").containsMatchIn(lower) -> "BI-FAST"
            else -> "Notification"
        }
        return ParsedCapture(kind, amount, currency, merchant, reference, status, method, pattern = "v2", reason = reason) to "Captured"
    }

    private fun sanitizeMerchant(raw: String): String {
        if (raw.isBlank()) return ""
        val withoutAccountTail = raw
            .replace(Regex("(?i)\\s+(?:rekening|rek\\.?|no\\.?\\s*rek\\.?|acc(?:ount)?)\\s*[•*xX0-9-]+$"), "")
            .replace(Regex("\\s*[•*]{2,}[0-9]{2,6}$"), "")
            .trim()
            .trimEnd('.', ',', ';')
            .take(100)
        if (withoutAccountTail.isBlank()) return ""
        // If only digits remain (like pure account numbers or phone numbers), keep unconfirmed.
        if (Regex("^[0-9\\s\\-.*•]+$").matches(withoutAccountTail)) return ""
        if (Regex("\\b[0-9]{8,}\\b").containsMatchIn(withoutAccountTail)) return ""
        return withoutAccountTail
    }

    private fun parseMonetary(rawCurrency: String, rawNum: String, targetCurrency: String): Long? = runCatching {
        val clean = rawNum
            .replace(Regex(",\\s*-$"), "")
            .trimEnd('-', '.', ',')
            .replace(" ", "")
        when {
            rawCurrency.equals("IDR", true) && clean.contains('.') && clean.contains(',') &&
                clean.lastIndexOf('.') > clean.lastIndexOf(',') -> {
                // e.g. IDR 45,000.00
                clean.replace(",", "").toBigDecimal().movePointRight(2)
                    .setScale(0, RoundingMode.UNNECESSARY).longValueExact()
            }
            Regex("^\\d{1,3}(,\\d{3})+$").matches(clean) -> {
                // English comma-grouped integer e.g. IDR 50,000
                clean.replace(",", "").toBigDecimal().movePointRight(2)
                    .setScale(0, RoundingMode.UNNECESSARY).longValueExact()
            }
            !clean.contains(',') && Regex("^\\d+\\.\\d{2}$").matches(clean) -> {
                // Dot decimal with exactly 2 fractional digits e.g. IDR 500.00
                clean.toBigDecimal().movePointRight(2)
                    .setScale(0, RoundingMode.UNNECESSARY).longValueExact()
            }
            targetCurrency != "IDR" -> {
                clean.replace(",", "").toBigDecimal().movePointRight(2)
                    .setScale(0, RoundingMode.UNNECESSARY).longValueExact()
            }
            else -> Money.parse(clean)
        }
    }.getOrNull()
}

object CaptureMatching {
    internal fun normalizeReference(value: String): String =
        value.uppercase().filter { it.isLetterOrDigit() }

    /** Source identity is not account identity. Equal amounts/time never suffice. */
    fun exact(a: CaptureEvidence, b: CaptureEvidence): Boolean {
        val refA = normalizeReference(a.reference)
        val refB = normalizeReference(b.reference)
        return a.amount > 0 &&
            a.amount == b.amount &&
            a.currency == b.currency &&
            a.kind == b.kind &&
            refA.isNotBlank() &&
            refA == refB &&
            a.referenceScope == b.referenceScope &&
            a.account.isNotBlank() &&
            a.account == b.account &&
            a.destination == b.destination &&
            (a.merchant.isBlank() || b.merchant.isBlank() || Taxonomy.normalized(a.merchant) == Taxonomy.normalized(b.merchant)) &&
            kotlin.math.abs(a.posted - b.posted) <= 24 * 60 * 60 * 1000L
    }

    fun conflict(a: CaptureEvidence, b: CaptureEvidence): Boolean {
        val refA = normalizeReference(a.reference)
        val refB = normalizeReference(b.reference)
        return refA.isNotBlank() &&
            refA == refB &&
            a.referenceScope == b.referenceScope &&
            (a.amount != b.amount || a.currency != b.currency || a.account != b.account || a.kind != b.kind)
    }

    fun date(epoch: Long): String =
        Instant.ofEpochMilli(epoch).atZone(ZoneId.systemDefault()).toLocalDate().toString()
}
