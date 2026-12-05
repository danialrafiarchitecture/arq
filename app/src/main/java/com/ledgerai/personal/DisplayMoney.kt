package com.ledgerai.personal

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

/** Whole-Rupiah presentation helper. Decimals are rounded HALF_UP on display. */
object DisplayMoney {
    fun format(value: Long): String {
        val rounded = BigDecimal.valueOf(value, 2).setScale(0, RoundingMode.HALF_UP)
        return "Rp." + NumberFormat.getNumberInstance(Locale("id", "ID")).apply {
            minimumFractionDigits = 0
            maximumFractionDigits = 0
        }.format(rounded)
    }

    /** Render canonical amounts after inference without decimal tails. */
    fun prose(text: String): String =
        Regex("(?i)Rp[.]?\\s*(-?[0-9]+(?:\\.[0-9]{3})*,[0-9]{2})(?![0-9])").replace(text) { match ->
            val raw = match.groupValues[1]
            val value = runCatching {
                Money.parse(raw.removePrefix("-")) * (if (raw.startsWith('-')) -1L else 1L)
            }.getOrNull()
            value?.let { format(it) } ?: match.value
        }
}
