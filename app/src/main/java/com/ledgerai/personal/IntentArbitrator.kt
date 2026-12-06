package com.ledgerai.personal

enum class ArbitratedIntent {
    FINANCIAL_ADVISORY,
    COMPOUND_MULTI_DOMAIN_ANALYSIS,
    CONTEXTUAL_FOLLOW_UP,
    PAYLATER_OBLIGATIONS,
    SINGLE_DOMAIN_OBLIGATIONS,
    SINGLE_DOMAIN_SPENDING,
    SINGLE_DOMAIN_INCOME,
    SINGLE_DOMAIN_BALANCES,
    BUDGET_PLANNING,
    BUDGET_EDIT,
    GENERAL_OR_ACTION
}

data class IntentArbitration(
    val intent: ArbitratedIntent,
    val confidence: Double,
    val matchedDomains: Set<String>,
    val complexityScore: Int,
    val isPayLater: Boolean = false
)

internal object IntentArbitrator {
    private val accountsDomain = Regex("(?i)\\b(rekening|akun|accounts?|saldo|balances?|kas|cash|tabungan|savings|dana (?:aman|tersedia|bebas)|safe to spend)\\b")
    private val billsDomain = Regex("(?i)\\b(tagihan|bills?|jatuh tempo|due|kewajiban|obligations?)\\b")
    private val installmentsDomain = Regex("(?i)\\b(cicilan|installments?|pay[ -]?later|spay[ -]?later|gopay[ -]?later|kredivo|akulaku|indodana|atome|kredit|pinjaman|loans?|debt)\\b")
    private val payLaterExplicit = Regex("(?i)\\b(pay[ -]?later|spay[ -]?later|shopee[ -]?pay[ -]?later|go[ -]?pay[ -]?later|kredivo|akulaku|indodana|atome)\\b")
    private val budgetsDomain = Regex("(?i)\\b(budget(?:ing|s)?|anggaran|alokasi|allocation)\\b")
    private val spendingDomain = Regex("(?i)\\b(pengeluaran|spending|expenses?|boros|belanja)\\b")
    private val incomeDomain = Regex("(?i)\\b(pemasukan|income|gaji|earnings?|penghasilan)\\b")
    private val goalsDomain = Regex("(?i)\\b(goals?|tujuan|dana darurat|emergency fund|target tabungan)\\b")

    private val healthOrOverview = Regex("(?i)\\b(kondisi keuangan|keuangan (?:gw|gue|aku|saya|keseluruhan)|sehat (?:gak|ga|nggak|tidak)|financial health|safe to spend|dana (?:yang )?(?:benar-benar )?aman|aman (?:buat|untuk) (?:gw )?pakai|analisis (?:seluruh|semua|keuangan)|ringkasan keuangan|overall)\\b")
    private val advisoryDirect = Regex("(?i)\\b(rekomendasi|saran|nasihat|strategi|advice|advisory|recommend(?:ation)?|strateg(?:y|ic)|suggest(?:ion)?)\\b")
    private val advisoryPerformance = Regex("(?i)\\b(berdasarkan performa|performa bulan lalu|sesuai gaji|berdasarkan gaji|dari gaji|nabung minimal|beberapa juta|several million|based on last month|last month(?:'s)? performance|based on (?:my )?salary)\\b")
    private val advisoryHowTo = Regex("(?i)(?:\\b(?:gimana|bagaimana)\\s+cara\\b.{0,40}\\b(?:atur|mengatur|hemat|nabung|menabung|lunasi|bayar|manage|save|budget|alokasi)|\\bsebaiknya\\b.{0,45}\\b(?:alokasi|budget|anggaran|nabung|tabung|utang|cicilan|keuangan|hemat)|\\b(?:should i|how should i|how can i)\\b.{0,40}\\b(?:budget|save|allocate|pay off|manage))")
    private val advisoryFollowUp = Regex("(?i)\\b(kalau|gimana|bagaimana|what if|how about|target|nabung|tabung|save|savings|skenario|opsi|pilihan|gaji|salary|juta|jt)\\b")
    private val followUpDriver = Regex("(?i)\\b(yang paling|paling bikin boros|paling boros|paling besar|paling gede|terbesar|terbanyak|apa penyebab|kenapa bisa|pos mana|kategori mana|rinciannya|detailnya|biggest|largest|top (?:expense|spending|driver|contributor)|what caused|what drove)\\b")
    private val createBudgetVerb = Regex("(?i)\\b(buat(?:kan)?|bikin(?:in)?|susun(?:kan)?|rancang|rencanakan|sesuaikan|make|create|plan|rebalance|prepare|build)\\b")
    private val budgetNegation = Regex("(?i)\\b(jangan|don't|do not|tanpa membuat|bukan buat)\\b")
    private val questionSignal = Regex("(?i)\\?|\\b(berapa|how much|what|total|cek|check|show|analisis|analyze|lihat|bagaimana|gimana|apa)\\b")
    private val editSignal = Regex("(?i)\\b(ubah|ganti|turunin|naikin|kurangi|tambahin|potong|pangkas|jadikan|set|change|make|bump|cut|lower|raise|adjust|reduce|increase)\\b")

