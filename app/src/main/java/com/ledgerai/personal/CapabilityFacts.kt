package com.ledgerai.personal

import java.time.YearMonth

enum class CapabilityDomain(val route: String) {
    ACCOUNTS("Accounts"), TRANSACTIONS("Transactions"), CATEGORIES("Rules"), RULES("Rules"),
    FLOW("Insight"), OVERVIEW("Insight"), BUDGETS("Monthly Budgets"), BILLS("Bills"), RECURRING("Bills"),
    LOANS("Loans"), PAYLATER("Loans"), SAVINGS("Accounts"), GOALS("Goals"),
    CASHBACK("Cashback"), CALENDAR("Calendar"), NOTIFICATIONS("Notifications"),
    AUTO_CAPTURE("Notifications"), INSIGHTS("Insight")
}

data class AgentNoticeFact(val id: String,val category: String,val state: String)
data class AgentSupplement(
    val rewards: List<PendingReward> = emptyList(),
    val inbox: List<AgentNoticeFact> = emptyList(),
    val inboxCount: Int = 0,
    val captureCount: Int = 0,
    val captureEnabled: Boolean = false
)

data class CapabilityRecord(
    val target: AgentTargetKind? = null,
    val id: String = "",
    val label: String,
    val amount: Long? = null,
    val date: String = "",
    val detail: String = ""
)

data class CapabilityFacts(
    val amounts: Map<String,Long> = emptyMap(),
    val counts: Map<String,Int> = emptyMap(),
    val records: List<CapabilityRecord> = emptyList(),
    val coverage: FinancialCoverage = FinancialCoverage.SUCCESS,
    val notes: List<String> = emptyList()
)

