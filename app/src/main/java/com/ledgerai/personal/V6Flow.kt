package com.ledgerai.personal

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

@Composable fun V6Flow(vm:LedgerViewModel,navigate:(String)->Unit,ask:()->Unit) {
    val index by vm.entryIndex.collectAsState();val tab by vm.insightTab.collectAsState();val month by vm.insightMonth.collectAsState();val hidden by vm.hidden.collectAsState();val accounts by vm.accounts.collectAsState()
    val mode=tab.takeIf {it in listOf("Income","Spending")}?:"Overview"
    V6Heading("Flow",v6Text("Kenali aliran uangmu.","Know your money flow."))
    V6SegmentedTabs(listOf("Overview","Income","Spending"),mode,{vm.insightTab.value=it}){if(it=="Spending")UiCopy.text("Expense")else UiCopy.text(it)}
    MonthPicker(month,index.months){vm.insightMonth.value=it}
    val entries by vm.entries.collectAsState()
    val budgets by vm.budgets.collectAsState()
    val bills by vm.bills.collectAsState()
    val goals by vm.goals.collectAsState()
    val plans by vm.installments.collectAsState()
    val preferences by vm.reportPreferences.collectAsState()
    val snapshotState by produceState<FinancialSnapshot?>(null,entries,accounts,budgets,bills,goals,plans){
        value = vm.financialSnapshot()
    }
    val computed by produceState<FinancialReportSnapshot?>(null,entries,accounts,budgets,bills,goals,plans,month,mode,preferences){
        val snapshot = vm.financialSnapshot()
        value=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default){FinancialReport.create(snapshot,month,mode,preferences)}
    }
    val report = computed?.takeIf { it.month == month }
    if(report==null){
        Panel {
            Caption(v6Text("Menghitung ringkasan periode…","Preparing period summary…"))
        }
        return
    }
    val healthSummary = remember(report, snapshotState, preferences) {
        snapshotState?.let { FlowHealthAnalytics.analyze(report, it, preferences) }
    }
    val model=report.chart
    val data=model.chart
    val total=if(data.cutoff>0)data.current[data.cutoff-1]else 0L
    val dark=MaterialTheme.colorScheme.background==androidx.compose.ui.graphics.Color.Black
    val positiveInk=if(dark)Mint else MaterialTheme.colorScheme.secondary
    val negativeInk=if(dark)Coral else MaterialTheme.colorScheme.error
    val innerBg=if(dark)androidx.compose.ui.graphics.Color.Black.copy(alpha=.45f) else MaterialTheme.colorScheme.background.copy(alpha=.8f)
    val innerStroke=if(dark)androidx.compose.ui.graphics.Color.White.copy(alpha=.07f) else MaterialTheme.colorScheme.outline.copy(alpha=.6f)
    Column(Modifier.testTag("flow-highlight-card")){
        GradientSummaryCard(
            when(mode){
                "Income"->v6Text("Total pemasukan","Total income")
                "Spending"->v6Text("Pengeluaran bersih","Net spending")
                else->v6Text("Selisih pemasukan & pengeluaran","Income minus spending")
            },
            hidden,
            {vm.setting("hidden",!hidden)}
        ){
            V6MoneyText(visibleMoney(hidden,total),fontSize=32.sp,fontWeight=FontWeight.SemiBold)
            if(mode=="Overview"){
                val positive=total>=0
                val statusInk=if(positive)positiveInk else negativeInk
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Surface(shape=CircleShape,color=statusInk.copy(alpha=.14f),border=BorderStroke(.5.dp,statusInk.copy(alpha=.25f))){
                        Row(Modifier.padding(horizontal=10.dp,vertical=5.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
                            Icon(if(positive)CoolIcons.Trending else CoolIcons.Outgoing,null,Modifier.size(13.dp),tint=statusInk)
                            Text(v6Text(if(positive)"Surplus tercatat"else"Defisit tercatat",if(positive)"Recorded surplus"else"Recorded deficit"),fontSize=10.sp,fontWeight=FontWeight.SemiBold,color=statusInk)
                        }
                    }
                    if(!hidden && report.activity.income>0){
                        FinancialReport.ratio(report.activity.difference,report.activity.income)?.let {rate->
                            Surface(shape=CircleShape,color=innerBg,border=BorderStroke(.5.dp,innerStroke)){
                                Text("${rate.toPlainString()}% "+v6Text("neto","net"),Modifier.padding(horizontal=10.dp,vertical=5.dp),fontSize=10.sp,fontWeight=FontWeight.Medium,color=MaterialTheme.colorScheme.onSurfaceVariant,style=LocalTextStyle.current.copy(fontFeatureSettings="tnum"))
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    Surface(Modifier.weight(1f),shape=RoundedCornerShape(16.dp),color=innerBg,border=BorderStroke(.5.dp,innerStroke)){
                        Column(Modifier.padding(horizontal=12.dp,vertical=10.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                Box(Modifier.size(6.dp).background(positiveInk,CircleShape))
                                Text(UiCopy.text("Income"),fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            V6MoneyText(visibleMoney(hidden,report.activity.income),fontSize=14.sp,fontWeight=FontWeight.SemiBold)
                        }
                    }
                    Surface(Modifier.weight(1f),shape=RoundedCornerShape(16.dp),color=innerBg,border=BorderStroke(.5.dp,innerStroke)){
                        Column(Modifier.padding(horizontal=12.dp,vertical=10.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                Box(Modifier.size(6.dp).background(Lavender,CircleShape))
                                Text(UiCopy.text("Expense"),fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            V6MoneyText(visibleMoney(hidden,report.activity.spending),fontSize=14.sp,fontWeight=FontWeight.SemiBold)
                        }
                    }
                }
            }
            HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha=.5f))
            ContextInsightContent(vm,mode,month,ask,presentation={text,generated,loading->
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
                    Icon(CoolIcons.Sparkles,null,Modifier.size(16.dp),tint=MaterialTheme.colorScheme.primary)
                    Text(if(generated||loading)"arq. insight"else v6Text("Ringkasan catatan","Record summary"),fontSize=11.sp,fontWeight=FontWeight.SemiBold)
                }
                Text(text,fontSize=13.sp,lineHeight=20.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                if(loading)V6ResponseDots()
            })
        }
    }
    V6ComparisonGraph(data,hidden)
    if (mode == "Overview" && healthSummary != null) {
        FlowHealthScorecard(healthSummary, report, hidden, positiveInk, negativeInk, innerBg, innerStroke)
    }
    V6PeriodTable(model,mode,hidden)
    FlowFinancialDetails(vm,report,mode,hidden,navigate)
    val opportunities = remember(report,budgets,entries) {
        NativeOpportunities.find(report.debtDue.rows,Finance.budgetMonths(budgets,entries,month,report.period.asOf),month,report.period.asOf)
    }
    if (mode == "Overview") opportunities.firstOrNull()?.let { OpportunityLink(it,hidden,navigate) }
    if(mode!="Overview"){
        val categoryTotals = remember(report,mode) {
            val totals = if (mode == "Income") report.incomeByCategory else report.categories.associate { it.name to it.net }
            totals.toList().sortedByDescending { it.second }
        }
        val groups=categoryTotals.filter {it.second>0}
        var category by remember(month,mode){mutableStateOf<String?>(null)}
        Panel {
            CategorySummary(total,groups,mode=="Income",hidden){category=groups.getOrNull(it)?.first}
            categoryTotals.filter {it.second<0}.forEach {Caption("${UiCopy.text(it.first)} · ${visibleMoney(hidden,it.second)}")}
        }
        category?.let {name->Form(UiCopy.text(name),{category=null}){
            V6MoneyText(visibleMoney(hidden,categoryTotals.firstOrNull {it.first==name}?.second?:0),fontSize=28.sp,fontWeight=FontWeight.Bold)
            val rows=index.month(month).filter {e->if(mode=="Income")Taxonomy.canonical(e.category)==name&&e.type=="Income"else Finance.spent(listOf(e),name,month)!=0L}
            rows.take(80).forEach {entry->EntryRow(if(mode=="Income")entry else entry.copy(amount=kotlin.math.abs(Finance.spent(listOf(entry),name,month)),category=name),accounts,hidden){category=null;vm.openEntry(entry.id)}}
            if(rows.size>80)TextButton({category=null;navigate("Transactions")}){Text(v6Text("Lihat semua transaksi","View all transactions"))}
        }}
    }
}

@Composable
private fun FlowHealthScorecard(
    summary: FlowHealthSummary,
    report: FinancialReportSnapshot,
    hidden: Boolean,
    positiveInk: androidx.compose.ui.graphics.Color,
    negativeInk: androidx.compose.ui.graphics.Color,
    innerBg: androidx.compose.ui.graphics.Color,
    innerStroke: androidx.compose.ui.graphics.Color
) {
    Panel(Modifier.testTag("flow-health-scorecard")) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(v6Text("Skor & kesehatan arus kas", "Cashflow health scorecard"), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(v6Text("Ringkasan rasio tabungan, burn rate & pola belanja", "Savings rate, burn rate & spending mix"), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            summary.healthScore?.let { score ->
                val badgeColor = when {
                    score >= 75 -> positiveInk
                    score >= 50 -> Lavender
                    else -> negativeInk
                }
                Surface(shape = CircleShape, color = badgeColor.copy(alpha = 0.14f), border = BorderStroke(0.5.dp, badgeColor.copy(alpha = 0.35f))) {
                    Text(
                        if (hidden) "••/100" else "$score/100",
                        Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                    )
                }
            }
        }

        val srText = when {
            hidden -> "••••"
            summary.savingsRatePercent == null -> "—"
            else -> "${summary.savingsRatePercent.toPlainString()}%"
        }
        val srTint = when (summary.savingsBand) {
            SavingsBand.HEALTHY -> positiveInk
            SavingsBand.MODERATE -> Lavender
            SavingsBand.TIGHT, SavingsBand.DEFICIT -> negativeInk
            SavingsBand.UNAVAILABLE -> MaterialTheme.colorScheme.onSurfaceVariant
        }
        val safeText = when {
            hidden -> "••••"
            summary.safeDailySpend != null -> DisplayMoney.format(summary.safeDailySpend)
            else -> "—"
        }
        val burnText = if (hidden) "••••" else DisplayMoney.format(summary.projectedMonthEndSpending)
        val runwayText = when {
            hidden -> "••••"
            report.health.emergencyMonths != null -> "${report.health.emergencyMonths} " + v6Text("bln", "mo")
            report.ratioDebtService != null -> "${report.ratioDebtService}% " + v6Text("utang", "debt")
            else -> "—"
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ScorecardTile(
                label = v6Text("Rasio tabungan", "Savings rate"),
                value = srText,
                accent = srTint,
                bg = innerBg,
                stroke = innerStroke,
                modifier = Modifier.weight(1f)
            )
            ScorecardTile(
                label = if (summary.remainingDays > 0) v6Text("Aman/hari (${summary.remainingDays}h)", "Safe/day (${summary.remainingDays}d)") else v6Text("Rata-rata/hari", "Daily avg"),
                value = if (summary.safeDailySpend != null) safeText else if (hidden) "••••" else DisplayMoney.format(summary.avgDailySpending),
                accent = Lavender,
                bg = innerBg,
                stroke = innerStroke,
                modifier = Modifier.weight(1f)
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ScorecardTile(
                label = v6Text("Proyeksi bulan ini", "Projected spend"),
                value = burnText,
                accent = MaterialTheme.colorScheme.onSurfaceVariant,
                bg = innerBg,
                stroke = innerStroke,
                modifier = Modifier.weight(1f)
            )
            ScorecardTile(
                label = if (report.health.emergencyMonths != null) v6Text("Dana darurat", "Emergency runway") else v6Text("Beban cicilan", "Debt load"),
                value = runwayText,
                accent = positiveInk,
                bg = innerBg,
                stroke = innerStroke,
                modifier = Modifier.weight(1f)
            )
        }

        // 50/30/20 Needs / Wants / Savings stacked bar
        if (summary.needsAmount + summary.wantsAmount + summary.savingsAmount > 0L) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(v6Text("Porsi kebutuhan, keinginan & tabungan", "Needs, wants & savings mix"), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .background(innerBg, CircleShape)
                        .padding(1.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (summary.needsPercent > 0.01f) {
                        Box(Modifier.weight(summary.needsPercent.coerceAtLeast(0.02f)).fillMaxHeight().background(Lavender, CircleShape))
                    }
                    if (summary.wantsPercent > 0.01f) {
                        Box(Modifier.weight(summary.wantsPercent.coerceAtLeast(0.02f)).fillMaxHeight().background(androidx.compose.ui.graphics.Color(0xFF82B7FA), CircleShape))
                    }
                    if (summary.savingsPercent > 0.01f) {
                        Box(Modifier.weight(summary.savingsPercent.coerceAtLeast(0.02f)).fillMaxHeight().background(positiveInk, CircleShape))
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MixLegendItem(v6Text("Kebutuhan", "Needs"), "${(summary.needsPercent * 100).toInt()}%", Lavender, hidden)
                    MixLegendItem(v6Text("Keinginan", "Wants"), "${(summary.wantsPercent * 100).toInt()}%", androidx.compose.ui.graphics.Color(0xFF82B7FA), hidden)
                    MixLegendItem(v6Text("Tabungan", "Savings"), "${(summary.savingsPercent * 100).toInt()}%", positiveInk, hidden)
                }
            }
        }

        // Top Spending Movers vs Last Month
        if (summary.topMovers.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(v6Text("Perubahan terbesar vs bulan lalu", "Top changes vs last month"), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                summary.topMovers.forEach { mover ->
                    val up = mover.delta > 0L
                    val deltaColor = if (up) negativeInk else positiveInk
                    val sign = if (up) "+" else "−"
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(UiCopy.text(mover.category), Modifier.weight(1f), fontSize = 12.sp, maxLines = 1)
                        Text(
                            if (hidden) "••••" else "$sign${DisplayMoney.format(kotlin.math.abs(mover.delta))}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = deltaColor,
                            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScorecardTile(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    bg: androidx.compose.ui.graphics.Color,
    stroke: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(modifier = modifier, shape = RoundedCornerShape(16.dp), color = bg, border = BorderStroke(0.5.dp, stroke)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(6.dp).background(accent, CircleShape))
                Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Text(value, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"))
        }
    }
}

@Composable
private fun MixLegendItem(label: String, pct: String, color: androidx.compose.ui.graphics.Color, hidden: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(7.dp).background(color, CircleShape))
        Text(if (hidden) label else "$label $pct", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"))
    }
}
