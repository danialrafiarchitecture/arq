package com.ledgerai.personal

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import java.time.YearMonth

@Composable
internal fun BudgetPlanReview(
    vm: LedgerViewModel,
    id: String,
    proposed: BudgetPlanProposal?,
    dismiss: () -> Unit
) {
    val repository = remember(vm) { BudgetPlanRepository(vm.db) }
    val storedPlans by vm.budgetPlans.collectAsState()
    val envelope by vm.envelope.collectAsState()
    val hidden by vm.hidden.collectAsState()
    val stored = storedPlans.firstOrNull { it.id == id }
    var staged by remember(id) { mutableStateOf<StoredBudgetPlan?>(null) }
    val plan = listOfNotNull(stored, staged).maxByOrNull { it.version }
    var loading by remember(id) { mutableStateOf(false) }
    val problem by vm.actionError.collectAsState()
    LaunchedEffect(id,proposed?.revision) {
        if (proposed != null) vm.run { staged = repository.stage(id,proposed,vm.envelope.value) }
    }
    LaunchedEffect(problem) { if (problem != null) loading = false }
    val state = plan?.let { BudgetPlanState.valueOf(it.state) }
    val proposal = remember(plan) { plan?.proposal() }
    val month = proposal?.month?.let(YearMonth::parse)
    val isFuture = month != null && month > YearMonth.now()
    val needsCash = envelope || plan?.envelope == true
    val canApprove = state == BudgetPlanState.DRAFT || state == BudgetPlanState.APPROVED_UPCOMING && !isFuture
    var amounts by rememberSaveable(id, plan?.version) {
        mutableStateOf(ArrayList(proposal?.lines.orEmpty().map { Money.edit(it.amount) }))
    }
    Form(v6Text("Review rencana anggaran","Review budget plan"),dismiss,fullScreen=true,
        footer = if (canApprove) ({
            val label = when {
                loading -> v6Text("Menyimpan…","Saving…")
                isFuture && needsCash -> v6Text("Setujui rencana bulan depan","Approve upcoming plan")
                state == BudgetPlanState.APPROVED_UPCOMING -> v6Text("Danai semua alokasi","Fund all allocations")
                else -> v6Text("Simpan semua alokasi","Save all allocations")
            }
            SaveButton(label) {
                val current = proposal
                val row = plan
                if (loading || row == null) return@SaveButton
                vm.run {
                    loading = true
                    try {
                        val edited = requireNotNull(current).lines.mapIndexed { index, line -> line.key to Money.parse(amounts[index]) }.toMap()
                        val result = repository.approve(id,row.version,edited,vm.envelope.value,reserveIds=vm.reportPreferences.value.reserves)
                        staged = result
                        if(vm.memoryAccessible() && result.state in setOf("FUNDED","APPROVED_UPCOMING"))
                            vm.memoryStore().reviewedDecision(id+":approved",vm.activeChatSessionId,current.month,true)
                        if(result.state in setOf(BudgetPlanState.FUNDED.name,BudgetPlanState.APPROVED_UPCOMING.name) &&
                            vm.memoryAccessible() && vm.prefs.getBoolean("memoryBehavior",false)) {
                            val lowered=current.lines.any { it.evidence?.discretionary==true && edited.getValue(it.key)<it.amount }
                            val pattern=if(lowered)BudgetScenario.SAVINGS_FOCUSED else current.evidence?.scenario
                            if(pattern!=null)vm.memoryStore().behavior(id,vm.activeChatSessionId,pattern)
                        }
                        if (result.state == BudgetPlanState.FUNDED.name) {
                            vm.message.value = v6Text("Semua alokasi tersimpan.","All allocations were saved.")
                        } else if (result.state == BudgetPlanState.APPROVED_UPCOMING.name) {
                            vm.message.value = v6Text("Rencana disetujui. Danai setelah bulan dimulai.","Plan approved. Fund it after the month opens.")
                        }
                    } finally { loading = false }
                }
            }
        }) else null
    ) {
        if (plan == null || proposal == null || state == null) {
            Caption(v6Text("Memuat rencana…","Loading plan…"))
        } else Column(Modifier.testTag("budget-plan-review")) {
            V6DetailLine(v6Text("Periode","Period"),proposal.month)
            V6DetailLine(v6Text("Status","Status"),state.label())
            proposal.evidence?.let { facts ->
                val reviewLines = proposal.lines.mapIndexed { i, line ->
                    if (!canApprove) line else line.copy(amount = amounts.getOrNull(i)?.let { runCatching { Money.parse(it) }.getOrNull() } ?: line.amount)
                }
                V6DetailLine(v6Text("Total alokasi","Total allocations"),visibleMoney(hidden,reviewLines.map { it.amount }.sumMoney()))
                V6DetailLine(v6Text("Kewajiban di luar alokasi","Obligations outside allocations"),visibleMoney(hidden,facts.outsideAllocationObligations))
                V6DetailLine(v6Text("Target tabungan","Savings target"),visibleMoney(hidden,facts.savings))
                V6DetailLine(v6Text("Kebutuhan rencana","Plan requirement"),visibleMoney(hidden,facts.requirement(reviewLines)))
                if (facts.uncoveredBills(reviewLines) > 0) V6DetailLine(v6Text("Tagihan belum tercakup","Uncovered bills"),
                    visibleMoney(hidden,facts.uncoveredBills(reviewLines)))
                facts.cashShortfall(reviewLines)?.takeIf { it > 0 }?.let {
                    V6DetailLine(v6Text("Kekurangan kas saat analisis","Cash shortfall at analysis"),visibleMoney(hidden,it))
                }
                facts.incomeShortfall(reviewLines)?.takeIf { it > 0 }?.let {
                    V6DetailLine(v6Text("Kekurangan terhadap estimasi pemasukan","Shortfall against income estimate"),visibleMoney(hidden,it))
                }
                Caption(v6Text("Cakupan ${facts.observedMonths}/${facts.historyMonths} bulan. Estimasi pemasukan bukan saldo pendanaan.","Coverage ${facts.observedMonths}/${facts.historyMonths} months. Estimated income is not available funding."))
            }
            if (state == BudgetPlanState.DRAFT && proposal.evidence == null) Caption(v6Text(
                "Nominal awal menggunakan pengeluaran bruto pada bulan-bulan dengan catatan. Periksa kebutuhan sebelum menyetujui.",
                "Suggested amounts use gross spending for months with records. Review each amount before approving."
            ))
            if (needsCash && isFuture) Caption(v6Text(
                "Persetujuan menyimpan rencana. Dana kas tercatat akan diperiksa lagi saat bulan dimulai.",
                "Approval saves the plan. Recorded cash will be checked again after the month opens."
            ))
            proposal.lines.forEachIndexed { index,line ->
                key(line.key) {
                    if (canApprove) V6NumberField(UiCopy.text(line.name),amounts[index]) { value ->
                        amounts = ArrayList(amounts).apply { set(index,value) }
                    } else V6DetailLine(UiCopy.text(line.name),visibleMoney(hidden,line.amount))
                    line.evidence?.let { basis ->
                        val parts = buildList {
                            if (basis.essential) add(v6Text("Esensial","Essential"))
                            if (basis.discretionary) add(v6Text("Diskresioner","Discretionary"))
                            if (basis.obligations > 0) add(v6Text("Tagihan ${visibleMoney(hidden,basis.obligations)}","Bills ${visibleMoney(hidden,basis.obligations)}"))
                            if (basis.carried != 0L) add(v6Text("Rollover ${visibleMoney(hidden,basis.carried)}","Rollover ${visibleMoney(hidden,basis.carried)}"))
                            if (basis.seasonal != null) add(v6Text("Ada pola musiman","Seasonal pattern observed"))
                        }
                        if (parts.isNotEmpty()) Caption(parts.joinToString(" · "))
                    }
                }
            }
            if (state == BudgetPlanState.CONFLICT) {
                ErrorText(plan.conflict)
                TextButton({ vm.run { staged = repository.refresh(id,plan.version) } }) {
                    Text(v6Text("Tinjau ulang dengan catatan terbaru","Review with current records"))
                }
            }
            if (state in setOf(BudgetPlanState.DRAFT,BudgetPlanState.APPROVED_UPCOMING,BudgetPlanState.CONFLICT)) {
                TextButton({ if (!loading) vm.run { staged = repository.cancel(id,plan.version)
                    if(vm.memoryAccessible()) {
                        vm.memoryStore().reviewedDecision(id+":canceled",vm.activeChatSessionId,proposal.month,false)
                        if(state==BudgetPlanState.DRAFT && vm.prefs.getBoolean("memoryBehavior",false))vm.memoryStore().rejected(id+":reject",vm.activeChatSessionId)
                    } } }) {
                    Text(v6Text("Batalkan rencana","Cancel plan"))
                }
            }
        }
        InlineValidationMessage(problem)
    }
}

