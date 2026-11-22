package com.ledgerai.personal

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.format.DateTimeFormatter

@Composable
internal fun FlowFinancialDetails(
    vm: LedgerViewModel,
    report: FinancialReportSnapshot,
    tab: String,
    hidden: Boolean,
    navigate: (String) -> Unit
) {
    var expanded by rememberSaveable(report.month.toString(), tab) { mutableStateOf(false) }
    var editPreferences by remember { mutableStateOf(false) }
    if (editPreferences) EditReportPreferences(vm) { editPreferences = false }
    val month = report.month
    val current = report.activity
    val reduce = LocalV6ReduceMotion.current
    val chevronRotation by animateFloatAsState(
        if (expanded) 180f else 0f,
        if (reduce) snap() else tween(240, easing = V6Ease),
        label = "financial details chevron"
    )
    val dark = MaterialTheme.colorScheme.background == Color.Black
    val positiveInk = if (dark) Mint else MaterialTheme.colorScheme.secondary
    val negativeInk = if (dark) Coral else MaterialTheme.colorScheme.error
    val innerBg = if (dark) Color.Black.copy(alpha = .45f) else MaterialTheme.colorScheme.background.copy(alpha = .8f)
    val innerStroke = if (dark) Color.White.copy(alpha = .07f) else MaterialTheme.colorScheme.outline.copy(alpha = .6f)
    val subtitlePreview = when (tab) {
        "Income" -> v6Text(
            "${report.incomeByCategory.size} sumber pemasukan",
            "${report.incomeByCategory.size} income sources"
        )
        "Spending" -> {
            val tracked = report.categories.count { it.assigned != null }
            v6Text("$tracked kategori beranggaran", "$tracked budgeted categories")
        }
        else -> v6Text(
            "Kas, tabungan & ketahanan",
            "Cash, savings & runway"
        )
    }

    Panel(Modifier.testTag("flow-financial-details")) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { expanded = !expanded }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier
                    .size(38.dp)
                    .background(Lavender.copy(alpha = .14f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(CoolIcons.Chart, null, Modifier.size(19.dp), tint = MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    v6Text("Rincian keuangan", "Financial details"),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    subtitlePreview,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (report.period.provisional) {
                Surface(shape = CircleShape, color = Lavender.copy(alpha = .14f)) {
                    Text(
                        v6Text("Sementara", "Provisional"),
                        Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Icon(
                CoolIcons.ChevronDown,
                if (expanded) v6Text("Tutup rincian", "Hide details") else v6Text("Lihat rincian", "Show details"),
                Modifier
                    .size(19.dp)
                    .graphicsLayer { rotationZ = chevronRotation },
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = if (reduce) fadeIn(snap()) else fadeIn(tween(200, 30)) + expandVertically(tween(260, easing = V6Ease)),
            exit = if (reduce) fadeOut(snap()) else fadeOut(tween(140)) + shrinkVertically(tween(220, easing = V6Ease))
        ) {
            Column(Modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = .4f))
                val monthLabel = month.format(DateTimeFormatter.ofPattern("MMM yyyy").withLocale(UiCopy.locale))
                val asOfLabel = report.period.asOf.format(DateTimeFormatter.ofPattern("d MMM").withLocale(UiCopy.locale))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        v6Text("$monthLabel · per $asOfLabel", "$monthLabel · as of $asOfLabel"),
                        Modifier.weight(1f),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (report.coverage == FinancialCoverage.INCOMPLETE) {
                        Surface(shape = CircleShape, color = negativeInk.copy(alpha = .14f)) {
                            Text(
                                v6Text("Cakupan parsial", "Partial coverage"),
                                Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = negativeInk
                            )
                        }
                    }
                }

                when (tab) {
                    "Income" -> {
                        val sorted = report.incomeByCategory.entries.sortedByDescending { it.value }.take(8)
                        val maxIncome = sorted.maxOfOrNull { it.value }?.coerceAtLeast(1L) ?: 1L
                        if (sorted.isEmpty()) {
                            Caption(v6Text("Belum ada pemasukan tercatat pada periode ini.", "No recorded income in this period."))
                        } else {
                            sorted.forEach { (category, amount) ->
                                val share = FinancialReport.ratio(amount, current.income)
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text(UiCopy.text(category), Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                        Text(
                                            visibleMoney(hidden, amount),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                                        )
                                        if (!hidden && share != null) {
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                "${share.toPlainString()}%",
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                                            )
                                        }
                                    }
                                    Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline.copy(alpha = .35f))) {
                                        Box(Modifier.fillMaxHeight().fillMaxWidth((amount.toFloat() / maxIncome).coerceIn(0f, 1f)).background(positiveInk, CircleShape))
                                    }
                                }
                            }
                            report.incomeByCategory.maxByOrNull { it.value }?.let { top ->
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = .3f))
                                FlowDetailRow(
                                    v6Text("Porsi kategori terbesar", "Largest category share"),
                                    if (hidden) "••••" else FinancialReport.ratio(top.value, current.income)?.let { "${UiCopy.text(top.key)} · $it%" } ?: "—"
                                )
                            }
                        }
                    }

                    "Spending" -> {
                        val budgeted = report.categories.filter { it.assigned != null }.sortedByDescending { it.variance }.take(8)
                        if (budgeted.isEmpty()) {
                            Caption(v6Text("Belum ada kategori dengan alokasi anggaran di periode ini.", "No categories have budget allocations in this period."))
                        } else {
                            budgeted.forEach { row ->
                                val assigned = requireNotNull(row.assigned)
                                val variance = requireNotNull(row.variance)
                                val over = variance > 0
                                val barColor = if (over) negativeInk else positiveInk
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(categoryIcon(row.name), null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(UiCopy.text(row.name), Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                        Surface(shape = CircleShape, color = if (hidden) innerBg else barColor.copy(alpha = .14f)) {
                                            Text(
                                                if (hidden) "••••" else (if (over) "+" else "") + visibleMoney(false, variance),
                                                Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (hidden) MaterialTheme.colorScheme.onSurface else barColor,
                                                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                                            )
                                        }
                                    }
                                    val ratio = if (assigned > 0) (row.gross.toFloat() / assigned).coerceIn(0f, 1f) else 0f
                                    Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline.copy(alpha = .35f))) {
                                        Box(Modifier.fillMaxHeight().fillMaxWidth(ratio).background(barColor, CircleShape))
                                    }
                                }
                            }
                        }
                        Caption(v6Text("Varians memakai pengeluaran bruto dikurangi alokasi.", "Variance uses gross spending less assigned funds."))
                        FlowActionTile(
                            icon = CoolIcons.Wallet,
                            title = v6Text("Buka anggaran bulanan", "Open monthly budgets"),
                            subtitle = v6Text("Sesuaikan alokasi dan rollover", "Adjust allocations and rollover"),
                            bg = innerBg,
                            stroke = innerStroke
                        ) { navigate("Monthly Budgets") }
                    }

                    else -> {
                        val pos = report.position
                        val surplusText = when {
                            pos == null -> "—"
                            pos.coverage == FinancialCoverage.SUCCESS -> visibleMoney(hidden, pos.cash.surplus)
                            else -> "—"
                        }
                        val runwayValue = if (hidden) "••••" else report.health.emergencyMonths?.let { "${it.toPlainString()} " + v6Text("bln", "mo") } ?: v6Text("Belum diatur", "Not set")
                        val runwayTarget = report.health.preferences.emergencyTarget
                        val runwayProgress = if (!hidden && report.health.emergencyMonths != null && runwayTarget != null && runwayTarget > 0) {
                            (report.health.emergencyMonths.toFloat() / runwayTarget).coerceIn(0f, 1f)
                        } else null

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                FlowKpiTile(
                                    label = v6Text("Saldo likuid", "Liquid balance"),
                                    value = pos?.closing?.let { visibleMoney(hidden, it) } ?: "—",
                                    icon = CoolIcons.Wallet,
                                    accent = MaterialTheme.colorScheme.primary,
                                    bg = innerBg,
                                    stroke = innerStroke,
                                    modifier = Modifier.weight(1f)
                                )
                                FlowKpiTile(
                                    label = v6Text("Surplus kas", "Cash surplus"),
                                    value = surplusText,
                                    badge = if (!hidden && report.ratioCashSurplus != null) "${report.ratioCashSurplus.toPlainString()}%" else null,
                                    icon = CoolIcons.Trending,
                                    accent = positiveInk,
                                    bg = innerBg,
                                    stroke = innerStroke,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                FlowKpiTile(
                                    label = v6Text("Ke tabungan", "Net savings"),
                                    value = report.verifiedSavingsMovement?.let { visibleMoney(hidden, it) } ?: "—",
                                    icon = CoolIcons.Savings,
                                    accent = positiveInk,
                                    bg = innerBg,
                                    stroke = innerStroke,
                                    modifier = Modifier.weight(1f)
                                )
                                FlowKpiTile(
                                    label = v6Text("Dana darurat", "Emergency runway"),
                                    value = runwayValue,
                                    progress = runwayProgress,
                                    icon = CoolIcons.Shield,
                                    accent = if (runwayProgress != null && runwayProgress >= 1f) positiveInk else MaterialTheme.colorScheme.primary,
                                    bg = innerBg,
                                    stroke = innerStroke,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            FlowDetailRow(
                                v6Text("Selisih Flow", "Flow difference"),
                                visibleMoney(hidden, current.difference),
                                valueColor = if (hidden) MaterialTheme.colorScheme.onSurface else if (current.difference >= 0) positiveInk else negativeInk
                            )
                            if (!hidden && report.ratioDebtService != null) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = .25f))
                                FlowDetailRow(
                                    v6Text("Rasio beban utang", "Debt service ratio"),
                                    "${report.ratioDebtService.toPlainString()}%"
                                )
                            }
                            if (!hidden && (report.health.essentialBurden != null || report.health.discretionaryBurden != null)) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = .25f))
                                val ess = report.health.essentialBurden?.toPlainString()?.let { "$it%" } ?: "—"
                                val disc = report.health.discretionaryBurden?.toPlainString()?.let { "$it%" } ?: "—"
                                FlowDetailRow(
                                    v6Text("Esensial · Diskresioner", "Essential · Discretionary"),
                                    "$ess · $disc"
                                )
                            }
                        }

                        if (pos != null && pos.coverage != FinancialCoverage.SUCCESS) {
                            Caption(v6Text("Arus kas belum sepenuhnya terekonsiliasi.", "Cash movements are not fully reconciled."))
                        }
                        if (report.debtDue.coverage == FinancialCoverage.INCOMPLETE) {
                            Caption(v6Text("Cakupan jadwal tagihan belum lengkap.", "Bill schedule coverage is incomplete."))
                        }

                        report.debtDue.takeIf { it.rows.any { row -> row.status == "Active" } }?.let { debt ->
                            FlowActionTile(
                                icon = CoolIcons.Receipt,
                                title = v6Text("Kewajiban belum dibayar", "Unpaid obligations"),
                                subtitle = visibleMoney(hidden, debt.unpaid),
                                bg = innerBg,
                                stroke = innerStroke,
                                accent = negativeInk
                            ) { navigate("Bills") }
                        }

                        val prefs = report.health.preferences
                        val mappedCount = prefs.essential.size + prefs.discretionary.size
                        val prefsSummary = if (mappedCount == 0 && prefs.reserves.isEmpty()) {
                            v6Text("Atur kategori esensial, cadangan & target", "Configure categories, reserves & targets")
                        } else {
                            v6Text(
                                "$mappedCount kategori · ${prefs.reserves.size} cadangan",
                                "$mappedCount mapped · ${prefs.reserves.size} reserves"
                            )
                        }
                        FlowActionTile(
                            icon = CoolIcons.Controls,
                            title = v6Text("Dasar & target laporan", "Report assumptions & targets"),
                            subtitle = prefsSummary,
                            bg = innerBg,
                            stroke = innerStroke
                        ) { editPreferences = true }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlowKpiTile(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    bg: Color,
    stroke: Color,
    modifier: Modifier = Modifier,
    badge: String? = null,
    progress: Float? = null
) {
    Surface(modifier = modifier, shape = RoundedCornerShape(16.dp), color = bg, border = BorderStroke(.5.dp, stroke)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, null, Modifier.size(14.dp), tint = accent)
                Text(label, Modifier.weight(1f), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (badge != null) {
                    Text(badge, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, color = accent, style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"))
                }
            }
            V6MoneyText(value, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (progress != null) {
                Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline.copy(alpha = .35f))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(progress).background(accent, CircleShape))
                }
            }
        }
    }
}

