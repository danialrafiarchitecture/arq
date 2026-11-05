package com.ledgerai.personal



import androidx.compose.runtime.*

import androidx.compose.foundation.*

import androidx.compose.foundation.layout.*

import androidx.compose.foundation.pager.*

import androidx.compose.foundation.shape.*

import androidx.compose.material3.*

import androidx.compose.material.icons.Icons

import androidx.compose.material.icons.rounded.*

import androidx.compose.ui.*

import androidx.compose.ui.graphics.Color

import java.time.format.DateTimeFormatter

import androidx.compose.ui.graphics.drawscope.Stroke

import androidx.compose.ui.platform.LocalContext

import androidx.compose.ui.platform.testTag

import androidx.compose.ui.text.font.FontWeight

import androidx.compose.ui.unit.*

import kotlinx.coroutines.delay

import java.time.*

import java.time.temporal.ChronoUnit



@Composable fun ArqHome(vm:LedgerViewModel,navigate:(String)->Unit,edit:(Entry)->Unit,modal:(String)->Unit) {

    val accounts by vm.accounts.collectAsState(); val tx by vm.entries.collectAsState(); val goals by vm.goals.collectAsState(); val bills by vm.bills.collectAsState(); val hidden by vm.hidden.collectAsState();val metrics by vm.homeMetrics.collectAsState()

    val today=LocalDate.now()

    val balances=metrics.balances;val previousBalances=metrics.previousBalances

    val expense=metrics.expense;val income=metrics.income;val savedThisMonth=metrics.savings

    val active=metrics.budgets

    val assigned=active.sumOf {it.available};val used=active.sumOf {it.spent}

    val budgetStatus=Finance.budgetStatus(used,assigned,active.isNotEmpty())

    fun money(value:Long)=if(hidden) "••••••" else DisplayMoney.format(value)

    BrandHeader {navigate("Settings")}

    val name by vm.profileName.collectAsState()

    Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {

        Text(UiCopy.text("${if(LocalTime.now().hour<12)"Good morning" else if(LocalTime.now().hour<18)"Good afternoon" else "Good evening"}${if(name.isBlank())"." else ", $name."}"),fontSize=24.sp,fontWeight=FontWeight.Bold)

        Caption(today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM").withLocale(UiCopy.locale)))

    }

    var editingBill by remember {mutableStateOf<Bill?>(null)}

    editingBill?.let {BillDialog(vm,{editingBill=null},it)}

    val pager=rememberPagerState(pageCount={4})

    HorizontalPager(pager,Modifier.fillMaxWidth().testTag("home-hero"),pageSpacing=12.dp) {page->

        Surface(Modifier.fillMaxWidth().height(240.dp),shape=RoundedCornerShape(30.dp),color=MaterialTheme.colorScheme.surface,contentColor=if(page==0)HeroForeground else MaterialTheme.colorScheme.onSurface) {

            CompactHero(page,accounts,tx,balances,previousBalances,hidden,budgetStatus,{vm.setting("hidden",!hidden)},{tab->vm.insightTab.value=tab;navigate("Insight")},edit,{navigate("Accounts")})

        }

    }

    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.Center) {repeat(4){Box(Modifier.padding(horizontal=3.dp).size(if(pager.currentPage==it)8.dp else 6.dp).background(if(pager.currentPage==it)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,CircleShape))}}

    val loan=metrics.loan

    val tiles=listOf(Triple("Pemasukan",income,"Income"),Triple("Pengeluaran",expense,"Spending"),Triple("Tabungan",savedThisMonth,"Goals"),Triple("Pinjaman",loan,"Loans"))

    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {

        tiles.chunked(2).forEach {pair->Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {

            pair.forEach {(label,value,destination)->

                Surface(onClick={if(destination in listOf("Income","Spending")){vm.insightTab.value=destination;navigate("Insight")}else navigate(destination)},

                    modifier=Modifier.weight(1f),shape=RoundedCornerShape(24.dp),color=MaterialTheme.colorScheme.surface) {

                    Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {

                        Row(verticalAlignment=Alignment.CenterVertically) {

                            Text(UiCopy.text(label),Modifier.weight(1f),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)

                            Icon(when(destination){"Income"->ArqIcons.SouthWest;"Spending"->ArqIcons.NorthEast;"Goals"->ArqIcons.Savings;else->ArqIcons.AccountBalance},null,Modifier.size(22.dp),tint=if(destination=="Income")Mint else if(destination=="Spending")Coral else MaterialTheme.colorScheme.primary)

                        }

                        Text(money(value),fontSize=19.sp,fontWeight=FontWeight.Bold,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)

                        Caption(if(destination=="Loans")"Kewajiban tercatat"else"Bulan berjalan")

                    }

                }

            }

        }}

    }

    Section(R.string.ui_monthly_budgets_9067ca93,"Lihat semua"){navigate("Monthly Budgets")}

    Surface(onClick={navigate("Monthly Budgets")},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(28.dp),color=MaterialTheme.colorScheme.surface) {

        Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {

            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(18.dp)) {

                Box(contentAlignment=Alignment.Center){CircularProgressIndicator(progress={if(assigned>0)(used.toFloat()/assigned).coerceIn(0f,1f)else 0f},modifier=Modifier.size(84.dp),strokeWidth=8.dp,color=Lavender,trackColor=MaterialTheme.colorScheme.surfaceVariant);Text(UiCopy.text(if(assigned>0)"${used*100/assigned}%"else"—"),fontSize=22.sp,fontWeight=FontWeight.Bold)}

                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)){Caption(R.string.ui_budget_remaining_a86b4bee);Text(money(assigned-used),fontSize=23.sp,fontWeight=FontWeight.Bold);Caption(UiCopy.key(R.string.ui_of_71159fde)+" "+money(assigned))}

            }

            if(active.isNotEmpty())Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){

                active.take(3).forEach {item->Column(Modifier.weight(1f).background(MaterialTheme.colorScheme.surfaceVariant,RoundedCornerShape(16.dp)).padding(10.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){

                    Text(UiCopy.text(item.category),fontSize=10.sp,maxLines=2)

                    Text(UiCopy.text(if(item.available>0)"${item.spent*100/item.available}%"else"—"),fontSize=13.sp,fontWeight=FontWeight.Bold)

                    LinearProgressIndicator(progress={if(item.available>0)(item.spent.toFloat()/item.available).coerceIn(0f,1f)else 0f},modifier=Modifier.fillMaxWidth().height(4.dp),color=if(item.spent>=item.available)Coral else Mint)

                }}

            }else Caption(R.string.ui_create_your_first_allocation_7abd03ac)

        }

    }

    Section(R.string.ui_savings_goals_44a4e218,"Kelola"){navigate("Goals")}

    if(goals.isEmpty())Surface(onClick={modal("Goal")},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(24.dp),color=MaterialTheme.colorScheme.surface){Text(UiCopy.key(R.string.ui_beri_tujuan_untuk_tabunganmu_88059caf),Modifier.padding(20.dp))}

    else goals.take(3).forEach {g->GoalCard(g.copy(saved=Finance.goalSaved(g,tx,goals)),hidden){navigate("Goals")}}

    Section(R.string.ui_upcoming_bills_251ab5f4,"Jadwal"){navigate("Bills")}

    val upcoming=bills.filter {it.status=="Active"}.sortedBy {it.due}.take(3)

    if(upcoming.isEmpty())Caption(R.string.ui_all_clear_add_a_bill_to_plan_what_s_next_96b6a6e3) else upcoming.forEach {b->BillPill(b,hidden){editingBill=b}}

    Section(R.string.ui_recent_activity_9a71fbb2,"Riwayat"){navigate("Transactions")}

    if(tx.isEmpty())Empty(R.string.ui_a_fresh_start_9e3889fc,"Add a transaction or ask arq.") else Panel {tx.take(4).forEach {EntryRow(it,accounts,hidden){edit(it)}}}

}

