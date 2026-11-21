package com.ledgerai.personal

/**
 * Normalizes Indonesian and English spoken number phrases (including code-switching like
 * "seventy-five thousand" or "tiga puluh lima ribu") into plain numeric strings for
 * downstream financial amount parsing. Never fabricates an amount when no spoken number exists.
 */
internal object SpokenNumberNormalizer {
    private val idUnits = mapOf(
        "nol" to 0L,
        "satu" to 1L,
        "se" to 1L,
        "dua" to 2L,
        "tiga" to 3L,
        "empat" to 4L,
        "lima" to 5L,
        "enam" to 6L,
        "tujuh" to 7L,
        "delapan" to 8L,
        "sembilan" to 9L,
        "sepuluh" to 10L,
        "sebelas" to 11L,
        "seratus" to 100L,
        "seribu" to 1000L,
        "sejuta" to 1_000_000L
    )

    private val enUnits = mapOf(
        "zero" to 0L,
        "one" to 1L,
        "a" to 1L,
        "two" to 2L,
        "three" to 3L,
        "four" to 4L,
        "five" to 5L,
        "six" to 6L,
        "seven" to 7L,
        "eight" to 8L,
        "nine" to 9L,
        "ten" to 10L,
        "eleven" to 11L,
        "twelve" to 12L,
        "thirteen" to 13L,
        "fourteen" to 14L,
        "fifteen" to 15L,
        "sixteen" to 16L,
        "seventeen" to 17L,
        "eighteen" to 18L,
        "nineteen" to 19L,
        "twenty" to 20L,
        "thirty" to 30L,
        "forty" to 40L,
        "fourty" to 40L,
        "fifty" to 50L,
        "sixty" to 60L,
        "seventy" to 70L,
        "eighty" to 80L,
        "ninety" to 90L
    )

    private val scaleWords = setOf(
        "puluh", "belas", "ratus", "ribu", "ribuan", "juta", "jutaan", "miliar", "milyar",
        "hundred", "thousand", "million", "billion", "k", "rb", "jt"
    )

    private val idTokens = idUnits.keys + setOf("puluh", "belas", "ratus", "ribu", "ribuan", "juta", "jutaan", "miliar", "milyar", "setengah", "koma")
    private val enTokens = enUnits.keys + setOf("hundred", "thousand", "million", "billion")

    private val halfRegex = Regex("(?i)\\bsetengah\\s+(ribu|juta|miliar|milyar)\\b")

