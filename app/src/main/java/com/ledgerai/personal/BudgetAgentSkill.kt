package com.ledgerai.personal

import java.time.YearMonth

internal object BudgetAgentSkill {
    fun prepare(snapshot: FinancialSnapshot,categories: List<Category>,preferences: ReportPreferences,
                text: String,slots: Map<String,String?> = emptyMap(),language: String,personalized:PlanningMemory=PlanningMemory()): AiProposal {
        val current = YearMonth.from(snapshot.today)
        val input = personalized.forRequest(BudgetPlanLanguage.request(text,current,slots),text)
        if(personalized.askScenario && !Regex("(?i)conservative|konservatif|balanced|seimbang|savings.focused|fokus (?:nabung|tabung)").containsMatchIn(text))
            return AiProposal(reply=if(language=="en")"For this budget, would you prefer a conservative, balanced, or savings-focused plan?" else "Untuk anggaran ini, mau rencana konservatif, seimbang, atau fokus tabungan?",asksScenarioChoice=true)
        val named = BudgetPlanLanguage.namedCategories(text,categories)
        val whole = Regex("(?i)\\b(?:complete|full|semua|lengkap|seluruh|all categories)\\b").containsMatchIn(text)
        val requested = slots["categories"].orEmpty().split('|').map(String::trim).filter(String::isNotEmpty)
            .map { resolveCategory(it,categories).key }.toSet()
        require(requested.isEmpty() || requested.all { it in named }) { "Choose only categories explicitly requested." }
        val keys = if (whole) emptySet() else named.ifEmpty { requested }
        val statedRate=MemoryLanguage.savingsRate(text)
        val effective=if(statedRate!=null)personalized.copy(savingsPercent=statedRate) else personalized
        val plan = BudgetPlanningEngine.recommend(snapshot,input.copy(categoryKeys=keys),categories,preferences,effective)
        val goalPace=plan.evidence?.existingGoalPace
        val savedTarget=plan.evidence?.requestedSavings
        if(statedRate==null && input.savingsTarget==null && personalized.savingsPercent!=null && savedTarget!=null && goalPace!=null && goalPace>savedTarget) {
            return AiProposal(asksSavingsChoice=true,reply=if(language=="en")
                "Your saved savings target is below the pace needed for your existing goals. Which savings amount should this plan use?"
                else "Target tabungan yang kamu simpan lebih rendah dari kebutuhan tujuan aktif. Berapa target tabungan yang ingin kamu pakai untuk rencana ini?")
        }
        require(plan.lines.isNotEmpty()) { "Create or select expense categories before starting a budget." }
        val explicit = if (BudgetPlanLanguage.hasAssumptions(text)) emptyList() else BudgetPlanLanguage.explicitAmounts(text)
        val revised = if (explicit.size==1 && keys.size==1) BudgetPlanningEngine.revise(plan,mapOf(keys.single() to explicit.single())) else plan
        val draft=proposal(uid(),revised,language)
        val applied=buildList {
            if(personalized.scenario!=null && input.scenario==personalized.scenario)add(personalized.scenario.name.lowercase())
            if(statedRate==null && input.savingsTarget==null && personalized.savingsPercent!=null && revised.evidence?.requestedSavings!=null)add("${personalized.savingsPercent}% "+if(language=="en")"savings objective" else "target tabungan")
        }
        if(statedRate==null && input.savingsTarget==null && personalized.savingsPercent!=null && revised.evidence?.requestedSavings==null)
            return draft.copy(reply=draft.reply+" "+if(language=="en")"Your saved savings percentage needs a confirmed income basis." else "Target persen tabunganmu membutuhkan dasar pemasukan terkonfirmasi.")
        if(applied.isEmpty())return draft
        val source=if(language=="en")"Your confirmed AI Memory preferences" else "Preferensi Memori AI yang kamu setujui"
        return draft.copy(reply=draft.reply+" "+source+": "+applied.joinToString()+".")
    }

    fun edit(snapshot: FinancialSnapshot,categories: List<Category>,preferences: ReportPreferences,active: AiProposal,
             amounts: Map<String,Long>,language: String): AiProposal {
        val plan = requireNotNull(active.budgetPlan) { "There is no active budget draft." }
        val facts = plan.evidence
        val revised = BudgetPlanningEngine.revise(plan,amounts)
        val refreshed = facts?.let {
            val request = BudgetPlanningRequest(YearMonth.parse(plan.month),it.historyMonths,it.scenario,
                if (it.fullBudget) emptySet() else plan.lines.mapTo(mutableSetOf()) { line -> line.key }, it.expectedIncome,it.requestedSavings)
            BudgetPlanningEngine.recommend(snapshot,request,categories,preferences)
        }
        return proposal(active.requestId,withFreshEvidence(revised,refreshed),language,true)
    }

    fun updateAssumptions(snapshot: FinancialSnapshot,categories: List<Category>,preferences: ReportPreferences,
                          active: AiProposal,changes: Pair<Long?,Long?>,language: String): AiProposal {
        val plan = requireNotNull(active.budgetPlan)
        val old = requireNotNull(plan.evidence)
        val input = BudgetPlanningRequest(YearMonth.parse(plan.month),old.historyMonths,old.scenario,
            if (old.fullBudget) emptySet() else plan.lines.mapTo(mutableSetOf()) { it.key },
            changes.first ?: old.expectedIncome, changes.second ?: old.requestedSavings)
        val refreshed = BudgetPlanningEngine.recommend(snapshot,input,categories,preferences)
        val revised = withFreshEvidence(plan.copy(revision=Math.addExact(plan.revision,1)),refreshed)
        return proposal(active.requestId,revised,language,true,assumptionUpdate=true)
    }

