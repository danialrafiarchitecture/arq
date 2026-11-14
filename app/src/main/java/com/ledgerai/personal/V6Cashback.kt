package com.ledgerai.personal

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Composable fun RewardsScreen(vm:LedgerViewModel) {
    val rewards by vm.rewards.collectAsState();val entries by vm.entries.collectAsState();val hidden by vm.hidden.collectAsState()
    val available=rewards.filter {it.status=="Pending"&&entries.any {e->e.id==it.entryId}}
    var selected by remember {mutableStateOf<PendingReward?>(null)};var history by remember {mutableStateOf(false)}
    PageTitle(v6Text("Reward belum diterima","Rewards not received"),"")
    GradientSummaryCard(v6Text("Cashback pending","Pending cashback"),hidden,{vm.setting("hidden",!hidden)}){V6MoneyText(visibleMoney(hidden,available.sumOf {it.amount}),fontSize=32.sp,fontWeight=FontWeight.SemiBold)}
    available.forEach {reward->V6Link(reward.merchant,CoolIcons.Shopping,v6Text("Menunggu penerimaan","Awaiting receipt"),visibleMoney(hidden,reward.amount)){selected=reward}}
    if(available.isEmpty())Caption(v6Text("Tidak ada cashback pending.","No pending cashback."))
    V6MenuGroup {V6Link(v6Text("Riwayat cashback","Cashback history"),CoolIcons.File){history=true}}
    if(history)Form(v6Text("Riwayat cashback","Cashback history"),{history=false},fullScreen=true){
        val received=rewards.mapNotNull {r->entries.firstOrNull {it.id==r.receivedEntry}?.let {r to it}}.sortedByDescending {it.second.date}
        received.forEach {(reward,entry)->V6Link(reward.merchant,CoolIcons.Check,entry.date,visibleMoney(hidden,entry.amount)){history=false;vm.openEntry(entry.id)}}
        if(received.isEmpty())Caption(v6Text("Belum ada cashback diterima.","No received cashback yet."))
    }
    selected?.let {RewardReview(vm,it,{selected=null})}
}
