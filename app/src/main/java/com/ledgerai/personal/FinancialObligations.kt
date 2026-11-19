package com.ledgerai.personal

import java.time.LocalDate

data class ObligationResult(val rows: List<Bill>, val coverage: FinancialCoverage, val omittedSchedules: Boolean) {
    val unpaid: Long get() = rows.filter { it.status == "Active" }.map { it.amount }.sumMoney()
}

object FinancialObligations {
    fun alias(name: String): String = Taxonomy.normalized(name).filter { it.isLetterOrDigit() }

    fun read(snapshot: FinancialSnapshot, start: LocalDate, endExclusive: LocalDate, query: String = ""): ObligationResult {
        val key = alias(query)
        fun matches(value: String) = key.isEmpty() || alias(value).contains(key)
        val accounts = snapshot.accounts.filter { matches(it.name) || matches(it.provider) }
        val accountIds = accounts.mapTo(mutableSetOf()) { it.id }
        val exactAccounts = accounts.filter { key.isNotEmpty() && (alias(it.name) == key || alias(it.provider) == key) }.mapTo(mutableSetOf()) { it.id }
        val plans = snapshot.plans.filter {
            matches(it.name) || matches(it.counterparty) || it.loanAccount in accountIds
        }
        val planIds = plans.mapTo(mutableSetOf()) { it.id }
        fun matchesBill(bill: Bill) = matches(bill.name) || bill.loanAccount in accountIds ||
            (bill.installmentId in planIds) || bill.account in exactAccounts
        val stored = snapshot.bills.filter(::matchesBill)
        val templates = snapshot.templates
        val projected = mutableListOf<Bill>()
        var incomplete = false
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
                if (loops >= 10000) incomplete = true
            }
        }
        val rows = (stored + projected).filter {
            it.status in setOf("Active", "Paid") && it.due >= start.toString() && it.due < endExclusive.toString()
        }.sortedWith(compareBy<Bill> { it.due }.thenBy { it.id })
        if (key.isNotEmpty() && rows.isEmpty() && plans.isEmpty() && stored.isEmpty() && projected.isEmpty()) incomplete = true
        if (plans.any { plan -> plan.status == "Active" && snapshot.bills.none { it.installmentId == plan.id } }) incomplete = true
        if (endExclusive > maxEnd && templates.isNotEmpty()) incomplete = true
        if (snapshot.accounts.isEmpty() && rows.isEmpty()) incomplete = true
        return ObligationResult(rows, when {
            incomplete -> FinancialCoverage.INCOMPLETE
            rows.isEmpty() -> FinancialCoverage.EMPTY
            else -> FinancialCoverage.SUCCESS
        }, incomplete)
    }
}
