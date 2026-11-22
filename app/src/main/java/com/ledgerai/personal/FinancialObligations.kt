package com.ledgerai.personal

import java.time.LocalDate

data class ObligationContribution(
    val sourceType: String,
    val id: String,
    val provider: String,
    val amount: Long,
    val status: String
)

data class ObligationResult(
    val rows: List<Bill>,
    val coverage: FinancialCoverage,
    val omittedSchedules: Boolean,
    val contributions: List<ObligationContribution> = emptyList(),
    val incompleteReasons: List<String> = emptyList()
) {
    val unpaid: Long get() = rows.filter { it.status == "Active" }.map { it.amount }.sumMoney()
}

object FinancialObligations {
    private val payLaterProviderAliases = setOf(
        "paylater", "spaylater", "shopeepaylater", "gopaylater", "kredivo",
        "akulaku", "indodana", "atome", "ovopaylater", "travelokapaylater",
        "lazpaylater", "tiktokpaylater", "bcapaylater", "allopaylater", "livinpaylater"
    )

    fun alias(name: String): String = Taxonomy.normalized(name).filter { it.isLetterOrDigit() }

    private fun isPayLaterQuery(key: String): Boolean =
        key.isNotEmpty() && (key.contains("paylater") || payLaterProviderAliases.any { key.contains(it) })

    private fun isPayLaterAccount(account: Account): Boolean {
        if (account.loanKind.equals("PayLater", ignoreCase = true)) return true
        val combined = alias(account.name) + alias(account.provider)
        return payLaterProviderAliases.any { combined.contains(it) }
    }

    private fun billVersionRank(id: String): Int =
        Regex("-v(\\d+)-").find(id)?.groupValues?.get(1)?.toIntOrNull() ?: 1

