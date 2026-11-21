package com.ledgerai.personal

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Conservative offline suggestions. Ambiguous totals stay zero for manual review. */
object ReceiptParser {
    private val monthMap = mapOf(
        "jan" to 1, "januari" to 1, "january" to 1,
        "feb" to 2, "februari" to 2, "february" to 2,
        "mar" to 3, "maret" to 3, "march" to 3,
        "apr" to 4, "april" to 4,
        "mei" to 5, "may" to 5,
        "jun" to 6, "juni" to 6, "june" to 6,
        "jul" to 7, "juli" to 7, "july" to 7,
        "agu" to 8, "ags" to 8, "agustus" to 8, "aug" to 8, "august" to 8,
        "sep" to 9, "sept" to 9, "september" to 9,
        "okt" to 10, "oktober" to 10, "oct" to 10, "october" to 10,
        "nov" to 11, "november" to 11,
        "des" to 12, "desember" to 12, "dec" to 12, "december" to 12
    )

    fun parse(text: String, account: String, rules: List<Rule>): Entry {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val totals = lines.filter {
            Regex("(?i)\\b(grand total|total bayar|total belanja|total tagihan|total payment|jumlah bayar|amount due|total)\\b").containsMatchIn(it) &&
                !Regex("(?i)sub\\s*total|change|kembali|cash|tunai|hemat|diskon|discount|total item|total qty").containsMatchIn(it)
        }
        fun amounts(line: String) =
            Regex("(?:Rp\\.?\\s*)?\\d[\\d.,]*").findAll(line)
                .mapNotNull { runCatching { Money.parse(it.value.trimEnd('.', ',')) }.getOrNull() }
                .filter { it > 0 }.toList()

        val preferred = totals.filter {
            Regex("(?i)grand total|total bayar|total belanja|total tagihan|amount due").containsMatchIn(it)
        }.ifEmpty { totals }
        val candidates = preferred.mapNotNull { amounts(it).lastOrNull() }.distinct()
        val amount = candidates.singleOrNull() ?: 0L

        val extractedDate = extractDate(text)
        val date = extractedDate ?: LocalDate.now()

        val merchant = lines.firstOrNull { line ->
            !Regex("^[=\\-*_.#\\s]{3,}$").matches(line) &&
                !Regex("(?i)^(struk|receipt|nota|invoice|npwp|jl\\.|jalan|telp|phone)\\b").containsMatchIn(line) &&
                !Regex("^\\d{2}[/.-]\\d{2}[/.-]\\d{2,4}$").matches(line)
        }.orEmpty().take(120)

        val missing = buildList {
            if (account.isBlank()) add("payment account")
            if (extractedDate == null) add("date")
            if (amount == 0L) add("total")
        }
        return Entry(
            amount = amount,
            account = account,
            merchant = merchant,
            category = Finance.category(text, rules),
            date = date.toString(),
            method = "receipt_scan",
            note = "Review ${missing.joinToString()}; ${if (extractedDate == null) "date defaulted to today; " else ""}verify items, discounts, tax and payment method.\n" + text.take(3000)
        )
    }

    internal fun extractDate(text: String): LocalDate? {
        Regex("\\b(20\\d{2})-(\\d{2})-(\\d{2})\\b").find(text)?.value?.let { raw ->
            runCatching { return LocalDate.parse(raw) }
        }
        Regex("\\b(\\d{2})[/.-](\\d{2})[/.-](20\\d{2})\\b").find(text)?.value?.let { raw ->
            runCatching {
                return LocalDate.parse(raw.replace('.', '/').replace('-', '/'), DateTimeFormatter.ofPattern("dd/MM/uuuu"))
            }
        }
        Regex("\\b(\\d{2})[/.-](\\d{2})[/.-](\\d{2})\\b").find(text)?.let { m ->
            val dd = m.groupValues[1].toIntOrNull() ?: return@let
            val mm = m.groupValues[2].toIntOrNull() ?: return@let
            val yy = 2000 + (m.groupValues[3].toIntOrNull() ?: return@let)
            runCatching { return LocalDate.of(yy, mm, dd) }
        }
        Regex("(?i)\\b(\\d{1,2})\\s+([A-Za-z]+)\\s+(20\\d{2})\\b").find(text)?.let { m ->
            val dd = m.groupValues[1].toIntOrNull() ?: return@let
            val mm = monthMap[m.groupValues[2].lowercase(Locale.US)] ?: return@let
            val yy = m.groupValues[3].toIntOrNull() ?: return@let
            runCatching { return LocalDate.of(yy, mm, dd) }
        }
        return null
    }
}
