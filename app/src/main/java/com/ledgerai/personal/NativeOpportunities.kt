package com.ledgerai.personal

import java.time.LocalDate
import java.time.YearMonth

enum class OpportunityKind(val destination: String) { DUE("Bills"), VARIANCE("Monthly Budgets") }

data class FinanceOpportunity(val kind: OpportunityKind, val key: String, val label: String, val amount: Long)

object NativeOpportunities {
    fun find(bills: List<Bill>, budgets: List<Finance.BudgetMonth>, month: YearMonth, today: LocalDate): List<FinanceOpportunity> {
        val candidates = mutableListOf<FinanceOpportunity>()
        if (month == YearMonth.from(today)) bills.asSequence().filter {
            it.status == "Active" && it.id.isNotBlank() && it.due >= today.toString() && it.due <= today.plusDays(3).toString()
        }.minByOrNull { it.due }?.let { item ->
            candidates += FinanceOpportunity(OpportunityKind.DUE, "due:${item.id}:${item.due}", item.name, item.amount)
        }
        budgets.asSequence().filter { it.available > 0 && it.spent > it.available }.maxByOrNull { it.spent-it.available }?.let {
            candidates += FinanceOpportunity(OpportunityKind.VARIANCE,"variance:$month:${it.category}",it.category,it.spent-it.available)
        }
        return candidates
    }
}