    /** Replaces standalone spoken-number sequences with integer digit tokens (rupiah), leaving words around them intact. */
    fun normalize(input: String): String {
        if (input.isBlank()) return input
        // Fast handle "setengah juta" / "setengah ribu" before compound token pass
        var working = halfRegex.replace(input) { m ->
            when (m.groupValues[1].lowercase()) {
                "juta" -> "500000"
                "ribu" -> "500"
                "miliar", "milyar" -> "500000000"
                else -> m.value
            }
        }
        // Handle hybrid digits + multiplier word already supported (e.g. "75 thousand" -> "75000", "1.5 juta" left for Money/AgentLanguage)
        working = Regex("(?i)(?<![\\d.])(\\d{1,4})\\s+(hundred|thousand|million)\\b").replace(working) { m ->
            val base = m.groupValues[1].toLongOrNull() ?: return@replace m.value
            val mult = when (m.groupValues[2].lowercase()) {
                "hundred" -> 100L
                "thousand" -> 1000L
                "million" -> 1_000_000L
                else -> 1L
            }
            (base * mult).toString()
        }

        // Tokenize preserving whitespace & punctuation outside word spans
        val tokenRegex = Regex("[A-Za-z]+(?:-[A-Za-z]+)*|\\d+(?:[.,]\\d+)*|\\S+")
        val matches = tokenRegex.findAll(working).toList()
        if (matches.isEmpty()) return working

        val out = StringBuilder()
        var cursor = 0
        var i = 0
        while (i < matches.size) {
            val subTokens = splitHyphen(matches[i].value)
            val startLang = detectLang(subTokens)
            val prevIsNumber = i > 0 && Regex("\\d").containsMatchIn(matches[i - 1].value) &&
                working.substring(matches[i - 1].range.last + 1, matches[i].range.first).isBlank()
            if (prevIsNumber || startLang == null || (subTokens.size == 1 && (subTokens[0].lowercase() == "a" || subTokens[0].lowercase() in scaleWords))) {
                i++
                continue
            }
            // Collect contiguous spoken number words (allow "and" only inside English phrase)
            var j = i
            val collected = mutableListOf<String>()
            var sawMagnitudeOrMulti = subTokens.size > 1 || subTokens.any { it.lowercase() in idUnits && idUnits[it.lowercase()]!! >= 100L }
            while (j < matches.size) {
                val raw = matches[j].value
                val lowerParts = splitHyphen(raw).map { it.lowercase() }
                // Require only whitespace between tokens in a phrase
                if (j > i) {
                    val gap = working.substring(matches[j - 1].range.last + 1, matches[j].range.first)
                    if (!gap.isBlank()) break
                }
                val ok = if (lowerParts.size == 1 && lowerParts[0] == "and" && j > i && j + 1 < matches.size) {
                    splitHyphen(matches[j + 1].value).any { it.lowercase() in enTokens }
                } else {
                    lowerParts.all { it in idTokens || it in enTokens }
                }
                if (!ok) break
                if (lowerParts.any { it in scaleWords || it in idUnits && (idUnits[it] ?: 0L) >= 100L || it in enUnits && (enUnits[it] ?: 0L) >= 20L }) {
                    sawMagnitudeOrMulti = true
                }
                collected.addAll(lowerParts.filter { it != "and" })
                j++
            }

            // Avoid mutating single standalone "one" / "satu" in prose unless magnitude >= 2 tokens or clear number
            val parsed = if (collected.size >= 2 || sawMagnitudeOrMulti) parsePhrase(collected) else null
            if (parsed != null && parsed > 0L) {
                // Trim trailing currency word "rupiah" only? Keep "rupiah" intact, replace spoken number words only.
                out.append(working, cursor, matches[i].range.first)
                out.append(parsed.toString())
                cursor = matches[j - 1].range.last + 1
                i = j
            } else {
                i++
            }
        }
        if (cursor == 0) return working
        out.append(working, cursor, working.length)
        return out.toString()
    }

    private fun splitHyphen(token: String): List<String> =
        token.split('-').filter { it.isNotBlank() }

    private fun detectLang(parts: List<String>): String? {
        val lowers = parts.map { it.lowercase() }
        return when {
            lowers.all { it in idTokens } -> "id"
            lowers.all { it in enTokens } -> "en"
            else -> null
        }
    }

    /** Parses mixed/pure Indonesian & English spoken number word lists into whole integer units. */
    fun parsePhrase(tokens: List<String>): Long? {
        if (tokens.isEmpty()) return null
        var total = 0L
        var group = 0L
        var anyNumberWord = false

        for (w in tokens) {
            when (w) {
                "sejuta" -> {
                    total += (if (group > 0L) group else 1L) * 1_000_000L
                    group = 0L
                    anyNumberWord = true
                }
                "seribu" -> {
                    total += 1000L
                    group = 0L
                    anyNumberWord = true
                }
                "seratus" -> {
                    group += 100L
                    anyNumberWord = true
                }
                "puluh" -> {
                    if (group == 0L) return null
                    val units = group % 10L
                    val base = group - units
                    group = base + (if (units == 0L) 10L else units * 10L)
                    anyNumberWord = true
                }
                "belas" -> {
                    if (group !in 1L..9L) return null
                    group += 10L
                    anyNumberWord = true
                }
                "ratus", "hundred" -> {
                    if (group == 0L) return null
                    group *= 100L
                    anyNumberWord = true
                }
                "ribu", "ribuan", "thousand", "k", "rb" -> {
                    if (group == 0L) return null
                    total += group * 1000L
                    group = 0L
                    anyNumberWord = true
                }
                "juta", "jutaan", "million", "jt" -> {
                    if (group == 0L) return null
                    total += group * 1_000_000L
                    group = 0L
                    anyNumberWord = true
                }
                "miliar", "milyar", "billion" -> {
                    if (group == 0L) return null
                    total += group * 1_000_000_000L
                    group = 0L
                    anyNumberWord = true
                }
                else -> {
                    val v = idUnits[w] ?: enUnits[w] ?: return null
                    group += v
                    anyNumberWord = true
                }
            }
        }
        if (!anyNumberWord) return null
        val result = total + group
        return result.takeIf { it > 0L && it <= Money.MAX / 100L }
    }
}
