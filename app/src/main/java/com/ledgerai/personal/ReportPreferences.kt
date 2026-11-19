package com.ledgerai.personal

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import com.google.gson.Gson
import java.math.BigDecimal

data class ReportPreferences(
    val essential: Set<String> = emptySet(),
    val discretionary: Set<String> = emptySet(),
    val reserves: Set<String> = emptySet(),
    val cashSurplusTarget: Int? = null,
    val debtServiceCeiling: Int? = null,
    val emergencyTarget: Int? = null
) {
    companion object {
        fun decode(value: String?): ReportPreferences =
            runCatching { Gson().fromJson(value,ReportPreferences::class.java) }.getOrNull() ?: ReportPreferences()
    }
}

data class ReportHealth(
    val essentialBurden: BigDecimal?,
    val discretionaryBurden: BigDecimal?,
    val emergencyCostBasis: Long?,
    val emergencyReserve: Long?,
    val emergencyMonths: BigDecimal?,
    val preferences: ReportPreferences
)

@Composable
internal fun EditReportPreferences(vm: LedgerViewModel, dismiss: () -> Unit) {
    val saved by vm.reportPreferences.collectAsState()
    val categories by vm.categories.collectAsState()
    val accounts by vm.accounts.collectAsState()
    var essential by remember { mutableStateOf(saved.essential) }
    var discretionary by remember { mutableStateOf(saved.discretionary) }
    var reserves by remember { mutableStateOf(saved.reserves) }
    var surplus by remember { mutableStateOf(saved.cashSurplusTarget?.toString().orEmpty()) }
    var debt by remember { mutableStateOf(saved.debtServiceCeiling?.toString().orEmpty()) }
    var emergency by remember { mutableStateOf(saved.emergencyTarget?.toString().orEmpty()) }
    var problem by remember { mutableStateOf<String?>(null) }
    Form(v6Text("Dasar laporan","Reporting assumptions"),dismiss,fullScreen=true,footer={
        SaveButton(v6Text("Simpan pengaturan laporan","Save reporting assumptions")) {
            fun read(value: String, range: IntRange) = if (value.isBlank()) null else requireNotNull(value.toIntOrNull())
                .also { require(it in range) }
            val parsed = runCatching {
                ReportPreferences(essential,discretionary,reserves,read(surplus,0..100),read(debt,0..100),read(emergency,1..60))
            }.getOrNull()
            if (parsed == null) problem = v6Text("Gunakan 0–100% dan 1–60 bulan.","Use 0–100% and 1–60 months.")
            else { vm.saveReportPreferences(parsed); dismiss() }
        }
    }) {
        Caption(v6Text("Pilihan ini hanya memengaruhi perhitungan laporan. Pengelompokan kategori dan saldo di buku catatan tetap sama.",
            "These choices affect report calculations. Ledger categories and balances stay the same."))
        Text(v6Text("Kategori pengeluaran","Expense categories"))
        categories.filter { it.group == "Expense" }.forEach { row ->
            val name = Taxonomy.canonical(row.name)
            V6DetailLine(UiCopy.text(name),when(name){
                in essential -> v6Text("Esensial","Essential")
                in discretionary -> v6Text("Diskresioner","Discretionary")
                else -> v6Text("Belum dipetakan","Unmapped")
            })
            TextButton({
                when(name) {
                    in essential -> { essential = essential-name; discretionary = discretionary+name }
                    in discretionary -> discretionary = discretionary-name
                    else -> essential = essential+name
                }
            }) { Text(when(name) {
                in essential -> v6Text("Jadikan diskresioner","Mark discretionary")
                in discretionary -> v6Text("Hapus pemetaan","Clear mapping")
                else -> v6Text("Jadikan esensial","Mark essential")
            }) }
        }
        Text(v6Text("Cadangan likuid","Accessible reserves"))
        accounts.filter { it.included && it.type in setOf("Bank","Cash","Savings","E-wallet") }.forEach { account ->
            Toggle(account.name,v6Text("Masukkan sebagai cadangan darurat","Include as an emergency reserve"),account.id in reserves) { selected ->
                reserves = if (selected) reserves+account.id else reserves-account.id
            }
        }
        V6NumberField(v6Text("Target surplus kas (%)","Cash surplus target (%)"),surplus,{surplus=it})
        V6NumberField(v6Text("Batas pembayaran utang (%)","Debt service ceiling (%)"),debt,{debt=it})
        V6NumberField(v6Text("Target cadangan (bulan)","Emergency reserve target (months)"),emergency,{emergency=it})
        InlineValidationMessage(problem)
    }
}
