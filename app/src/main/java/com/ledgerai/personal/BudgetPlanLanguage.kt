package com.ledgerai.personal

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.YearMonth

internal object BudgetPlanLanguage {
    private val money = Regex("(?i)(?:\\b(?:rp|idr)\\.?\\s*\\d[\\d.,]*(?:\\s*(?:ribu|rb|k|juta|jt|m)\\b)?|\\b\\d[\\d.,]*\\s*(?:ribu|rb|k|juta|jt|m)\\b|\\b\\d{1,3}(?:[.,]\\d{3})+\\b)")
    private val percentRegex = Regex("(?i)(\\d{1,3}(?:[.,]\\d+)?)\\s*(?:%|persen|percent)")
    private val months = Regex("(?i)\\b(1[0-2]|[1-9]|satu|dua|tiga|empat|lima|enam|tujuh|delapan|sembilan|sepuluh|sebelas|dua belas|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve)\\s+(?:bulan|months?)\\b")
    private val numberWords = listOf(
        setOf("satu", "one"), setOf("dua", "two"), setOf("tiga", "three"), setOf("empat", "four"),
        setOf("lima", "five"), setOf("enam", "six"), setOf("tujuh", "seven"), setOf("delapan", "eight"),
        setOf("sembilan", "nine"), setOf("sepuluh", "ten"), setOf("sebelas", "eleven"), setOf("dua belas", "twelve")
    )
    private val next = Regex("(?i)bulan depan|bulan mendatang|next month")
    private val current = Regex("(?i)untuk bulan ini|for this month|this month's budget|anggaran bulan ini")
    private val income = Regex("(?i)\\b(?:confirmed (?:monthly )?income|expect to receive|expected income|pemasukan (?:pasti|terkonfirmasi)|penghasilan (?:pasti|terkonfirmasi)|gaji pasti)\\b")
    private val savings = Regex("(?i)\\b(?:target (?:tabungan|nabung)|(?:saving|savings) target|set aside for savings|sisihkan untuk tabungan)\\b")
    private val edit = Regex("(?i)\\b(?:ubah|ganti|turunin|naikin|kurangi|tambahin|tambah|potong|pangkas|jadikan|set|change|make|bump|cut|lower|raise|adjust|reduce|increase)\\b")
    private val decreaseVerb = Regex("(?i)\\b(?:turunin|kurangi|potong|pangkas|cut|lower|reduce)\\b")
    private val increaseVerb = Regex("(?i)\\b(?:naikin|tambahin|tambah|bump|raise|increase)\\b")
    private val absoluteTargetMarker = Regex("(?i)\\b(?:jadi|menjadi|ke|to)\\b")
    private val unrelated = Regex("(?i)\\b(?:catat|record|logged|beli|bought|transfer|hapus|delete|cancel|batal)\\b")

    fun request(text: String, today: YearMonth, slots: Map<String,String?> = emptyMap()): BudgetPlanningRequest {
        val explicitMonth = Regex("20\\d{2}-(?:0[1-9]|1[0-2])").find(text)?.value?.let(YearMonth::parse)
        val month = when {
            explicitMonth != null -> explicitMonth
            next.containsMatchIn(text) -> today.plusMonths(1)
            current.containsMatchIn(text) -> today
            else -> slots["month"]?.takeIf { it.isNotBlank() }?.let(YearMonth::parse) ?: today.plusMonths(1)
        }
        val history = months.find(text)?.groupValues?.get(1)?.lowercase()?.let { value ->
            value.toIntOrNull() ?: (numberWords.indexOfFirst { value in it } + 1).takeIf { it > 0 }
        }?.coerceIn(1, 12) ?: slots["history_months"]?.takeIf(String::isNotBlank)?.let(String::toInt)?.coerceIn(1, 12) ?: 4
        return BudgetPlanningRequest(
            month,history,slots["scenario"]?.uppercase()?.let(BudgetScenario::valueOf) ?: scenario(text),
            expectedIncome=assumption(text,income,slots["expected_income"]),
            savingsTarget=assumption(text,savings,slots["savings_target"])
        )
    }

    fun scenario(text: String): BudgetScenario = when {
        Regex("(?i)savings.focused|fokus (?:nabung|tabung)|hemat maksimal").containsMatchIn(text) -> BudgetScenario.SAVINGS_FOCUSED
        Regex("(?i)conservative|konservatif|buffer|antisipasi").containsMatchIn(text) -> BudgetScenario.CONSERVATIVE
        else -> BudgetScenario.BALANCED
    }

    fun namedCategories(text: String,categories: List<Category>): Set<String> = matches(text,categories).mapTo(mutableSetOf()) { it.second }
    fun explicitAmounts(text: String): List<Long> = money.findAll(text).mapNotNull { parse(it.value) }.toList()
    fun explicitAmountSpans(text: String): List<IntRange> = money.findAll(text).map { it.range }.toList()
    fun hasAssumptions(text: String): Boolean = income.containsMatchIn(text) || savings.containsMatchIn(text)

