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