internal object CapabilityReader {
    fun read(
        domain: CapabilityDomain, snapshot: FinancialSnapshot, month: YearMonth,
        categories: List<Category>, rules: List<Rule>, query: String, preferences: ReportPreferences,
        mainScope: Boolean
    ): CapabilityFacts {
        val period = FinancePeriod.month(month,snapshot.today)
        val rows = FinancialActivity.rows(snapshot.entries,period)
        val asOf = minOf(period.endExclusive.minusDays(1),snapshot.today)
        val filter = Taxonomy.normalized(query)
        fun includes(vararg values: String) = filter.isBlank() || values.any { Taxonomy.normalized(it).contains(filter) }
        fun of(record: List<CapabilityRecord>, notes: List<String> = emptyList(), amounts: Map<String,Long> = emptyMap(),
               status: FinancialCoverage? = null): CapabilityFacts =
            CapabilityFacts(amounts,mapOf("matching_count" to record.size),record.take(12),
                status ?: if (record.isEmpty()) FinancialCoverage.EMPTY else FinancialCoverage.SUCCESS,notes)
        fun target(kind: AgentTargetKind,id: String,name: String,amount: Long? = null,date: String = "",detail: String = "") =
            CapabilityRecord(kind,id,name,amount,date,detail)
        fun bills(recurring: Boolean = false, credit: Boolean = false, calendared: Boolean = false, forcePayLater: Boolean = false): CapabilityFacts {
            val hasPayLater = snapshot.accounts.any {
                it.loanKind.equals("PayLater", true) ||
                    FinancialObligations.alias(it.name + it.provider).contains("paylater") ||
                    FinancialObligations.alias(it.name + it.provider).contains("kredivo")
            } || snapshot.plans.any { FinancialObligations.alias(it.name + it.counterparty).contains("paylater") }
            val effectiveQuery = if (forcePayLater && query.isBlank() && hasPayLater) "paylater" else query
            val facts = FinancialObligations.read(snapshot, period.start, period.endExclusive, effectiveQuery)
            val matching = facts.rows.filter {
                if (recurring) it.templateId.isNotBlank() || it.recurrence != "Once"
                else !credit || it.loanAccount.isNotBlank() || it.installmentId.isNotBlank() ||
                    FinancialObligations.alias(it.name).contains("paylater")
            }
            val names = matching.map { bill -> target(
                AgentTargetKind.BILL,bill.id,bill.name,bill.amount,bill.due,
                if (bill.id.isBlank()) "projected_occurrence" else bill.status
            ) }
            val known = matching.filter { it.status == "Active" }
            val status = when {
                facts.coverage == FinancialCoverage.INCOMPLETE -> FinancialCoverage.INCOMPLETE
                matching.isEmpty() -> FinancialCoverage.EMPTY
                else -> FinancialCoverage.SUCCESS
            }
            return of(names,buildList {
                add("Due amounts and dates describe obligations. Actual payment is separate.")
                if (calendared) add("Calendar evidence covers the app's tracked bill and installment occurrences.")
                if (status==FinancialCoverage.INCOMPLETE) add("Schedule or matching provider coverage is incomplete.")
            }, if (known.isEmpty() && status==FinancialCoverage.INCOMPLETE) emptyMap() else mapOf("unpaid_due" to known.map { it.amount }.sumMoney()),status)
        }
        return when (domain) {
            CapabilityDomain.ACCOUNTS, CapabilityDomain.SAVINGS -> {
                val accounts = snapshot.accounts.filter {
                    it.included && (domain != CapabilityDomain.SAVINGS || it.type == "Savings") && includes(it.name,it.provider)
                }
                val balances = Finance.balances(accounts,snapshot.entries,asOf)
                of(accounts.map { target(AgentTargetKind.ACCOUNT,it.id,it.name,balances[it.id],detail=it.type) },
                    listOf("Balances are tracked amounts through the selected cutoff; they do not establish spendable funds."),
                    status=if (accounts.isEmpty() && snapshot.accounts.isEmpty()) FinancialCoverage.INCOMPLETE else null)
            }
            CapabilityDomain.TRANSACTIONS -> {
                val matches = rows.filter { includes(it.merchant,it.category,it.type,snapshot.accounts.firstOrNull { a -> a.id==it.account }?.name.orEmpty()) }
                val totals = FinancialActivity.totals(matches)
                of(matches.sortedByDescending { it.date }.map { target(AgentTargetKind.TRANSACTION,it.id,it.merchant,it.amount,it.date,it.type) },
                    listOf("Income and net spending exclude transfers and repayment principal."),
                    mapOf("income" to totals.income,"net_spending" to totals.spending))
            }
            CapabilityDomain.CATEGORIES -> {
                val mapped = Finance.categoryTotals(rows,month,false,today=snapshot.today)
                of(categories.filter { !it.archived && includes(it.name,it.group) }.map {
                    CapabilityRecord(label=it.name,amount=mapped[Taxonomy.canonical(it.name)],detail=it.group)
                })
            }
            CapabilityDomain.RULES -> of(rules.filter { includes(it.contains,it.category) }.map {
                CapabilityRecord(label=it.contains.take(100),detail=it.category.take(100))
            },listOf("Saved merchant matching rules are shown as data. They do not authorize writes."))
            CapabilityDomain.FLOW -> {
                val totals = FinancialActivity.totals(rows)
                val prior = FinancialActivity.totals(FinancialActivity.rows(snapshot.entries,FinancePeriod.month(month.minusMonths(1),snapshot.today)))
                CapabilityFacts(mapOf("income" to totals.income,"net_spending" to totals.spending,"recorded_result" to totals.difference,
                    "prior_calendar_month_result" to prior.difference),
                    mapOf("record_count" to totals.count),coverage=if (rows.isEmpty()) FinancialCoverage.EMPTY else FinancialCoverage.SUCCESS,
                    notes=listOf("Net spending offsets refunds. Recorded result is not cash on hand."))
            }
            CapabilityDomain.OVERVIEW -> {
                val overview = FinancialOverviewProjection.project(snapshot, month, preferences)
                val topRecords = overview.topSpendingCategories.map {
                    CapabilityRecord(label = it.category, amount = it.amount, detail = "${it.sharePercent}% of spending")
                }
                CapabilityFacts(
                    amounts = mapOf(
                        "liquid_cash" to overview.liquidCash,
                        "protected_reserves" to overview.reservesTotal,
                        "income" to overview.income,
                        "spending" to overview.spending,
                        "net_flow" to overview.netFlow,
                        "total_unpaid_obligations" to overview.totalUnpaidObligations,
                        "paylater_unpaid" to overview.payLaterUnpaid,
                        "committed_budget_remaining" to overview.committedBudgetRemaining,
                        "safe_to_spend_after_obligations" to overview.safeAfterObligations,
                        "safe_to_spend_after_obligations_and_budgets" to overview.safeAfterObligationsAndBudgets
                    ),
                    counts = mapOf("top_categories" to topRecords.size, "missing_items" to overview.missingData.size),
                    records = topRecords,
                    coverage = if (snapshot.accounts.isEmpty() && overview.obligationsCoverage == FinancialCoverage.INCOMPLETE) {
                        FinancialCoverage.INCOMPLETE
                    } else {
                        FinancialCoverage.SUCCESS
                    },
                    notes = listOf("Multi-domain overview combines tracked cash, reserves, income/spending, reconciled obligations, and remaining budgets.") + overview.missingData
                )
            }
            CapabilityDomain.BUDGETS -> {
                val budget = Finance.budgetMonths(snapshot.budgets,snapshot.entries,month,snapshot.today).filter { includes(it.category) }
                of(budget.map { CapabilityRecord(label=it.category,amount=it.remaining,detail="remaining") },
                    listOf("Remaining equals assigned plus rollover and adjustments minus gross usage."),
                    mapOf("available" to budget.map { it.available }.sumMoney(),"used" to budget.map { it.spent }.sumMoney(),
                        "carried" to budget.map { it.carried }.sumMoney()))
            }
            CapabilityDomain.BILLS -> bills()
            CapabilityDomain.RECURRING -> bills(recurring=true)
            CapabilityDomain.PAYLATER -> bills(credit=true, forcePayLater=true)
            CapabilityDomain.CALENDAR -> bills(calendared=true)
            CapabilityDomain.LOANS -> {
                val relevant = snapshot.plans.filter { includes(it.name,it.counterparty,snapshot.accounts.firstOrNull { a -> a.id==it.loanAccount }?.provider.orEmpty()) }
                val due = bills(credit=true)
                val record = relevant.map { target(AgentTargetKind.LOAN,it.id,it.name,detail=it.status) }
                due.copy(counts=due.counts+("matching_plans" to record.size),records=(record+due.records).take(12))
            }
            CapabilityDomain.GOALS -> {
                val goals = snapshot.goals.filter { includes(it.name) }
                of(goals.map { target(AgentTargetKind.GOAL,it.id,it.name,
                    (it.target-Finance.goalSaved(it,snapshot.entries,snapshot.goals,asOf)).coerceAtLeast(0),it.due,"remaining") },
                    listOf("Planning for a goal never transfers funds."))
            }
            CapabilityDomain.CASHBACK -> {
                val source = snapshot.supplement ?: return CapabilityFacts(coverage=FinancialCoverage.INCOMPLETE,notes=listOf("Reward data is unavailable."))
                val pending = source.rewards.filter { it.status=="Pending" && includes(it.merchant) }
                of(pending.map { CapabilityRecord(label=it.merchant,amount=it.amount,detail=it.status) },
                    listOf("Pending cashback is not income. Received value comes from its linked ledger event."),
                    mapOf("pending" to pending.map { it.amount }.sumMoney()))
            }
            CapabilityDomain.NOTIFICATIONS, CapabilityDomain.AUTO_CAPTURE -> {
                require(mainScope) { "Open the main app for notification or capture context." }
                val source = snapshot.supplement ?: return CapabilityFacts(coverage=FinancialCoverage.INCOMPLETE,notes=listOf("Inbox data is unavailable."))
                val captured = domain == CapabilityDomain.AUTO_CAPTURE
                CapabilityFacts(counts=mapOf("unresolved_count" to if (captured) source.captureCount else source.inboxCount),
                    records=source.inbox.filter { !captured || it.category=="AUTO_CAPTURE" }.map {
                        target(AgentTargetKind.NOTICE,it.id,it.category,detail=it.state)
                    },
                    notes=listOf(if (captured && !source.captureEnabled) "Auto Capture is off. Existing unresolved reviews remain in the inbox."
                        else "Read-only inbox status. Source text, payment hints and protected fields are excluded."))
            }
            CapabilityDomain.INSIGHTS -> {
                val due = FinancialObligations.read(snapshot,period.start,period.endExclusive)
                val budget = Finance.budgetMonths(snapshot.budgets,snapshot.entries,month,snapshot.today)
                of(NativeOpportunities.find(due.rows,budget,month,snapshot.today).map {
                    CapabilityRecord(label=it.label,amount=it.amount,detail=it.kind.name)
                },listOf("Grounded in-app variance and due-date findings. Incomplete sources may hide other opportunities."))
            }
        }
    }
}
