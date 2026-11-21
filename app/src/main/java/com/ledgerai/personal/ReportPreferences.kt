package com.ledgerai.personal

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    val reduce = LocalV6ReduceMotion.current
    val haptic = LocalHapticFeedback.current
    val dark = MaterialTheme.colorScheme.background == Color.Black
    val innerStroke = if (dark) Color.White.copy(alpha = .08f) else MaterialTheme.colorScheme.outline.copy(alpha = .6f)
    val expenseCategories = remember(categories) {
        categories.filter { it.group == "Expense" && !it.archived }.distinctBy { Taxonomy.canonical(it.name) }
    }
    val liquidAccounts = remember(accounts) {
        accounts.filter { it.included && it.type in setOf("Bank","Cash","Savings","E-wallet") }
    }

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
        Panel {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                Box(Modifier.size(34.dp).background(Lavender.copy(alpha=.14f),CircleShape),contentAlignment=Alignment.Center){
                    Icon(CoolIcons.Shield,null,Modifier.size(17.dp),tint=MaterialTheme.colorScheme.primary)
                }
                Text(
                    v6Text(
                        "Pilihan ini hanya memengaruhi perhitungan laporan. Pengelompokan kategori dan saldo di buku catatan tetap sama.",
                        "These choices affect report calculations only. Ledger categories and balances stay the same."
                    ),
                    fontSize=12.sp,
                    lineHeight=18.sp,
                    color=MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        val essentialCount = essential.size
        val discretionaryCount = discretionary.size
        val categorySummary = if (essentialCount == 0 && discretionaryCount == 0) {
            v6Text("Ketuk kategori untuk memetakan esensial atau diskresioner.", "Tap a classification pill to map essential or discretionary spending.")
        } else {
            v6Text("$essentialCount esensial · $discretionaryCount diskresioner", "$essentialCount essential · $discretionaryCount discretionary")
        }
        V6PreferenceGroup(v6Text("Kategori pengeluaran","Expense categories"), categorySummary) {
            if (expenseCategories.isEmpty()) {
                Caption(v6Text("Belum ada kategori pengeluaran.","No expense categories yet."))
            }
            expenseCategories.forEachIndexed { index, row ->
                val name = Taxonomy.canonical(row.name)
                val current = when (name) {
                    in essential -> "essential"
                    in discretionary -> "discretionary"
                    else -> "unmapped"
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .testTag("report-cat-$name")
                        .padding(vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(categoryIcon(name), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(UiCopy.text(name), Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                    val positiveInk = if (dark) Mint else MaterialTheme.colorScheme.secondary
                    val positiveText = if (dark) BrightCardInk else Color.White
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            Triple("unmapped", v6Text("Belum","Unmapped"), MaterialTheme.colorScheme.onBackground to MaterialTheme.colorScheme.background),
                            Triple("essential", v6Text("Esensial","Essential"), Lavender to BrightCardInk),
                            Triple("discretionary", v6Text("Diskresioner","Discretionary"), positiveInk to positiveText)
                        ).forEach { (key, label, activeColors) ->
                            val isSelected = current == key
                            val bg by animateColorAsState(
                                if (isSelected) activeColors.first else Color.Transparent,
                                if (reduce) snap() else tween(160, easing = V6Ease),
                                label = "report cat bg"
                            )
                            val fg by animateColorAsState(
                                if (isSelected) activeColors.second else MaterialTheme.colorScheme.onSurfaceVariant,
                                if (reduce) snap() else tween(160, easing = V6Ease),
                                label = "report cat fg"
                            )
                            Surface(
                                onClick = {
                                    if (!isSelected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        when (key) {
                                            "essential" -> { essential = essential + name; discretionary = discretionary - name }
                                            "discretionary" -> { essential = essential - name; discretionary = discretionary + name }
                                            else -> { essential = essential - name; discretionary = discretionary - name }
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .semantics { role = Role.RadioButton; selected = isSelected },
                                shape = CircleShape,
                                color = bg,
                                contentColor = fg,
                                border = if (isSelected) null else BorderStroke(1.dp, innerStroke)
                            ) {
                                Box(Modifier.padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                                    Text(label, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
                if (index < expenseCategories.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = .3f))
                }
            }
        }

        V6PreferenceGroup(
            v6Text("Cadangan likuid","Accessible reserves"),
            v6Text("Rekening yang dipilih dihitung sebagai cadangan dana darurat.","Selected accounts are counted toward your emergency runway.")
        ) {
            if (liquidAccounts.isEmpty()) {
                Caption(v6Text("Belum ada rekening likuid yang disertakan.","No eligible liquid accounts found."))
            }
            liquidAccounts.forEachIndexed { index, account ->
                Toggle(account.name, UiCopy.text(account.type), account.id in reserves) { selected ->
                    reserves = if (selected) reserves + account.id else reserves - account.id
                }
                if (index < liquidAccounts.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = .3f))
                }
            }
        }

        V6PreferenceGroup(
            v6Text("Target pribadi","Personal targets"),
            v6Text("Persentase 0–100% dan target dana darurat 1–60 bulan.","Use 0–100% for ratios and 1–60 months for emergency reserve.")
        ) {
            CompositionLocalProvider(LocalV6InsideMenu provides true) {
                V6NumberField(v6Text("Target surplus kas (%)","Cash surplus target (%)"), surplus) { surplus = it }
                V6NumberField(v6Text("Batas pembayaran utang (%)","Debt service ceiling (%)"), debt) { debt = it }
                V6NumberField(v6Text("Target cadangan (bulan)","Emergency reserve target (months)"), emergency) { emergency = it }
            }
        }
        InlineValidationMessage(problem)
    }
}
