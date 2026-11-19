package com.ledgerai.personal

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import java.time.YearMonth

@Composable
internal fun FlowFinancialDetails(vm: LedgerViewModel, report: FinancialReportSnapshot, tab: String, hidden: Boolean, navigate: (String) -> Unit) {
    var expanded by rememberSaveable(report.month.toString(),tab) { mutableStateOf(false) }
    var editPreferences by remember { mutableStateOf(false) }
    if (editPreferences) EditReportPreferences(vm) { editPreferences = false }
    val month = report.month
    val current = report.activity
    Panel(Modifier.testTag("flow-financial-details")) {
        TextButton({ expanded = !expanded }) {
            Text(if (expanded) v6Text("Tutup rincian","Hide details") else v6Text("Rincian keuangan","Financial details"))
        }
        if (expanded) {
            Caption(v6Text("$month · per ${report.period.asOf}","$month · as of ${report.period.asOf}"))
            if (report.period.provisional) Caption(v6Text("Periode sementara","Provisional period"))
            if (report.coverage == FinancialCoverage.INCOMPLETE) Caption(v6Text("Cakupan rekening belum lengkap.","Account coverage is incomplete."))
            when (tab) {
                "Income" -> {
                    report.incomeByCategory.entries.sortedByDescending { it.value }.take(8).forEach { (category, amount) ->
                        V6DetailLine(UiCopy.text(category),visibleMoney(hidden,amount))
                    }
                    report.incomeByCategory.maxByOrNull { it.value }?.let {
                        V6DetailLine(v6Text("Porsi kategori terbesar","Largest category share"),
                            if (hidden) "••••" else FinancialReport.ratio(it.value,current.income)?.let { value -> "$value%" } ?: "—")
                    }
                }
                "Spending" -> {
                    report.categories.filter { it.assigned != null }.sortedByDescending { it.variance }.take(8).forEach { row ->
                        V6DetailLine(UiCopy.text(row.name),visibleMoney(hidden,requireNotNull(row.variance)))
                    }
                    Caption(v6Text("Varians memakai pengeluaran bruto dikurangi alokasi.","Variance uses gross spending less assigned funds."))
                    TextButton({navigate("Monthly Budgets")}) { Text(v6Text("Buka anggaran","Open budgets")) }
                }
                else -> {
                    V6DetailLine(v6Text("Selisih Flow","Flow difference"),visibleMoney(hidden,current.difference))
                    report.position?.let {
                        V6DetailLine(v6Text("Saldo likuid tercatat","Tracked liquid balance"),visibleMoney(hidden,it.closing))
                        if (it.coverage == FinancialCoverage.SUCCESS) V6DetailLine(v6Text("Surplus kas setelah pokok utang","Cash surplus after debt principal"),visibleMoney(hidden,it.cash.surplus))
                        else Caption(v6Text("Arus kas belum sepenuhnya terekonsiliasi.","Cash movements are not fully reconciled."))
                    }
                    V6DetailLine(v6Text("Pergerakan neto ke tabungan","Net movement into savings"),report.verifiedSavingsMovement?.let { visibleMoney(hidden,it) } ?: "—")
                    report.debtDue.takeIf { it.rows.any { row -> row.status == "Active" } }?.let {
                        V6DetailLine(v6Text("Kewajiban belum dibayar","Recorded unpaid obligations"),visibleMoney(hidden,it.unpaid))
                        TextButton({navigate("Bills")}) { Text(v6Text("Buka tagihan","Open bills")) }
                    }
                    V6DetailLine(v6Text("Cakupan darurat (bulan)","Emergency coverage (months)"),
                        if (hidden) "â€¢â€¢â€¢â€¢" else report.health.emergencyMonths?.toPlainString() ?: "â€”")
                    TextButton({editPreferences=true}) { Text(v6Text("Atur dasar dan target laporan","Set report assumptions and targets")) }
                    if (report.debtDue.coverage == FinancialCoverage.INCOMPLETE) Caption(v6Text("Cakupan jadwal tagihan belum lengkap.","Bill schedule coverage is incomplete."))
                }
            }
        }
    }
}

@Composable
internal fun OpportunityLink(opportunity: FinanceOpportunity, hidden: Boolean, navigate: (String) -> Unit) {
    val title = if (opportunity.kind == OpportunityKind.DUE) v6Text("Segera jatuh tempo","Due soon")
        else v6Text("Melebihi anggaran","Over budget")
    V6Link(title,if(opportunity.kind == OpportunityKind.DUE) CoolIcons.Calendar else CoolIcons.Wallet,
        UiCopy.text(opportunity.label),visibleMoney(hidden,opportunity.amount)) { navigate(opportunity.kind.destination) }
}