    fun arbitrate(
        text: String,
        conversation: AgentConversation,
        categories: List<Category>,
        activeBudget: AiProposal?
    ): IntentArbitration {
        val matched = linkedSetOf<String>()
        if (accountsDomain.containsMatchIn(text)) matched += "accounts"
        if (billsDomain.containsMatchIn(text)) matched += "bills"
        if (installmentsDomain.containsMatchIn(text)) matched += "installments"
        if (budgetsDomain.containsMatchIn(text)) matched += "budgets"
        if (spendingDomain.containsMatchIn(text)) matched += "spending"
        if (incomeDomain.containsMatchIn(text)) matched += "income"
        if (goalsDomain.containsMatchIn(text)) matched += "goals"

        val hasActiveBudgetEdit = activeBudget?.budgetPlan?.let {
            BudgetPlanLanguage.revision(text, categories, it) != null ||
                (editSignal.containsMatchIn(text) && BudgetPlanLanguage.namedCategories(text, categories).isNotEmpty())
        } ?: false
        if (hasActiveBudgetEdit) {
            return IntentArbitration(
                intent = ArbitratedIntent.BUDGET_EDIT,
                confidence = 0.95,
                matchedDomains = matched + "budgets",
                complexityScore = matched.size.coerceAtLeast(1)
            )
        }

        val isExplicitAdvisory = advisoryDirect.containsMatchIn(text) ||
            advisoryPerformance.containsMatchIn(text) ||
            advisoryHowTo.containsMatchIn(text)
        if (isExplicitAdvisory && (!payLaterExplicit.containsMatchIn(text) || !Regex("(?i)\\b(berapa|how much|total|cek|check|kapan|when)\\b").containsMatchIn(text))) {
            return IntentArbitration(
                intent = ArbitratedIntent.FINANCIAL_ADVISORY,
                confidence = 0.96,
                matchedDomains = (matched + setOf("overview", "budgets", "income", "spending", "goals")),
                complexityScore = (matched.size + 2).coerceAtLeast(3)
            )
        }

        val wantsBudgetPlan = !budgetNegation.containsMatchIn(text) && (
            Regex("(?i)\\b(buat(?:kan|in)?|bikin(?:in)?|susun(?:kan)?|rancang|rencanakan|sesuaikan|make|create|plan|rebalance|prepare|build)\\b.{0,50}\\b(budget(?:ing|s)?|anggaran|alokasi|allocation)\\b").containsMatchIn(text) ||
                Regex("(?i)\\b(budget(?:ing|s)?|anggaran|alokasi|allocation)\\b.{0,30}\\b(dong|ya|yuk|please)\\b").containsMatchIn(text)
            )
        if (wantsBudgetPlan) {
            return IntentArbitration(
                intent = ArbitratedIntent.BUDGET_PLANNING,
                confidence = 0.94,
                matchedDomains = matched + "budgets",
                complexityScore = matched.size.coerceAtLeast(1)
            )
        }

        val hasPriorContext = conversation.activeTopic != null ||
            conversation.lastDomains.isNotEmpty() ||
            conversation.financialReferent != null ||
            conversation.lastReadArguments() != null ||
            !conversation.period.isNullOrBlank()
        if (hasPriorContext && followUpDriver.containsMatchIn(text) && !payLaterExplicit.containsMatchIn(text)) {
            return IntentArbitration(
                intent = ArbitratedIntent.CONTEXTUAL_FOLLOW_UP,
                confidence = 0.92,
                matchedDomains = (matched + conversation.lastDomains).ifEmpty { setOf("spending") },
                complexityScore = (matched.size + 1).coerceAtLeast(2)
            )
        }

        if (conversation.activeTopic == "financial_advisory" &&
            advisoryFollowUp.containsMatchIn(text) &&
            !payLaterExplicit.containsMatchIn(text)
        ) {
            return IntentArbitration(
                intent = ArbitratedIntent.FINANCIAL_ADVISORY,
                confidence = 0.91,
                matchedDomains = (matched + conversation.lastDomains + "budgets").distinct().toSet(),
                complexityScore = (matched.size + 2).coerceAtLeast(3)
            )
        }

        val explicitSafeOrHealth = healthOrOverview.containsMatchIn(text)
        if (matched.size >= 2 && !(matched == setOf("bills", "installments") && payLaterExplicit.containsMatchIn(text))) {
            // Two or more distinct domains (e.g., accounts + bills + installments + budgets) -> compound orchestration, NEVER single-keyword narrow bill hijack.
            val payLaterAlso = payLaterExplicit.containsMatchIn(text)
            if (!payLaterAlso || matched.size >= 3 || explicitSafeOrHealth) {
                return IntentArbitration(
                    intent = ArbitratedIntent.COMPOUND_MULTI_DOMAIN_ANALYSIS,
                    confidence = 0.95,
                    matchedDomains = matched,
                    complexityScore = matched.size,
                    isPayLater = payLaterAlso
                )
            }
        }
        if (explicitSafeOrHealth && matched.size <= 1) {
            return IntentArbitration(
                intent = ArbitratedIntent.COMPOUND_MULTI_DOMAIN_ANALYSIS,
                confidence = 0.90,
                matchedDomains = (matched + setOf("overview", "accounts", "spending", "income", "bills")),
                complexityScore = 3
            )
        }

        if (payLaterExplicit.containsMatchIn(text) && (questionSignal.containsMatchIn(text) || matched.any { it in setOf("bills", "installments") })) {
            return IntentArbitration(
                intent = ArbitratedIntent.PAYLATER_OBLIGATIONS,
                confidence = 0.92,
                matchedDomains = matched + "installments",
                complexityScore = 1,
                isPayLater = true
            )
        }

        if (questionSignal.containsMatchIn(text) && matched.size == 1) {
            val single = when (matched.first()) {
                "bills", "installments" -> ArbitratedIntent.SINGLE_DOMAIN_OBLIGATIONS
                "spending" -> ArbitratedIntent.SINGLE_DOMAIN_SPENDING
                "income" -> ArbitratedIntent.SINGLE_DOMAIN_INCOME
                "accounts" -> ArbitratedIntent.SINGLE_DOMAIN_BALANCES
                else -> ArbitratedIntent.GENERAL_OR_ACTION
            }
            return IntentArbitration(single, 0.85, matched, 1)
        }

        return IntentArbitration(
            intent = ArbitratedIntent.GENERAL_OR_ACTION,
            confidence = 0.60,
            matchedDomains = matched,
            complexityScore = matched.size
        )
    }
}
