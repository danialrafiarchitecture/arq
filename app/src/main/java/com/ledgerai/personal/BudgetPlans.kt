package com.ledgerai.personal

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import androidx.room.withTransaction
import com.google.gson.Gson
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.YearMonth

enum class BudgetPlanState { DRAFT, APPROVED_UPCOMING, FUNDED, CONFLICT, REJECTED, CANCELED }

data class BudgetPlanLine(val key: String, val name: String, val amount: Long, val expected: Budget?, val evidence: BudgetLineEvidence? = null)
data class BudgetPlanProposal(val month: String, val lines: List<BudgetPlanLine>, val evidence: BudgetPlanningEvidence? = null, val revision: Int = 0)

@Entity(tableName = "budget_plans", indices = [Index("month")])
data class StoredBudgetPlan(
    @PrimaryKey val id: String,
    val month: String,
    val state: String,
    val payload: String,
    val version: Int,
    val updatedAt: Long,
    val envelope: Boolean,
    val conflict: String
) {
    fun proposal(): BudgetPlanProposal = Gson().fromJson(payload, BudgetPlanProposal::class.java)
}

@Dao
interface BudgetPlanDao {
    @Query("SELECT * FROM budget_plans ORDER BY updatedAt DESC")
    fun observe(): Flow<List<StoredBudgetPlan>>

    @Query("SELECT * FROM budget_plans WHERE id=:id")
    suspend fun get(id: String): StoredBudgetPlan?

    @Query("SELECT * FROM budget_plans WHERE state IN ('APPROVED_UPCOMING','CONFLICT')")
    suspend fun approved(): List<StoredBudgetPlan>

    @Upsert
    suspend fun put(plan: StoredBudgetPlan)
}

object BudgetPlanRules {
    const val MAX_LINES = 50

    fun recommend(snapshot: FinancialSnapshot, month: YearMonth, categories: List<Category>, selectedKeys: Set<String> = emptySet()): BudgetPlanProposal {
        val history = YearMonth.from(snapshot.today)
        val spending = (0L..2L).map { offset ->
            Finance.categoryTotals(snapshot.entries, history.minusMonths(offset), false, includeRefund = false, today = snapshot.today)
        }
        val lines = categories.filter { !it.archived && it.group == "Expense" && (selectedKeys.isEmpty() || it.key in selectedKeys) }
            .mapNotNull { category ->
                val name = Taxonomy.canonical(category.name)
                val samples = spending.mapNotNull { it[name] }
                if (samples.isEmpty() && category.key !in selectedKeys) return@mapNotNull null
                val expected = snapshot.budgets.singleOrNull { it.month == month.toString() && Taxonomy.canonical(it.category) == name }
                val amount = if (samples.isEmpty()) expected?.amount ?: 0L else
                    samples.map { it.toBigDecimal() }.reduce(java.math.BigDecimal::add)
                        .divide(samples.size.toBigDecimal(), 0, java.math.RoundingMode.HALF_UP).longValueExact()
                BudgetPlanLine(category.key, name, amount, expected)
            }.sortedBy { it.name }.take(MAX_LINES)
        return BudgetPlanProposal(month.toString(), lines)
    }

    fun resolve(proposal: BudgetPlanProposal, categories: List<Category>, existing: List<Budget>, id: String): List<Budget> {
        YearMonth.parse(proposal.month)
        require(proposal.lines.size in 1..MAX_LINES && proposal.lines.map { it.key }.distinct().size == proposal.lines.size) {
            "Choose one or more distinct budget categories."
        }
        val seen = mutableSetOf<String>()
        return proposal.lines.map { line ->
            val category = categories.singleOrNull { it.key == line.key && !it.archived && it.group == "Expense" }
                ?: throw BudgetPlanConflict("A budget category is no longer available.")
            val name = Taxonomy.canonical(category.name)
            if (!seen.add(name) || name != line.name) throw BudgetPlanConflict("A budget category changed. Review it again.")
            val current = existing.filter { it.month == proposal.month && Taxonomy.canonical(it.category) == name }
            if (current.size > 1 || current.singleOrNull() != line.expected) throw BudgetPlanConflict("An allocation changed. Review the plan again.")
            require(line.amount in 0..Money.MAX) { "Enter a valid amount for each category." }
            line.expected?.copy(amount = line.amount) ?: Budget(
                id = java.util.UUID.nameUUIDFromBytes("budget-plan|$id|${line.key}".toByteArray(Charsets.UTF_8)).toString(),
                category = name, amount = line.amount, month = proposal.month
            )
        }
    }
}

private class BudgetPlanConflict(message: String) : IllegalStateException(message)

/** Plans live beside the ledger and have no chat foreign key. Funding and its state update are atomic. */
class BudgetPlanRepository(private val db: LedgerDatabase) {
    private val gson = Gson()

    suspend fun stage(id: String, proposal: BudgetPlanProposal, envelope: Boolean, today: LocalDate = LocalDate.now()): StoredBudgetPlan = db.withTransaction {
        require(id.isNotBlank() && proposal.lines.size in 1..BudgetPlanRules.MAX_LINES)
        val month = YearMonth.parse(proposal.month)
        val current = YearMonth.from(today)
        db.budgetPlans().get(id)?.let { old ->
            val prior = old.proposal()
            if (old.state != BudgetPlanState.DRAFT.name || proposal.revision <= prior.revision) return@withTransaction old
            require(month in current..current.plusMonths(1)) { "Choose this month or next month." }
            require(prior.month == proposal.month && prior.lines.map { it.key to it.expected } == proposal.lines.map { it.key to it.expected }) {
                "This draft changed. Reopen it before continuing."
            }
            return@withTransaction old.next(BudgetPlanState.DRAFT,proposal).also { db.budgetPlans().put(it) }
        }
        require(month in current..current.plusMonths(1)) { "Choose this month or next month." }
        StoredBudgetPlan(id, proposal.month, BudgetPlanState.DRAFT.name, gson.toJson(proposal), 1, System.currentTimeMillis(), envelope, "").also {
            db.budgetPlans().put(it)
        }
    }

