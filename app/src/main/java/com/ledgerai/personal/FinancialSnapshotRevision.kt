package com.ledgerai.personal

import com.google.gson.Gson
import java.security.MessageDigest
import java.time.ZoneId

internal object FinancialSnapshotRevision {
    fun calculate(snapshot: FinancialSnapshot): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val gson = Gson()
        fun add(value: Any) {
            digest.update(gson.toJson(value).toByteArray(Charsets.UTF_8))
            digest.update(0.toByte())
        }
        add(snapshot.today.toString())
        add(ZoneId.systemDefault().id)
        snapshot.accounts.sortedBy { it.id }.forEach(::add)
        snapshot.entries.sortedBy { it.id }.forEach(::add)
        snapshot.bills.sortedBy { it.id }.forEach(::add)
        snapshot.budgets.sortedBy { it.id }.forEach(::add)
        snapshot.goals.sortedBy { it.id }.forEach(::add)
        snapshot.plans.sortedBy { it.id }.forEach(::add)
        snapshot.templates.sortedBy { it.id }.forEach(::add)
        snapshot.supplement?.let { supplement ->
            add(supplement.copy(rewards=supplement.rewards.sortedBy { it.id },inbox=supplement.inbox.sortedBy { it.id }))
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
