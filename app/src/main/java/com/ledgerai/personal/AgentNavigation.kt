package com.ledgerai.personal

enum class AgentTargetKind(val route: String, val token: String) {
    TRANSACTION("Transactions","t"), ACCOUNT("Accounts","a"), LOAN("Loans","l"),
    BILL("Bills","b"), GOAL("Goals","g"), NOTICE("Notifications","n")
}

data class AgentNavigationTarget(val kind: AgentTargetKind, val id: String)

internal fun FinancialSnapshot.resolveTarget(page: String, reference: String): AgentNavigationTarget {
    val kind = AgentTargetKind.entries.singleOrNull { it.route == page && it != AgentTargetKind.NOTICE }
        ?: error("This page does not support a record target.")
    val ids = when (kind) {
        AgentTargetKind.TRANSACTION -> entries.filterNot { it.deleted }.map { it.id }
        AgentTargetKind.ACCOUNT -> accounts.map { it.id }
        AgentTargetKind.LOAN -> plans.map { it.id }
        AgentTargetKind.BILL -> bills.map { it.id }
        AgentTargetKind.GOAL -> goals.map { it.id }
        AgentTargetKind.NOTICE -> emptyList()
    }
    val id = AgentReferences.resolve(kind.token, reference, ids) ?: ids.singleOrNull { it == reference }
        ?: error("The requested record is unavailable or ambiguous.")
    require(id.isNotBlank())
    return AgentNavigationTarget(kind,id)
}

internal suspend fun LedgerViewModel.openAgentTarget(target: AgentNavigationTarget): Boolean {
    if (quickAskOnly && target.kind != AgentTargetKind.TRANSACTION && target.kind != AgentTargetKind.LOAN) return false
    val ledger = db.ledger()
    val found = when (target.kind) {
        AgentTargetKind.TRANSACTION -> ledger.entry(target.id)?.takeUnless { it.deleted } != null
        AgentTargetKind.ACCOUNT -> ledger.currentAccounts().any { it.id == target.id }
        AgentTargetKind.LOAN -> ledger.currentInstallments().any { it.id == target.id }
        AgentTargetKind.BILL -> ledger.bill(target.id) != null
        AgentTargetKind.GOAL -> ledger.currentGoals().any { it.id == target.id }
        AgentTargetKind.NOTICE -> db.capture().notice(target.id) != null
    }
    if (!found) return false
    when (target.kind) {
        AgentTargetKind.TRANSACTION -> openEntry(target.id)
        AgentTargetKind.LOAN -> openLoanPlan(target.id)
        AgentTargetKind.NOTICE -> requestedNotice.value = target.id
        else -> requestedAgentTarget.value = target
    }
    return true
}
