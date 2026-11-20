package com.ledgerai.personal

import java.time.YearMonth

internal object BudgetPlanLanguage {
    private val money = Regex("(?i)(?:\\b(?:rp|idr)\\.?\\s*\\d[\\d.,]*(?:\\s*(?:ribu|rb|k|juta|jt|m)\\b)?|\\b\\d[\\d.,]*\\s*(?:ribu|rb|k|juta|jt|m)\\b|\\b\\d{1,3}(?:[.,]\\d{3})+\\b)")
    private val months = Regex("(?i)\\b([3-6]|tiga|empat|lima|enam|three|four|five|six)\\s+(?:bulan|months?)\\b")
    private val numberWords = listOf(setOf("tiga","three"),setOf("empat","four"),setOf("lima","five"),setOf("enam","six"))
    private val next = Regex("(?i)bulan depan|bulan mendatang|next month")
    private val current = Regex("(?i)untuk bulan ini|for this month|this month's budget|anggaran bulan ini")
    private val income = Regex("(?i)\\b(?:confirmed (?:monthly )?income|expect to receive|expected income|pemasukan (?:pasti|terkonfirmasi)|penghasilan (?:pasti|terkonfirmasi)|gaji pasti)\\b")
    private val savings = Regex("(?i)\\b(?:target (?:tabungan|nabung)|(?:saving|savings) target|set aside for savings|sisihkan untuk tabungan)\\b")
    private val edit = Regex("(?i)\\b(?:ubah|ganti|turunin|naikin|kurangi|tambahin|jadikan|set|change|make|bump|cut|lower|raise|adjust)\\b")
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
            value.toIntOrNull() ?: (numberWords.indexOfFirst { value in it } + 3)
        } ?: slots["history_months"]?.takeIf(String::isNotBlank)?.let(String::toInt) ?: 4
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
        if (Regex("(?i)\\b(?:by|sebesar|kurangi|tambahin|naikin|turunin|raise|lower|cut|bump)\\b").containsMatchIn(text) &&
            !Regex("(?i)\\b(?:jadi|menjadi|ke|to)\\b").containsMatchIn(text)) return null
        val found = matches(text,categories.filter { category -> plan.lines.any { it.key==category.key } })
        if (found.isEmpty() || found.map { it.second }.distinct().size != found.size) return null
        val rows = found.mapIndexed { index, (offset,key) ->
            val clause = text.substring(offset,found.getOrNull(index+1)?.first ?: text.length)
            val value = explicitAmounts(clause).singleOrNull() ?: return null
            key to value
        }
        return rows.toMap()
    }

    fun validateModelEdits(text: String,amounts: Map<String,Long>,categories: List<Category>,plan: BudgetPlanProposal) {
        val literalValues = explicitAmounts(text)
        require(literalValues.isNotEmpty() && amounts.values.all { it in literalValues }) { "Use amounts explicitly stated by the user." }
        val matches = revision(text,categories,plan)
        if (matches != null) require(matches == amounts) { "Keep each amount with its stated category." }
        else {
            val named = namedCategories(text,categories)
            require(amounts.size == 1 && literalValues.size == 1 && named == amounts.keys &&
                !Regex("(?i)\\b(?:sebesar|by)\\b").containsMatchIn(text)) {
                "Ask which exact amount belongs to each category."
            }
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

    private fun parse(raw: String): Long? = runCatching { Money.parse(raw.replace(Regex("(?i)^IDR\\s*"),"")) }.getOrNull()
}
