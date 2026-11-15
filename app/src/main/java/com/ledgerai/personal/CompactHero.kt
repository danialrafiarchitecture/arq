package com.ledgerai.personal



import androidx.compose.runtime.*

import androidx.compose.foundation.*

import androidx.compose.foundation.layout.*

import androidx.compose.material3.*

import androidx.compose.ui.*

import androidx.compose.ui.draw.clip

import androidx.compose.ui.draw.drawBehind

import androidx.compose.ui.graphics.Path

import androidx.compose.ui.graphics.Color

import androidx.compose.ui.text.font.FontWeight

import androidx.compose.ui.text.style.TextOverflow

import androidx.compose.ui.unit.*

import java.time.*



@Composable fun CompactHero(page:Int,accounts:List<Account>,tx:List<Entry>,balances:Map<String,Long>,previousBalances:Map<String,Long>,hidden:Boolean,budgetStatus:String,toggle:()->Unit,reports:(String)->Unit,openTransaction:(Entry)->Unit,openAccounts:()->Unit) {

    fun money(v:Long)=if(hidden)"••••••" else DisplayMoney.format(v)

    val today=LocalDate.now()
    val phase=if(page==0)heroWavePhase()else .5f

    val content:@Composable ()->Unit={
    Column((if(page==0)Modifier.v6BrightSurface().background(HeroGradient).drawBehind { val wave=Path().apply {moveTo(0f,size.height*(.2f+phase*.12f));cubicTo(size.width*.35f,size.height*(.35f+phase*.2f),size.width*.5f,-size.height*.1f,size.width,size.height*.2f)};drawPath(wave,Color(0xFFF5CE08).copy(alpha=.18f),style=androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx())) }else Modifier).fillMaxSize().padding(20.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {

        when(page){

            0->{val total=accounts.filter {it.included && it.type!="Credit"}.sumOf {balances[it.id]?:it.opening}

                Row(verticalAlignment=Alignment.CenterVertically){Text(UiCopy.key(R.string.ui_total_balance_b60b74b1),Modifier.weight(1f),fontSize=11.sp,letterSpacing=1.sp);IconButton(toggle,Modifier.size(32.dp)){Icon(if(hidden)ArqIcons.VisibilityOff else ArqIcons.Visibility,UiCopy.key(R.string.ui_toggle_balances_b6b26db9),Modifier.size(21.dp))}}

                Text(money(total),Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).clickable {openAccounts()},fontSize=if(money(total).length>19)24.sp else 30.sp,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)

                val previous=accounts.filter {it.included && it.type!="Credit"}.sumOf {previousBalances[it.id]?:it.opening};val pct=Finance.balanceChangePercent(total,previous,tx.any {it.date<=today.minusMonths(1).toString()})

                Text(UiCopy.text(if(hidden)"•••• vs last month" else if(pct==null)"— vs last month" else "${String.format(java.util.Locale.US,"%+.1f",pct)}% vs last month"),fontSize=12.sp,color=BrightCardInk)

                Spacer(Modifier.weight(1f));Text(UiCopy.text(budgetStatus),fontSize=13.sp,maxLines=2)

            }

            1,2->{val income=page==2;val comparison=remember(tx,today,income){ChartData.week(tx,today,income)}

                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(UiCopy.text(if(income)"INCOME ANALYSIS" else "EXPENSE ANALYSIS"),fontSize=11.sp,lineHeight=14.sp,color=MaterialTheme.colorScheme.primary);Text(UiCopy.key(R.string.ui_mon_sun_39e79340),fontSize=10.sp,lineHeight=14.sp)}

                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){Text(money(comparison.current.filterNotNull().sum()),Modifier.clickable {reports(if(income)"Income" else "Spending")},fontSize=20.sp,lineHeight=24.sp,fontWeight=FontWeight.Bold,maxLines=1);Text(UiCopy.key(R.string.ui_week_to_date_b73cb06c),fontSize=10.sp,lineHeight=14.sp)}

                ComparisonChart(comparison,currentLabel="This week",previousLabel="Last week",hidden=hidden,compact=true)

            }

            else->{Text(UiCopy.key(R.string.ui_latest_transactions_69ac3969),fontSize=11.sp,letterSpacing=1.sp);Text(UiCopy.key(R.string.ui_recently_recorded_ccc934c6),fontSize=22.sp,fontWeight=FontWeight.Bold)

                val latest=remember(tx,today){tx.asSequence().filter {!it.deleted && it.date<=today.toString()}.take(3).toList()}

                latest.forEach {entry->Row(Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).clickable {openTransaction(entry)}.padding(vertical=5.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){

                    Icon(categoryIcon(if(entry.type=="Transfer")"Transfer" else entry.category),null,Modifier.size(19.dp),tint=MaterialTheme.colorScheme.primary)

                    Column(Modifier.weight(1f)){Text(entry.merchant.ifBlank {entry.category},fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis);Text(entry.date,fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}

                    Text(money(entry.amount),fontSize=12.sp,fontWeight=FontWeight.Medium,maxLines=1)

                }}

                if(latest.isEmpty())Caption(R.string.ui_your_recent_transactions_will_appear_here_fd97b48a)

            }

        }

    }

    }
    if(page==0)V6BrightCardContent(content)else content()
}