    fun assumptionChanges(text: String): Pair<Long?,Long?>? {
        if (unrelated.containsMatchIn(text) || Regex("(?i)\\b(?:jangan|tidak|don't|do not|what if|kalau|misalnya)\\b").containsMatchIn(text)) return null
        val confirmed = assumption(text,income,null)
        val target = assumption(text,savings,null)
        return (confirmed to target).takeIf { confirmed != null || target != null }
    }

    fun revision(text: String, categories: List<Category>, plan: BudgetPlanProposal): Map<String,Long>? {
        if (!edit.containsMatchIn(text) || unrelated.containsMatchIn(text)) return null
        val found = matches(text, categories.filter { category -> plan.lines.any { it.key == category.key } })
        if (found.isEmpty() || found.map { it.second }.distinct().size != found.size) return null
        val clauseSep = Regex("(?i)(?:\\s*[,;]\\s*|\\s+(?:dan|and|lalu|terus|serta)\\s+)")
        val clauseBounds = buildList {
            var cursor = 0
            for (m in clauseSep.findAll(text)) {
                if (m.range.first > cursor) add(cursor to m.range.first)
                cursor = m.range.last + 1
            }
            if (cursor < text.length) add(cursor to text.length)
        }.ifEmpty { listOf(0 to text.length) }
        val leadingDecrease = decreaseVerb.containsMatchIn(text.substring(0, found.first().first.coerceAtLeast(0))) &&
            !increaseVerb.containsMatchIn(text.substring(0, found.first().first.coerceAtLeast(0)))
        val leadingIncrease = increaseVerb.containsMatchIn(text.substring(0, found.first().first.coerceAtLeast(0))) &&
            !decreaseVerb.containsMatchIn(text.substring(0, found.first().first.coerceAtLeast(0)))
        val lineMap = plan.lines.associateBy { it.key }
        val rows = found.mapIndexed { index, (offset, key) ->
            val segment = clauseBounds.firstOrNull { offset in it.first until it.second }
            val nextCatStart = found.getOrNull(index + 1)?.first ?: text.length
            val clauseStart = if (segment != null) maxOf(segment.first, if (index == 0) 0 else offset) else if (index == 0) 0 else offset
            val clauseEnd = minOf(segment?.second ?: text.length, nextCatStart)
            val clause = text.substring(clauseStart, clauseEnd)
            val clauseWindow = if (segment != null) text.substring(segment.first, minOf(segment.second, nextCatStart)) else clause
            val currentAmount = lineMap[key]?.amount ?: return null
            val pctMatch = percentRegex.find(clause)
            val amtMatch = explicitAmounts(clause).singleOrNull()
            val hasDecrease = decreaseVerb.containsMatchIn(clauseWindow) ||
                (!increaseVerb.containsMatchIn(clauseWindow) && leadingDecrease)
            val hasIncrease = increaseVerb.containsMatchIn(clauseWindow) ||
                (!decreaseVerb.containsMatchIn(clauseWindow) && leadingIncrease)
            val updated: Long? = when {
                pctMatch != null && amtMatch == null -> {
                    val pct = pctMatch.groupValues[1].replace(',', '.').toBigDecimalOrNull() ?: return null
                    if (pct <= BigDecimal.ZERO || pct > BigDecimal(100)) return null
                    val factor = when {
                        hasDecrease && !hasIncrease -> BigDecimal(100).subtract(pct)
                        hasIncrease && !hasDecrease -> BigDecimal(100).add(pct)
                        else -> return null
                    }
                    BigDecimal.valueOf(currentAmount)
                        .multiply(factor)
                        .divide(BigDecimal(100), 0, RoundingMode.HALF_UP)
                        .longValueExact()
                        .coerceIn(0L, Money.MAX)
                }
                amtMatch != null && !absoluteTargetMarker.containsMatchIn(clauseWindow) && hasDecrease && !hasIncrease -> {
                    if (amtMatch > currentAmount) null
                    else Math.subtractExact(currentAmount, amtMatch).coerceIn(0L, Money.MAX)
                }
                amtMatch != null && !absoluteTargetMarker.containsMatchIn(clauseWindow) && hasIncrease && !hasDecrease -> {
                    Math.addExact(currentAmount, amtMatch).coerceIn(0L, Money.MAX)
                }
                amtMatch != null && !Regex("(?i)\\b(?:by|sebesar)\\b").containsMatchIn(clauseWindow) -> amtMatch
                else -> null
            }
            if (updated == null) return null
            key to updated
        }
        return rows.toMap()
    }