    suspend fun approve(
        id: String, version: Int, amounts: Map<String, Long>, envelope: Boolean,
        today: LocalDate = LocalDate.now(), reserveIds: Set<String> = emptySet()
    ): StoredBudgetPlan = update(id, version, setOf(BudgetPlanState.DRAFT, BudgetPlanState.APPROVED_UPCOMING, BudgetPlanState.FUNDED)) { old ->
        if (old.state == BudgetPlanState.FUNDED.name) {
            require(old.proposal().lines.associate { it.key to it.amount } == amounts) { "This plan was funded with a different amount." }
            return@update old
        }
        val proposal = old.proposal()
        require(amounts.keys == proposal.lines.map { it.key }.toSet()) { "Review every allocation in this plan." }
        val edited = proposal.copy(lines = proposal.lines.map { it.copy(amount = amounts.getValue(it.key)) })
        val month = YearMonth.parse(old.month)
        val current = YearMonth.from(today)
        val needsCash = old.envelope || envelope
        try {
            val ledger = db.ledger()
            val all = ledger.currentBudgets()
            val rows = BudgetPlanRules.resolve(edited, ledger.currentCategories(), all, id)
            if (month < current || month > current.plusMonths(1)) throw BudgetPlanConflict("This plan period has ended or is no longer available.")
            if (needsCash && month > current) {
                if (old.state == BudgetPlanState.APPROVED_UPCOMING.name) return@update old
                return@update old.next(BudgetPlanState.APPROVED_UPCOMING, edited, envelope = true)
            }
            if (needsCash) {
                val protected = reserveIds + proposal.evidence?.reserveIds.orEmpty()
                val accounts = ledger.currentAccounts().filterNot { it.id in protected }
                val entries = ledger.currentEntries()
                val targetIds = rows.mapTo(mutableSetOf()) { it.id }
                val before = Finance.availableToAssign(accounts, entries, all, today)
                val next = Finance.availableToAssign(accounts, entries, all.filterNot { it.id in targetIds } + rows, today)
                if (next < 0 && next < before) throw BudgetPlanConflict("Not enough recorded unassigned cash to fund all allocations.")
            }
            val payload = gson.toJson(edited)
            val saved = ReviewedMutation.commit(db, "budget-plan:$id", "budget_plan", id, payload) {
                rows.forEach { ledger.put(it) }
            }
            check(saved) { "Plan was already funded." }
            old.next(BudgetPlanState.FUNDED, edited, envelope = needsCash)
        } catch (error: BudgetPlanConflict) {
            old.next(BudgetPlanState.CONFLICT, edited, error.message.orEmpty(), needsCash)
        }
    }

    suspend fun refresh(id: String, version: Int): StoredBudgetPlan =
        update(id, version, setOf(BudgetPlanState.CONFLICT)) { old ->
            val proposal = old.proposal()
            val categories = db.ledger().currentCategories()
            val previous = db.ledger().currentBudgets()
            val lines = proposal.lines.map { line ->
                val category = categories.singleOrNull { it.key == line.key && !it.archived && it.group == "Expense" }
                    ?: error("A category is unavailable. Cancel this plan and prepare a new one.")
                val name = Taxonomy.canonical(category.name)
                val rows = previous.filter { it.month == proposal.month && Taxonomy.canonical(it.category) == name }
                require(rows.size <= 1) { "Resolve duplicate allocations before retrying." }
                line.copy(name = name, expected = rows.singleOrNull())
            }
            old.next(BudgetPlanState.DRAFT, proposal.copy(lines = lines))
        }

    suspend fun cancel(id: String, version: Int): StoredBudgetPlan =
        update(id, version, setOf(BudgetPlanState.DRAFT, BudgetPlanState.APPROVED_UPCOMING, BudgetPlanState.CONFLICT)) { old ->
            val result = if (old.state == BudgetPlanState.DRAFT.name) BudgetPlanState.REJECTED else BudgetPlanState.CANCELED
            old.next(result, old.proposal())
        }

    private suspend fun update(
        id: String, version: Int, allowed: Set<BudgetPlanState>,
        apply: suspend (StoredBudgetPlan) -> StoredBudgetPlan
    ): StoredBudgetPlan = db.withTransaction {
        val old = db.budgetPlans().get(id) ?: error("Budget plan is no longer available.")
        val current = BudgetPlanState.valueOf(old.state)
        require(current in allowed && (old.version == version || current == BudgetPlanState.FUNDED)) { "This budget plan changed. Open its latest review." }
        apply(old).also { if (it != old) db.budgetPlans().put(it) }
    }

    private fun StoredBudgetPlan.next(state: BudgetPlanState, proposal: BudgetPlanProposal, conflict: String = "", envelope: Boolean = this.envelope) =
        copy(state = state.name, payload = gson.toJson(proposal), version = Math.addExact(version, 1),
            updatedAt = System.currentTimeMillis(), envelope = envelope, conflict = conflict)
}
