package com.ledgerai.personal

import java.time.LocalDate
import java.time.YearMonth

/** Persist identifiers and user-provided scenario terms. Every answer reads current financial facts. */
data class FinancialReferent(
    val kind: String,
    val label: String,
    val period: String = "",
    val price: Long? = null
)

data class AgentScreenScope(val route: String, val month: YearMonth)

internal object ContextualFinance {
    private val question = Regex("(?i)\\?|\\b(berapa|how much|what|total|cek|check|show|what about|bagaimana|gimana)\\b")
    private val due = Regex("(?i)\\b(tagihan|bills?|cicilan|installments?|outstanding|due)\\b")
    private val cap = Regex("(?i)\\b(buat(?:kan)?|bikin(?:in)?|susun(?:kan)?|rancang|rencanakan|make|create|plan|rebalance|sesuaikan|prepare|build)\\b")
    private val budget = Regex("(?i)\\b(anggaran|budget(?:ing|s)?|alokasi|allocation)\\b")
    private val affordability = Regex("(?i)\\b(afford|mampu|sanggup|terjangkau|cukup (?:untuk )?beli|aman (?:untuk )?beli)\\b")
    private val installmentCount = Regex("(?i)\\b(\\d{1,3})\\s*(?:kali|bulan|months?|installments?|payments?)\\b")
    private val genericDebt = Regex("(?i)(?:go[ -]?pay[ -]?later|spay[ -]?later|shopee[ -]?pay[ -]?later|kredivo|akulaku)")
    private val missingIncome = Regex("(?i)^(?:catat |record )?(?:pemasukan dari|income from)\\s+(.{1,80})[.!]?$" )
    private val annual = Regex("(?i)\\b(yearly|annually|annual|tahunan|per tahun|setiap tahun|per year)\\b")
    private val tax = Regex("(?i)(?:\\+|plus|tambah)\\s*(?:(?:pajak|ppn|tax|vat)\\s*)?(\\d{1,2}(?:[.,]\\d+)?)\\s*(?:%|persen|percent)")
    private val termAmount = Regex("(?i)(?:rp\\.?\\s*\\d[\\d.,]*(?:\\s*(?:ribu|rb|k|juta|jt|m)\\b)?|\\b\\d[\\d.,]*\\s*(?:ribu|rb|k|juta|jt|m)\\b)")
    private val periodFollowup = Regex("(?i)^(?:kalau |how about |what about )?(?:bulan (?:depan|ini|lalu)|next month|this month|last month)[? .]*$")