    fun validateModelEdits(text: String,amounts: Map<String,Long>,categories: List<Category>,plan: BudgetPlanProposal) {
        val resolvedRevision = revision(text, categories, plan)
        if (resolvedRevision != null) {
            require(resolvedRevision == amounts) { "Keep each adjusted amount aligned with the requested change." }
            return
        }
        val literalValues = explicitAmounts(text)
        require(literalValues.isNotEmpty() && amounts.values.all { it in literalValues }) { "Use amounts explicitly stated by the user." }
        val named = namedCategories(text,categories)
        require(amounts.size == 1 && literalValues.size == 1 && named == amounts.keys &&
            !Regex("(?i)\\b(?:sebesar|by)\\b").containsMatchIn(text)) {
            "Ask which exact amount belongs to each category."
        }
    }

    private fun matches(text: String,categories: List<Category>): List<Pair<Int,String>> {
        val hits = categories.filter { !it.archived && it.group=="Expense" }.flatMap { c ->
            sequenceOf(c.name,UiCopy.categoryLabel(c.name,"id"),UiCopy.categoryLabel(c.name,"en")).filter { it.isNotBlank() }.distinct()
                .mapNotNull { Regex("(?i)(?<![\\p{L}])${Regex.escape(it)}(?![\\p{L}])").find(text)?.range?.first?.let { offset -> offset to c.key } }.toList()
        }.distinct()
        return hits.groupBy { it.first }.values.mapNotNull { it.singleOrNull() }.sortedBy { it.first }
    }

    private fun assumption(text: String, label: Regex, supplied: String?): Long? {
        val match = label.find(text)
        val value = match?.let {
            val suffix = text.substring(it.range.last+1).trimStart().take(64)
            val amount = money.find(suffix) ?: return@let null
            val prefix = suffix.substring(0,amount.range.first)
            val uncertain = Regex("(?i)\\b(?:maybe|might|if|sekitar|mungkin|kalau|belum|not)\\b")
            if (text.trimEnd().endsWith('?') || uncertain.containsMatchIn(prefix)) null
            else amount.value.takeIf { amount.range.first <= 20 && prefix.matches(Regex("(?i)[\\s:=]*(?:(?:is|of|sebesar|jadi|now|adalah|bulan ini|bulan depan|next month)[\\s:=]*)*")) }?.let(::parse)
        }
        if (!supplied.isNullOrBlank()) require(value != null && parse(supplied)==value) { "The assumption needs an explicit amount from the user." }
        return value
    }

    fun advisorySavingsTarget(text: String): Long? {
        val savingsAnchor = Regex("(?i)\\b(?:nabung|menabung|tabung|tabungan|sisihkan|save|saving|savings)\\b")
        val incomeAnchor = Regex("(?i)\\b(?:gaji|salary|income|pemasukan|penghasilan)\\b")
        for (m in money.findAll(text)) {
            val windowStart = (m.range.first - 40).coerceAtLeast(0)
            val before = text.substring(windowStart, m.range.first)
            val lastSavings = savingsAnchor.findAll(before).lastOrNull()?.range?.last ?: -1
            val lastIncome = incomeAnchor.findAll(before).lastOrNull()?.range?.last ?: -1
            if (lastSavings >= 0 && lastSavings > lastIncome) {
                return parse(m.value)?.takeIf { it > 0L }
            }
        }
        return null
    }

    fun isQualitativeMultiMillionSavings(text: String): Boolean =
        Regex("(?i)\\b(?:beberapa\\s+(?:juta|jt)|several\\s+million|nabung\\s+jutaan)\\b").containsMatchIn(text)

    fun isMaximizeSavingsRequest(text: String): Boolean =
        Regex("(?i)\\b(?:(?:nabung|menabung|tabung)\\s+sebanyak\\s+mungkin|hemat\\s+maksimal|save\\s+as\\s+much\\s+as\\s+possible|maximize\\s+savings?)\\b").containsMatchIn(text)

    fun advisoryStatedIncome(text: String): Long? {
        val savingsAnchor = Regex("(?i)\\b(?:nabung|menabung|tabung|tabungan|sisihkan|save|saving|savings)\\b")
        val incomeAnchor = Regex("(?i)\\b(?:gaji|salary|income|pemasukan|penghasilan)\\b")
        for (m in money.findAll(text)) {
            val windowStart = (m.range.first - 35).coerceAtLeast(0)
            val before = text.substring(windowStart, m.range.first)
            val lastIncome = incomeAnchor.findAll(before).lastOrNull()?.range?.last ?: -1
            val lastSavings = savingsAnchor.findAll(before).lastOrNull()?.range?.last ?: -1
            if (lastIncome >= 0 && lastIncome > lastSavings) {
                return parse(m.value)?.takeIf { it > 0L }
            }
        }
        return null
    }

    private fun parse(raw: String): Long? = runCatching { Money.parse(raw.replace(Regex("(?i)^IDR\\s*"),"")) }.getOrNull()
}
