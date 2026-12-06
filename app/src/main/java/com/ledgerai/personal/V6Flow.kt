package com.ledgerai.personal

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
    val reportBundle by produceState<Pair<FinancialReportSnapshot, FlowHealthSummary>?>(null,entries,accounts,budgets,bills,goals,plans,month,mode,preferences){
        val snapshot = vm.financialSnapshot()
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default){
            val rep = FinancialReport.create(snapshot,month,mode,preferences)
            val health = FlowHealthAnalytics.analyze(rep,snapshot,preferences)
            rep to health
        }
    }
    val report = reportBundle?.first?.takeIf { it.month == month }
    val healthSummary = reportBundle?.second?.takeIf { report != null }
    if(report==null){
        Panel {
            Caption(v6Text("Menghitung ringkasan periode…","Preparing period summary…"))
        }
        return
    }
    val model=report.chart
    val data=model.chart
    val total=if(data.cutoff>0)data.current[data.cutoff-1]else 0L
    val dark=MaterialTheme.colorScheme.background==Color.Black
    val positiveInk=if(dark)Mint else MaterialTheme.colorScheme.secondary
    val negativeInk=if(dark)Coral else MaterialTheme.colorScheme.error
    val innerBg=if(dark)Color.Black.copy(alpha=.45f) else MaterialTheme.colorScheme.background.copy(alpha=.82f)
    val innerStroke=if(dark)Color.White.copy(alpha=.08f) else MaterialTheme.colorScheme.outline.copy(alpha=.6f)

    if(mode=="Overview" && healthSummary!=null){
        FlowOverviewHealthHeroCard(
            vm = vm,
            month = month,
            mode = mode,
            total = total,
            report = report,
            summary = healthSummary,
            hidden = hidden,
            dark = dark,
            positiveInk = positiveInk,
            negativeInk = negativeInk,
            innerBg = innerBg,
            innerStroke = innerStroke,
            ask = ask
        )
    } else {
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
    }

    V6ComparisonGraph(data,hidden)

    if (mode == "Overview" && healthSummary != null && healthSummary.topMovers.isNotEmpty()) {
        FlowTopMoversPanel(
            movers = healthSummary.topMovers,
            hidden = hidden,
            positiveInk = positiveInk,
            negativeInk = negativeInk,
            innerBg = innerBg,
            innerStroke = innerStroke
        )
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
private fun FlowOverviewHealthHeroCard(
    vm: LedgerViewModel,
    month: java.time.YearMonth,
    mode: String,
    total: Long,
    report: FinancialReportSnapshot,
    summary: FlowHealthSummary,
    hidden: Boolean,
    dark: Boolean,
    positiveInk: Color,
    negativeInk: Color,
    innerBg: Color,
    innerStroke: Color,
    ask: () -> Unit
) {
    val shape = RoundedCornerShape(28.dp)
    val bgBrush = if (dark) {
        Brush.verticalGradient(listOf(Color(0xFF181915), Color(0xFF10110F)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFF4F1EA), Color(0xFFECE8DF)))
    }
    val borderBrush = if (dark) {
        Brush.verticalGradient(listOf(Lavender.copy(alpha = 0.24f), Color.White.copy(alpha = 0.06f)))
    } else {
        Brush.verticalGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f), MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)))
    }
    val positive = total >= 0L
    val statusInk = if (positive) positiveInk else negativeInk

    CompositionLocalProvider(
        LocalV6SummaryTone provides V6SummaryTone.Neutral,
        LocalV6InsideSummary provides true,
        LocalContentColor provides v6SummaryInk(V6SummaryTone.Neutral)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .testTag("flow-highlight-card")
                .background(bgBrush, shape)
                .border(1.dp, borderBrush, shape)
                .padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top row: Status pill + % neto chip on the left, Health Score Ring on the right
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        v6Text("Selisih pemasukan & pengeluaran", "Income minus spending"),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = statusInk.copy(alpha = 0.14f),
                            border = BorderStroke(0.5.dp, statusInk.copy(alpha = 0.28f))
                        ) {
                            Row(
                                Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    if (positive) CoolIcons.Trending else CoolIcons.Outgoing,
                                    null,
                                    Modifier.size(13.dp),
                                    tint = statusInk
                                )
                                Text(
                                    v6Text(
                                        if (positive) "Surplus tercatat" else "Defisit tercatat",
                                        if (positive) "Recorded surplus" else "Recorded deficit"
                                    ),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = statusInk,
                                    maxLines = 1
                                )
                            }
                        }
                        if (!hidden && report.activity.income > 0L) {
                            FinancialReport.ratio(report.activity.difference, report.activity.income)?.let { rate ->
                                Surface(
                                    shape = CircleShape,
                                    color = innerBg,
                                    border = BorderStroke(0.5.dp, innerStroke)
                                ) {
                                    Text(
                                        "${rate.toPlainString()}% " + v6Text("neto", "net"),
                                        Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                                    )
                                }
                            }
                        }
                    }
                }
                FlowHealthScoreRing(
                    score = summary.healthScore,
                    hidden = hidden,
                    positiveInk = positiveInk,
                    negativeInk = negativeInk,
                    trackColor = innerStroke
                )
            }

            // Primary figure: Net Flow + 2-column Income & Expense summary tiles
            V6MoneyText(visibleMoney(hidden, total), fontSize = 32.sp, fontWeight = FontWeight.Bold)

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    color = innerBg,
                    border = BorderStroke(0.5.dp, innerStroke)
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(6.dp).background(positiveInk, CircleShape))
                            Text(UiCopy.text("Income"), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        V6MoneyText(visibleMoney(hidden, report.activity.income), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Surface(
                    Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    color = innerBg,
                    border = BorderStroke(0.5.dp, innerStroke)
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(6.dp).background(Lavender, CircleShape))
                            Text(UiCopy.text("Expense"), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        V6MoneyText(visibleMoney(hidden, report.activity.spending), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Integrated Financial Health Scorecard (2x2 KPI Grid + 50/30/20 Bar)
            Column(
                Modifier.fillMaxWidth().testTag("flow-health-scorecard"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        v6Text("Kesehatan arus kas", "Cashflow health scorecard"),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!hidden && summary.savingsBand != SavingsBand.UNAVAILABLE) {
                        val (bandLabel, bandColor) = when (summary.savingsBand) {
                            SavingsBand.HEALTHY -> v6Text("Sehat", "Healthy") to positiveInk
                            SavingsBand.MODERATE -> v6Text("Moderat", "Moderate") to Lavender
                            SavingsBand.TIGHT -> v6Text("Ketat", "Tight") to negativeInk
                            SavingsBand.DEFICIT -> v6Text("Defisit", "Deficit") to negativeInk
                            SavingsBand.UNAVAILABLE -> "" to MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Surface(
                            shape = CircleShape,
                            color = bandColor.copy(alpha = 0.12f),
                            border = BorderStroke(0.5.dp, bandColor.copy(alpha = 0.25f))
                        ) {
                            Text(
                                bandLabel,
                                Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = bandColor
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
                    else -> DisplayMoney.format(summary.avgDailySpending)
                }
                val burnText = if (hidden) "••••" else DisplayMoney.format(summary.projectedMonthEndSpending)
                val burnAccent = when {
                    !hidden && report.activity.income > 0L && summary.projectedMonthEndSpending > report.activity.income -> negativeInk
                    !hidden && report.activity.income > 0L && summary.projectedMonthEndSpending <= report.activity.income -> positiveInk
                    else -> Lavender
                }
                val runwayText = when {
                    hidden -> "••••"
                    report.health.emergencyMonths != null -> "${report.health.emergencyMonths} " + v6Text("bln", "mo")
                    report.ratioDebtService != null -> "${report.ratioDebtService}% " + v6Text("utang", "debt")
                    else -> "—"
                }
                val runwayAccent = when {
                    report.health.emergencyMonths != null -> if (report.health.emergencyMonths >= java.math.BigDecimal("3")) positiveInk else negativeInk
                    report.ratioDebtService != null -> if (report.ratioDebtService <= java.math.BigDecimal("30")) positiveInk else negativeInk
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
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
                        value = safeText,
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
                        accent = burnAccent,
                        bg = innerBg,
                        stroke = innerStroke,
                        modifier = Modifier.weight(1f)
                    )
                    ScorecardTile(
                        label = if (report.health.emergencyMonths != null) v6Text("Dana darurat", "Emergency runway") else v6Text("Beban cicilan", "Debt load"),
                        value = runwayText,
                        accent = runwayAccent,
                        bg = innerBg,
                        stroke = innerStroke,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (summary.needsAmount + summary.wantsAmount + summary.savingsAmount > 0L) {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(
                            v6Text("Porsi 50/30/20 · Kebutuhan, keinginan & tabungan", "50/30/20 Mix · Needs, wants & savings"),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(9.dp)
                                .background(innerBg, CircleShape)
                                .border(0.5.dp, innerStroke, CircleShape)
                                .padding(1.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (summary.needsPercent > 0.01f) {
                                Box(Modifier.weight(summary.needsPercent.coerceAtLeast(0.02f)).fillMaxHeight().background(Lavender, CircleShape))
                            }
                            if (summary.wantsPercent > 0.01f) {
                                Box(Modifier.weight(summary.wantsPercent.coerceAtLeast(0.02f)).fillMaxHeight().background(Color(0xFF82B7FA), CircleShape))
                            }
                            if (summary.savingsPercent > 0.01f) {
                                Box(Modifier.weight(summary.savingsPercent.coerceAtLeast(0.02f)).fillMaxHeight().background(positiveInk, CircleShape))
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            MixLegendItem(v6Text("Kebutuhan", "Needs"), "${(summary.needsPercent * 100).toInt()}%", Lavender, hidden)
                            MixLegendItem(v6Text("Keinginan", "Wants"), "${(summary.wantsPercent * 100).toInt()}%", Color(0xFF82B7FA), hidden)
                            MixLegendItem(v6Text("Tabungan", "Savings"), "${(summary.savingsPercent * 100).toInt()}%", positiveInk, hidden)
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

            // arq. insight directly below the Health Scorecard
            ContextInsightContent(vm, mode, month, ask, presentation = { text, generated, loading ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Icon(CoolIcons.Sparkles, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(if (generated || loading) "arq. insight" else v6Text("Ringkasan catatan", "Record summary"), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(text, fontSize = 13.sp, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (loading) V6ResponseDots()
            })
        }
    }
}

@Composable
private fun FlowHealthScoreRing(
    score: Int?,
    hidden: Boolean,
    positiveInk: Color,
    negativeInk: Color,
    trackColor: Color
) {
    val ringColor = when {
        hidden || score == null -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        score >= 75 -> positiveInk
        score >= 50 -> Lavender
        else -> negativeInk
    }
    val sweep = if (hidden || score == null) 0f else (score.coerceIn(0, 100) / 100f) * 360f
    Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val strokePx = 5.5.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)
            drawCircle(color = ringColor.copy(alpha = 0.08f), radius = (size.minDimension - strokePx) / 2f)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (sweep > 0f) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = when {
                    hidden -> "••"
                    score != null -> "$score"
                    else -> "—"
                },
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = if (hidden || score == null) MaterialTheme.colorScheme.onSurfaceVariant else ringColor,
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
            )
            Text(
                "/100",
                fontSize = 8.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
            )
        }
    }
}

@Composable
private fun FlowTopMoversPanel(
    movers: List<CategoryMover>,
    hidden: Boolean,
    positiveInk: Color,
    negativeInk: Color,
    innerBg: Color,
    innerStroke: Color
) {
    Panel {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                v6Text("Perubahan terbesar vs bulan lalu", "Top changes vs last month"),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                v6Text("MoM", "MoM"),
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            movers.forEach { mover ->
                val up = mover.delta > 0L
                val deltaColor = if (up) negativeInk else positiveInk
                val sign = if (up) "+" else "−"
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = innerBg,
                    border = BorderStroke(0.5.dp, innerStroke)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(Modifier.size(6.dp).background(deltaColor, CircleShape))
                        Text(
                            UiCopy.text(mover.category),
                            Modifier.weight(1f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!hidden && mover.changePercent != null) {
                            val pctSign = if (mover.changePercent > java.math.BigDecimal.ZERO) "+" else ""
                            Text(
                                "$pctSign${mover.changePercent.toPlainString()}%",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                            )
                        }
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
    accent: Color,
    bg: Color,
    stroke: Color,
    modifier: Modifier = Modifier
) {
    Surface(modifier = modifier, shape = RoundedCornerShape(16.dp), color = bg, border = BorderStroke(0.5.dp, stroke)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(6.dp).background(accent, CircleShape))
                Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(value, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"))
        }
    }
}

@Composable
private fun MixLegendItem(label: String, pct: String, color: Color, hidden: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(7.dp).background(color, CircleShape))
        Text(if (hidden) label else "$label $pct", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"))
    }
}