    fun read(snapshot: FinancialSnapshot, start: LocalDate, endExclusive: LocalDate, query: String = ""): ObligationResult {
        val key = alias(query)
        val payLaterScoped = key == "paylater"
        fun matches(value: String) = key.isEmpty() || alias(value).contains(key)
        val accounts = snapshot.accounts.filter { account ->
            if (payLaterScoped) isPayLaterAccount(account)
            else matches(account.name) || matches(account.provider) ||
                (isPayLaterQuery(key) && isPayLaterAccount(account))
        }
        val accountIds = accounts.mapTo(mutableSetOf()) { it.id }
        val exactAccounts = accounts.filter {
            key.isNotEmpty() && (alias(it.name) == key || alias(it.provider) == key)
        }.mapTo(mutableSetOf()) { it.id }
        val activePlans = snapshot.plans.filter { it.status == "Active" }
        val closedPlanIds = snapshot.plans.filter { it.status in setOf("Closed", "Cancelled", "Replaced") }
            .mapTo(mutableSetOf()) { it.id }
        val plans = activePlans.filter {
            if (payLaterScoped) it.loanAccount in accountIds || alias(it.name).contains("paylater") || alias(it.counterparty).contains("paylater")
            else matches(it.name) || matches(it.counterparty) || it.loanAccount in accountIds
        }
        val planIds = plans.mapTo(mutableSetOf()) { it.id }
        fun matchesBill(bill: Bill): Boolean {
            if (bill.installmentId.isNotBlank() && bill.installmentId in closedPlanIds) return false
            if (payLaterScoped) {
                val payLaterAliasMatch = alias(bill.name).contains("paylater")
                return bill.loanAccount in accountIds || bill.installmentId in planIds || payLaterAliasMatch
            }
            return matches(bill.name) || bill.loanAccount in accountIds ||
                (bill.installmentId in planIds) || bill.account in exactAccounts
        }
        val storedRaw = snapshot.bills.filter(::matchesBill)
        val templates = snapshot.templates
        val projected = mutableListOf<Bill>()
        var incomplete = false
        val reasons = mutableListOf<String>()
        val materialized = snapshot.bills.mapTo(mutableSetOf()) {
            if (it.templateId.isEmpty()) it.id else "${it.templateId}|${it.due}"
        }
        // Projection is read-only and bounded. Existing occurrences win, including paused/skipped records.
        val maxEnd = snapshot.today.plusMonths(12).plusDays(1)
        val through = minOf(endExclusive, maxEnd)
        for (template in templates) {
            val series = runCatching { BillOccurrences.series(template) }.getOrNull()
            if (series == null) {
                incomplete = true
                reasons += "Invalid recurring bill template schedule"
                continue
            }
            if (series.status != "Active") continue
            val revisions = series.revisions.sortedBy { it.effectiveFrom }
            for ((index, revision) in revisions.withIndex()) {
                val bill = revision.bill
                if (!matchesBill(bill)) continue
                val end = minOf(through.toString(), revisions.getOrNull(index + 1)?.effectiveFrom ?: through.toString())
                val first = runCatching { LocalDate.parse(bill.due) }.getOrNull()
                if (first == null) {
                    incomplete = true
                    reasons += "Invalid recurring bill due date"
                    continue
                }
                var due: LocalDate = first
                var loops = 0
                while (due.toString() < end && loops++ < 10000) {
                    val date = due.toString()
                    if (due >= maxOf(start, snapshot.today) && date >= revision.effectiveFrom && materialized.add("${template.id}|$date")) {
                        projected += bill.copy(id = "", due = date, status = "Active", templateId = template.id)
                    }
                    val next = Finance.nextDate(due, bill.recurrence, bill.anchor)
                    if (next <= due) break
                    due = next
                }
                if (loops >= 10000) {
                    incomplete = true
                    reasons += "Recurring bill projection exceeded safety bound"
                }
            }
        }

        val combinedInRange = (storedRaw + projected).filter {
            it.status in setOf("Active", "Paid") && it.due >= start.toString() && it.due < endExclusive.toString()
        }

        // Canonical reconciliation:
        // 1) Deduplicate installment bills sharing the same (installmentId, due) while preserving distinct plans on the same provider.
        val dedupedInstallmentKeys = mutableMapOf<String, Bill>()
        val nonInstallmentRows = mutableListOf<Bill>()
        for (bill in combinedInRange) {
            if (bill.installmentId.isNotBlank()) {
                val slotKey = "${bill.installmentId}|${bill.due}"
                val existing = dedupedInstallmentKeys[slotKey]
                if (existing == null ||
                    (bill.status == "Active" && existing.status != "Active") ||
                    billVersionRank(bill.id) > billVersionRank(existing.id)
                ) {
                    dedupedInstallmentKeys[slotKey] = bill
                }
            } else {
                nonInstallmentRows += bill
            }
        }
        val activeInstallmentsAll = snapshot.bills.filter {
            it.status == "Active" && it.installmentId.isNotBlank() && it.installmentId !in closedPlanIds
        }

        // 2) Reconcile synthetic residual `credit-<loan.id>` bills against live unallocated credit principal so active plans are never double-counted.
        val reconciledNonInstallments = nonInstallmentRows.mapNotNull { bill ->
            val loanId = bill.loanAccount
            if (bill.id == "credit-$loanId" && loanId.isNotBlank() && bill.status == "Active") {
                val loanAccount = snapshot.accounts.firstOrNull { it.id == loanId && it.type == "Credit" }
                val loanInstallments = activeInstallmentsAll.filter { it.loanAccount == loanId }
                if (loanAccount != null && loanInstallments.isNotEmpty()) {
                    val rawOwed = -Finance.balance(loanAccount, snapshot.entries)
                    val reservedPrincipal = loanInstallments.sumOf {
                        if (it.principalAmount > 0L) it.principalAmount else it.amount
                    }
                    val closedDeleted = snapshot.bills.filter { b ->
                        b.loanAccount == loanId && b.status == "Deleted" &&
                            snapshot.plans.any { p -> p.id == b.installmentId && p.status == "Closed" }
                    }.sumOf { it.principalAmount }
                    val residual = (rawOwed - reservedPrincipal - closedDeleted).coerceAtLeast(0L)
                    when {
                        residual == 0L -> null
                        residual < bill.amount -> bill.copy(amount = residual)
                        else -> bill
                    }
                } else {
                    bill
                }
            } else {
                bill
            }
        }

        val rows = (reconciledNonInstallments + dedupedInstallmentKeys.values)
            .sortedWith(compareBy<Bill> { it.due }.thenBy { it.id })

        val accountById = snapshot.accounts.associateBy { it.id }
        val contributions = rows.map { bill ->
            val providerName = accountById[bill.loanAccount]?.let { it.provider.ifBlank { it.name } }
                ?: accountById[bill.account]?.name
                ?: ""
            val sourceType = when {
                bill.id == "credit-${bill.loanAccount}" -> "credit_residual_bill"
                bill.installmentId.isNotBlank() -> "installment_bill"
                bill.templateId.isNotBlank() -> "recurring_bill"
                else -> "standalone_bill"
            }
            ObligationContribution(sourceType, bill.id, providerName, bill.amount, bill.status)
        }

        if (key.isNotEmpty() && rows.isEmpty() && plans.isEmpty() && storedRaw.isEmpty() && projected.isEmpty()) {
            incomplete = true
            reasons += "No matching account or plan found for query"
        }
        if (plans.any { plan -> plan.status == "Active" && snapshot.bills.none { it.installmentId == plan.id && it.status in setOf("Active", "Paid") } }) {
            incomplete = true
            reasons += "Active installment plan has missing scheduled bills"
        }
        if (endExclusive > maxEnd && templates.isNotEmpty()) {
            incomplete = true
            reasons += "Query range exceeds 12-month projection window"
        }
        if (snapshot.accounts.isEmpty() && rows.isEmpty()) {
            incomplete = true
            reasons += "No accounts recorded"
        }
        return ObligationResult(
            rows = rows,
            coverage = when {
                incomplete -> FinancialCoverage.INCOMPLETE
                rows.isEmpty() -> FinancialCoverage.EMPTY
                else -> FinancialCoverage.SUCCESS
            },
            omittedSchedules = incomplete,
            contributions = contributions,
            incompleteReasons = reasons.distinct()
        )
    }
}
