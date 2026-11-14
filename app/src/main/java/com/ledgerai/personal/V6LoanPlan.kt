package com.ledgerai.personal

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

@Composable fun V6LoanCard(plan:InstallmentPlan,bills:List<Bill>,hidden:Boolean,open:()->Unit) {
    val parts=remember(plan.id,bills){bills.filter {it.installmentId==plan.id&&it.status in listOf("Paid","Active")}}
    val paid=parts.count {it.status=="Paid"};val total=parts.size.coerceAtLeast(plan.months.coerceAtLeast(1))
    val remaining=parts.filter {it.status=="Active"}.sumOf {it.principalAmount}
    Surface(onClick=open,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(25.dp),color=MaterialTheme.colorScheme.surface){
        Column(Modifier.padding(22.dp)){
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){Icon(CoolIcons.CreditCard,null,Modifier.size(21.dp));Text(plan.name,Modifier.weight(1f),fontSize=13.sp,fontWeight=FontWeight.SemiBold);Icon(CoolIcons.ChevronRight,null,Modifier.size(16.dp))}
            Spacer(Modifier.height(26.dp));Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.Bottom,horizontalArrangement=Arrangement.spacedBy(16.dp)){
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(7.dp)){Text(v6Text("Sisa pokok rencana","Plan principal remaining"),fontSize=9.sp,color=MaterialTheme.colorScheme.onSurfaceVariant);V6MoneyText(visibleMoney(hidden,remaining),fontSize=23.sp,fontWeight=FontWeight.SemiBold)}
                Column(horizontalAlignment=Alignment.End,verticalArrangement=Arrangement.spacedBy(5.dp)){Text("$paid / $total",fontSize=14.sp);Text(v6Text("terbayar","paid"),fontSize=9.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
            }
            Spacer(Modifier.height(22.dp));Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){repeat(total.coerceAtMost(36)){index->Surface(Modifier.weight(1f).height(5.dp),shape=CircleShape,color=if(index.toFloat()/total.coerceAtMost(36)<paid.toFloat()/total)Color(0xFFBFA32B)else MaterialTheme.colorScheme.outline){}}}
        }
    }
}

@Composable fun V6LoanDetail(vm:LedgerViewModel,plan:InstallmentPlan,dismiss:()->Unit,edit:()->Unit,remove:()->Unit,pay:(Bill)->Unit) {
    val bills by vm.bills.collectAsState();val hidden by vm.hidden.collectAsState();val entries by vm.entries.collectAsState()
    val parts=remember(bills,plan.id){bills.filter {it.installmentId==plan.id&&it.status in listOf("Active","Paid")}.sortedBy {it.due}}
    var schedule by remember {mutableStateOf(false)}
    Form(plan.name,dismiss,fullScreen=true,footer={SaveButton(v6Text("Jadwal pembayaran","Payment schedule")){schedule=true}}){
        GradientSummaryCard(v6Text("Sisa pokok","Principal remaining"),hidden,{vm.setting("hidden",!hidden)}){V6MoneyText(visibleMoney(hidden,parts.filter {it.status=="Active"}.sumOf {it.principalAmount}),fontSize=32.sp,fontWeight=FontWeight.SemiBold)}
        V6MenuGroup {
            V6DetailLine(v6Text("Tenor","Term"),v6Text("${plan.months} bulan","${plan.months} months"))
            V6DetailLine(v6Text("Dibayar","Paid"),"${parts.count {it.status=="Paid"}} / ${parts.size.coerceAtLeast(plan.months)}")
            V6DetailLine(v6Text("Metode bunga","Interest method"),UiCopy.text(plan.interestMethod))
            V6DetailLine(v6Text("Bunga & biaya","Interest & fees"),visibleMoney(hidden,parts.sumOf {it.interestAmount+it.feeAmount}))
        }
        V6MenuGroup {
            V6Link(v6Text("Edit rencana","Edit plan"),ArqIcons.Edit){edit()}
            V6Link(v6Text("Hapus rencana","Delete plan"),ArqIcons.Delete){remove()}
        }
    }
    if(schedule)Form(v6Text("Jadwal cicilan","Installment schedule"),{schedule=false},fullScreen=true){
        Caption(plan.name)
        if(parts.isEmpty())Empty(v6Text("Tidak ada jadwal","No schedule"),v6Text("Tidak ada pembayaran aktif atau tersimpan.","No active or recorded payments."))
        parts.forEachIndexed {index,bill->V6Link(v6Text("Pembayaran ${index+1} / ${parts.size}","Payment ${index+1} / ${parts.size}"),if(bill.status=="Paid")CoolIcons.Check else CoolIcons.Calendar,"${bill.due} · ${UiCopy.text(if(bill.status=="Paid")"Paid"else"Unpaid")}",visibleMoney(hidden,bill.amount)){
            if(bill.status=="Paid")entries.firstOrNull {it.billId==bill.id}?.let {vm.openEntry(it.id);schedule=false;dismiss()}
            else {schedule=false;pay(bill)}
        }}
    }
}