    private fun withFreshEvidence(plan: BudgetPlanProposal,refreshed: BudgetPlanProposal?): BudgetPlanProposal {
        if (refreshed == null) return plan
        val facts = refreshed.lines.associate { it.key to it.evidence }
        val lines = plan.lines.map { row ->
            row.copy(evidence=facts[row.key]?.copy(overruled=row.evidence?.overruled == true) ?: row.evidence)
        }
        return plan.copy(lines=lines,evidence=refreshed.evidence)
    }

    fun decodeEdits(raw: String,text: String,categories: List<Category>,plan: BudgetPlanProposal): Map<String,Long> {
        val entries = raw.split('|').map { item ->
            val parts = item.split('=',limit=2)
            require(parts.size==2 && parts.none(String::isBlank)) { "Provide category=amount pairs." }
            val category = resolveCategory(parts.first().trim(),categories)
            category.key to Money.parse(parts.last().trim())
        }
        require(entries.size in 1..BudgetPlanRules.MAX_LINES && entries.map { it.first }.distinct().size==entries.size)
        return entries.toMap().also { BudgetPlanLanguage.validateModelEdits(text,it,categories,plan) }
    }

    private fun resolveCategory(value: String,categories: List<Category>): Category =
        categories.singleOrNull { !it.archived && it.group=="Expense" && (it.key==value || it.name.equals(value,true)) }
            ?: error("Choose one exact existing expense category.")

    private fun proposal(id: String,plan: BudgetPlanProposal,language: String,revision: Boolean = false,assumptionUpdate: Boolean = false): AiProposal {
        val en = language == "en"
        fun say(id: String,enText: String) = if (en) enText else id
        val facts = plan.evidence
        val lines = plan.lines
        val lead = if (assumptionUpdate) say("Aku perbarui asumsi rencana untuk ${plan.month}.","I updated the assumptions for the ${plan.month} plan.")
            else if (revision) say("Aku perbarui nominal yang kamu sebut. Alokasi lainnya tetap.", "I updated the amounts you named and kept the other allocations.")
            else say("Rencana ${plan.month} mencakup ${lines.size} kategori.", "The ${plan.month} plan covers ${lines.size} categories.")
        val report = buildList {
            add(lead)
            if (facts != null) {
                val total = Money.format(facts.requirement(lines))
                add(say("Kebutuhan rencana $total termasuk kewajiban dan target tabungan.","The plan needs $total including obligations and the savings target."))
                if (facts.observedCompletedMonths < facts.requestedHistoryMonths || facts.incompleteSchedules) {
                    val windowDetail = if (facts.observedCompletedMonths == 0 && facts.observedMonths > 0) {
                        say("Permintaan analisis ${facts.requestedHistoryMonths} bulan, data penuh ${facts.observedCompletedMonths} bulan plus bulan berjalan.", "Requested ${facts.requestedHistoryMonths}-month window; ${facts.observedCompletedMonths} completed prior months plus current active month observed.")
                    } else {
                        say("Cakupan ${facts.observedCompletedMonths}/${facts.requestedHistoryMonths} bulan.", "Observed ${facts.observedCompletedMonths}/${facts.requestedHistoryMonths} months.")
                    }
                    add(say("Ini rencana awal ($windowDetail). Isi kebutuhan tetap yang belum tercatat saat review.",
                        "This is a preliminary plan ($windowDetail). Add any missing regular costs in review."))
                }
                val unbased = lines.count { line ->
                    line.evidence?.let { it.historical == null && it.obligations == 0L && it.previousAssignment == null && line.amount == 0L } == true
                }
                if (unbased > 0) add(say("$unbased kategori belum punya dasar nominal. Periksa kebutuhan kategori tersebut saat review.",
                    "$unbased categories lack an amount estimate. Check those categories in review."))
                if (!revision && facts.historicalIncome != null && facts.historicalSpending != null) {
                    val income = Money.format(facts.historicalIncome)
                    val spending = Money.format(facts.historicalSpending)
                    add(say("Median bulanan tercatat: pemasukan $income dan pengeluaran bersih $spending.",
                        "Recorded monthly medians were $income in income and $spending in net spending."))
                }
                val uncovered = facts.uncoveredBills(lines)
                if (uncovered > 0) add(say("Alokasi belum menutup ${Money.format(uncovered)} tagihan yang dipetakan.",
                    "The allocations leave ${Money.format(uncovered)} of mapped bills uncovered."))
                val short = facts.incomeShortfall(lines)
                val cash = facts.cashShortfall(lines)
                if (short != null && short > 0) add(say("Rencana melebihi estimasi pemasukan sebesar ${Money.format(short)}.",
                    "The plan exceeds estimated income by ${Money.format(short)}."))
                else if (cash != null && cash > 0) add(say("Kas tersedia saat analisis kurang ${Money.format(cash)}.",
                    "Recorded available cash falls short by ${Money.format(cash)}."))
                else if (facts.historicalIncome == null && facts.expectedIncome == null) add(say("Berapa pemasukan yang sudah pasti untuk bulan ini?",
                    "How much income is confirmed for the plan month?"))
                val cut = lines.filter { it.evidence?.discretionary == true }.filter { it.evidence?.historical?.let { value -> value > it.amount } == true }
                    .maxByOrNull { (it.evidence?.historical ?: 0)-it.amount }
                if (cut != null) add(say("Pengurangan terbesar ada di ${UiCopy.categoryLabel(cut.name,"id")}.",
                    "The largest discretionary reduction is in ${UiCopy.categoryLabel(cut.name,"en")}."))
            }
        }.joinToString(" ")
        return AiProposal(action="budget_plan",reply=report,requestId=id,date=plan.month,budgetPlan=plan)
    }
}