@Composable
internal fun BudgetPlanLinks(vm: LedgerViewModel) {
    val plans by vm.budgetPlans.collectAsState()
    val visible = plans.filter { it.state in setOf(BudgetPlanState.DRAFT.name,BudgetPlanState.APPROVED_UPCOMING.name,BudgetPlanState.CONFLICT.name) }
    var review by rememberSaveable { mutableStateOf<String?>(null) }
    if (visible.isNotEmpty()) V6MenuGroup {
        visible.take(8).forEach { plan ->
            V6Link(v6Text("Rencana anggaran ${plan.month}","Budget plan ${plan.month}"),CoolIcons.Calendar,
                BudgetPlanState.valueOf(plan.state).label()) { review = plan.id }
        }
    }
    review?.let { BudgetPlanReview(vm,it,null) { review = null } }
}

@Composable
internal fun BudgetPlanState.label(): String = when (this) {
    BudgetPlanState.DRAFT -> v6Text("Draft","Draft")
    BudgetPlanState.APPROVED_UPCOMING -> v6Text("Disetujui, menunggu pendanaan","Approved, awaiting funding")
    BudgetPlanState.FUNDED -> v6Text("Alokasi tersimpan","Allocations saved")
    BudgetPlanState.CONFLICT -> v6Text("Perlu ditinjau ulang","Review required")
    BudgetPlanState.REJECTED -> v6Text("Ditolak","Rejected")
    BudgetPlanState.CANCELED -> v6Text("Dibatalkan","Canceled")
}