    fun fast(
        text: String, snapshot: FinancialSnapshot, scope: AgentScreenScope,
        categories: List<Category>, rules: List<Rule>, memory: AgentConversation,
        quick: Boolean = false, preferences: ReportPreferences = ReportPreferences(),
        activeBudget: AiProposal? = null, personalized: PlanningMemory = PlanningMemory(),
        modelAvailable: Boolean = false
    ): AiProposal? {
        val english = memory.replyLanguage == "en"
        fun say(id: String, en: String) = if (english) en else id
        val previous = memory.financialReferent
        val period = FinancialAgent.period(text, scope.month, snapshot.today)
        val arbitration = IntentArbitrator.arbitrate(text, memory, categories, activeBudget)
        val provider = genericDebt.find(text)?.value ?: snapshot.accounts.asSequence()
            .filter { it.type == "Credit" }.flatMap { sequenceOf(it.name, it.provider) }
            .filter { it.length >= 4 }.firstOrNull { text.contains(it, ignoreCase = true) }
        val obligationFollowup = previous?.kind == "obligation" && periodFollowup.matches(text.trim())
        val spendingScope = when {
            Regex("(?i)\\b(pengeluaran|spending|expenses)\\b").containsMatchIn(text) -> "spending"
            Regex("(?i)\\b(pemasukan|income|earnings)\\b").containsMatchIn(text) -> "income"
            else -> null
        }
        val budgetEdit = activeBudget?.budgetPlan?.let { BudgetPlanLanguage.revision(text,categories,it) }
        val assumptions = activeBudget?.budgetPlan?.evidence?.let { BudgetPlanLanguage.assumptionChanges(text) }
        val proposal = when {
            !quick && activeBudget != null && assumptions != null && !cap.containsMatchIn(text) ->
                BudgetAgentSkill.updateAssumptions(snapshot,categories,preferences,activeBudget,assumptions,if(english) "en" else "id")
            !quick && activeBudget != null && budgetEdit != null -> BudgetAgentSkill.edit(snapshot,categories,preferences,activeBudget,budgetEdit,if(english) "en" else "id")
            missingIncome.matches(text.trim()) && !termAmount.containsMatchIn(text) && !Regex("\\d").containsMatchIn(text) -> {
                val source = missingIncome.matchEntire(text.trim())!!.groupValues[1].trimEnd('.', '!')
                memory.financialReferent = FinancialReferent("income_source",source)
                AiProposal(reply=say("Berapa nominal pemasukan dari $source?", "How much income did you receive from $source?"))
            }
            previous?.kind == "income_source" && termAmount.matches(text.trim().trimEnd('.', '!')) -> {
                val amount = Money.parse(text.trim().trimEnd('.', '!'))
                if (amount <= 0) return null
                memory.financialReferent = null
                AiProposal(action="transaction",type="Income",amount=Money.edit(amount),merchant=previous.label,requestId=uid())
            }
            !quick && arbitration.intent == ArbitratedIntent.BUDGET_PLANNING -> {
                val selectedMonth = BudgetPlanLanguage.request(text,YearMonth.from(snapshot.today)).month
                if (selectedMonth !in YearMonth.from(snapshot.today)..YearMonth.from(snapshot.today).plusMonths(1)) {
                    AiProposal(reply=say("Pilih bulan ini atau bulan depan untuk rencana anggaran.","Choose this month or next month for the budget plan."))
                } else BudgetAgentSkill.prepare(snapshot,categories,preferences,text,language=if(english) "en" else "id",personalized=personalized)
            }
            arbitration.intent == ArbitratedIntent.FINANCIAL_ADVISORY -> {
                val explicitMonthInText = Regex("(?i)20\\d{2}-(?:0[1-9]|1[0-2])|\\b(?:bulan (?:ini|depan|lalu)|this month|next month|last month)\\b").containsMatchIn(text)
                val targetMonth = if (!explicitMonthInText && memory.activeTopic == "financial_advisory" && !memory.activePeriod.isNullOrBlank()) {
                    runCatching { YearMonth.parse(memory.activePeriod) }.getOrNull()
                        ?: FinancialAdvisorEngine.resolveTargetMonth(text, scope.month, snapshot.today)
                } else {
                    FinancialAdvisorEngine.resolveTargetMonth(text, scope.month, snapshot.today)
                }
                memory.rememberTopic("financial_advisory", targetMonth.toString(), arbitration.matchedDomains)
                memory.rememberRead(mapOf("domain" to "overview", "month" to targetMonth.toString(), "query" to text.take(160)))
                if (modelAvailable) {
                    null
                } else {
                    val dossier = FinancialAdvisorEngine.buildDossier(snapshot, targetMonth, categories, preferences, text)
                    AiProposal(
                        reply = FinancialAdvisorEngine.renderOfflineAdvisory(dossier, text, english),
                        viewPageForTools = if (quick) "" else "Insight"
                    )
                }
            }
            arbitration.intent == ArbitratedIntent.COMPOUND_MULTI_DOMAIN_ANALYSIS -> {
                memory.rememberTopic("financial_overview", period.toString(), arbitration.matchedDomains)
                memory.rememberRead(mapOf("domain" to "overview", "period" to period.toString(), "query" to ""))
                if (modelAvailable) {
                    null
                } else {
                    val overview = FinancialOverviewProjection.project(snapshot, period, preferences)
                    AiProposal(
                        reply = overview.renderSummary(english, partialDisclosure = true),
                        viewPageForTools = if (quick) "" else "Insight"
                    )
                }
            }
            arbitration.intent == ArbitratedIntent.CONTEXTUAL_FOLLOW_UP -> {
                val targetPeriod = memory.activePeriod?.let { runCatching { YearMonth.parse(it) }.getOrNull() } ?: period
                memory.rememberTopic(memory.activeTopic ?: "spending_drivers", targetPeriod.toString(), arbitration.matchedDomains)
                memory.rememberRead(mapOf("scope" to "spending", "period" to targetPeriod.toString(), "query" to ""))
                if (modelAvailable) {
                    null
                } else {
                    val overview = FinancialOverviewProjection.project(snapshot, targetPeriod, preferences)
                    val lastOverview = FinancialOverviewProjection.project(snapshot, targetPeriod.minusMonths(1), preferences)
                    val reply = if (overview.topSpendingCategories.isEmpty()) {
                        if (lastOverview.topSpendingCategories.isNotEmpty()) {
                            val lastCats = lastOverview.topSpendingCategories.take(3).joinToString(", ") {
                                "${it.category} ${Money.format(it.amount)} (${it.sharePercent}%)"
                            }
                            val lastMerchants = lastOverview.topExpenseMerchants.take(3).joinToString(", ") { (m, a) ->
                                "$m ${Money.format(a)}"
                            }
                            val merchantNote = if (lastMerchants.isNotBlank()) say(" Merchant terbesar: $lastMerchants.", " Top merchants: $lastMerchants.") else ""
                            say(
                                "Pada $targetPeriod belum ada pengeluaran tercatat. Pada bulan lalu (${targetPeriod.minusMonths(1)}), pengeluaran terbesar adalah: $lastCats.$merchantNote",
                                "No spending is recorded for $targetPeriod yet. Last month (${targetPeriod.minusMonths(1)}), the biggest spending categories were: $lastCats.$merchantNote"
                            )
                        } else {
                            say("Belum ada pengeluaran tercatat pada $targetPeriod.", "No spending is recorded for $targetPeriod.")
                        }
                    } else {
                        val cats = overview.topSpendingCategories.take(3).joinToString(", ") {
                            "${it.category} ${Money.format(it.amount)} (${it.sharePercent}%)"
                        }
                        val merchants = overview.topExpenseMerchants.take(3).joinToString(", ") { (m, a) ->
                            "$m ${Money.format(a)}"
                        }
                        val driverNote = if (merchants.isNotBlank()) {
                            say(" Transaksi terbesar: $merchants.", " Top merchants: $merchants.")
                        } else ""
                        say(
                            "Untuk periode $targetPeriod (lanjutan topik ${memory.activeTopic ?: "keuangan"}), pengeluaran terbesar: $cats.$driverNote",
                            "For $targetPeriod (continuing ${memory.activeTopic ?: "your review"}), biggest spending categories: $cats.$driverNote"
                        )
                    }
                    AiProposal(reply = reply, viewPageForTools = if (quick) "" else "Insight")
                }
            }
            arbitration.intent in setOf(ArbitratedIntent.PAYLATER_OBLIGATIONS, ArbitratedIntent.SINGLE_DOMAIN_OBLIGATIONS) &&
                previous?.kind != "purchase" &&
                (provider != null || arbitration.isPayLater || Regex("(?i)\\b(?:next month|bulan depan|bulan ini|this month|semua|all|total)\\b").containsMatchIn(text)) ||
                obligationFollowup -> {
                val label = provider ?: previous?.takeIf { obligationFollowup }?.label
                    ?: if (arbitration.isPayLater) "paylater" else ""
                memory.financialReferent = FinancialReferent("obligation", label, period.toString())
                memory.rememberTopic("obligations", period.toString(), listOf(if (arbitration.isPayLater) "paylater" else "bills"))
                val facts = FinancialObligations.read(snapshot, period.atDay(1), period.plusMonths(1).atDay(1), label)
                val unpaid = facts.rows.filter { it.status == "Active" }
                val known = if (unpaid.isEmpty()) "" else {
                    val first = unpaid.first()
                    say("Tercatat ${Money.format(facts.unpaid)} belum dibayar. Berikutnya ${first.name} pada ${first.due}.",
                        "Recorded unpaid amount is ${Money.format(facts.unpaid)}. Next is ${first.name} on ${first.due}.")
                }
                val body = when {
                    facts.coverage == FinancialCoverage.INCOMPLETE -> listOf(known, say(
                        "Jadwal atau sumber yang cocok belum lengkap. Total kewajiban pada $period belum bisa dipastikan.",
                        "Matching schedules or sources are incomplete. The total due in $period is unverified."
                    )).filter(String::isNotBlank).joinToString(" ")
                    unpaid.isEmpty() -> say("Tidak ada kewajiban belum dibayar yang tercatat untuk $period.", "No recorded unpaid obligations for $period.")
                    else -> "$period. $known"
                }
                AiProposal(reply = body, viewPageForTools = if (quick) "" else "Bills")
            }
            affordability.containsMatchIn(text) && termAmount.containsMatchIn(text) ||
                previous?.kind == "purchase" && installmentCount.containsMatchIn(text) && question.containsMatchIn(text) -> {
                val new = affordability.containsMatchIn(text)
                val price = if (new) termAmount.find(text)?.value?.let { runCatching { Money.parse(it) }.getOrNull() } else previous?.price
                if (price == null || price <= 0) return null
                val name = if (new) text.take(180) else previous?.label.orEmpty()
                memory.financialReferent = FinancialReferent("purchase", name, price = price)
                val months = installmentCount.find(text)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 1..120 }
                AiProposal(reply = affordability(snapshot, price, months, english, preferences), viewPageForTools = if (quick) "" else "Accounts")
            }
            annual.containsMatchIn(text) && tax.containsMatchIn(text) && cap.containsMatchIn(text) &&
                Regex("(?i)\\b(tagihan|bill|reminder|pengingat|subscription|langganan)\\b").containsMatchIn(text) -> {
                val taxMatch = tax.find(text) ?: return null
                val priceMatch = termAmount.find(text) ?: return null
                val name = text.substring(0,priceMatch.range.first).replace(
                    Regex("(?i)^.*?\\b(?:bill|tagihan|langganan|subscription|pengingat|reminder)\\b"), ""
                ).trim().takeIf { it.isNotEmpty() } ?: return null
                val base = Money.parse(priceMatch.value)
                val rate = taxMatch.groupValues[1].replace(',', '.').toBigDecimal()
                val total = base.toBigDecimal().multiply(java.math.BigDecimal.ONE + rate.movePointLeft(2))
                    .setScale(0, java.math.RoundingMode.HALF_UP).longValueExact()
                if (total !in 1..Money.MAX) return null
                AiProposal(action = "bill_new", requestId = uid(), type = "Yearly", merchant = name.take(100),
                    amount = Money.edit(total), account = AgentLanguage.accounts(text, snapshot.accounts).singleOrNull()?.id.orEmpty(),
                    date = ExplicitFinancialTerms.literalDate(text)?.toString().orEmpty())
            }
            spendingScope != null && question.containsMatchIn(text) && Regex("(?i)this month|last month|bulan ini|bulan lalu").containsMatchIn(text) &&
                !Regex("(?i)\\b(dari|untuk|from|for|by|per|perbandingan|compare|bandingkan)\\b").containsMatchIn(text) -> {
                val tools = AgentTools(snapshot, scope.month, categories, rules, request = text)
                val result = tools.read(spendingScope, period.toString())
                memory.rememberRead(mapOf("scope" to spendingScope, "period" to period.toString(), "query" to ""))
                AiProposal(reply = VerifiedToolAnswer.render(result, if (english) "en" else "id").orEmpty(),
                    viewPageForTools = if (quick) "" else "Insight")
            }
            else -> null
        }
        return proposal
    }

    private fun affordability(snapshot: FinancialSnapshot, price: Long, months: Int?, english: Boolean, preferences: ReportPreferences): String {
        fun say(id: String, en: String) = if (english) en else id
        val liquid = snapshot.accounts.filter { it.included && it.id !in preferences.reserves && it.type !in setOf("Credit", "Investment", "Savings") }
        val available = Finance.balances(liquid,snapshot.entries,snapshot.today).values.sumMoney()
        val due = listOf(30L,60L,90L).map { FinancialObligations.read(snapshot,LocalDate.of(1900,1,1),snapshot.today.plusDays(it+1)) }
        val amounts = due.joinToString(" / ") { Money.format(it.unpaid) }
        val free = Math.subtractExact(Math.subtractExact(available,due.first().unpaid),price)
        val coverage = if (due.any { it.coverage == FinancialCoverage.INCOMPLETE }) say(" Cakupan jadwal belum lengkap."," Schedule coverage is incomplete.") else ""
        val data = if (liquid.isEmpty()) say("Saldo kas yang bisa dipakai belum tercatat.", "Usable cash balances are untracked.") else
            say("Kas operasional tercatat ${Money.format(available)}. Kewajiban tercatat 30/60/90 hari, termasuk yang terlambat: $amounts. Jika dibayar penuh sekarang, sisa kas setelah kewajiban 30 hari ${Money.format(free)} sebelum biaya hidup.",
                "Recorded operating cash is ${Money.format(available)}. Recorded obligations within 30/60/90 days, including overdue: $amounts. Buying now in full leaves ${Money.format(free)} after 30-day obligations and before living costs.")
        val scenario = if (months == null) say("Harga pembelian ${Money.format(price)}.", "Purchase price is ${Money.format(price)}.") else {
            val installment = ScheduledFinance.schedule(price, 0, months, snapshot.today.plusMonths(1))
            val range = listOf(installment.minOf { it.principal },installment.maxOf { it.principal }).distinct().joinToString("–") { Money.format(it) }
            say("Ilustrasi $months cicilan tanpa bunga/biaya: $range per bulan. Biaya penyedia perlu dikonfirmasi.",
                "$months-installment illustration with zero interest or fees: $range per month. Provider charges need confirmation.")
        }
        return "$data$coverage $scenario " + say("Pisahkan kebutuhan hidup, anggaran yang sudah dialokasikan dan dana darurat sebelum memutuskan. Pemasukan proyeksi belum dihitung sebagai kas.",
            "Set aside essential costs, existing allocations and emergency reserves before deciding. Projected income has not been counted as cash.")
    }
}