@Composable
private fun FlowDetailRow(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(label, Modifier.weight(1f), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun FlowActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    bg: Color,
    stroke: Color,
    accent: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit
) {
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = bg, border = BorderStroke(.5.dp, stroke)) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(32.dp).background(accent.copy(alpha = .14f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(icon, null, Modifier.size(16.dp), tint = accent)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(CoolIcons.ChevronRight, null, Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun OpportunityLink(opportunity: FinanceOpportunity, hidden: Boolean, navigate: (String) -> Unit) {
    val due = opportunity.kind == OpportunityKind.DUE
    val dark = MaterialTheme.colorScheme.background == Color.Black
    val accent = if (due) (if (dark) Coral else MaterialTheme.colorScheme.error) else MaterialTheme.colorScheme.primary
    val title = if (due) v6Text("Segera jatuh tempo", "Due soon") else v6Text("Melebihi anggaran", "Over budget")
    val stroke = if (dark) Color.White.copy(alpha = .07f) else MaterialTheme.colorScheme.outline.copy(alpha = .75f)
    Surface(onClick = { navigate(opportunity.kind.destination) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(.5.dp, stroke)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(38.dp).background(accent.copy(alpha = .14f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                Icon(if (due) CoolIcons.Calendar else CoolIcons.Wallet, null, Modifier.size(19.dp), tint = accent)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(UiCopy.text(opportunity.label), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(visibleMoney(hidden, opportunity.amount), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = accent, style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"))
            Icon(CoolIcons.ChevronRight, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
