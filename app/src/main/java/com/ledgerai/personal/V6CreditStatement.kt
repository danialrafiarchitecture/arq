package com.ledgerai.personal

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

/** Read-only aggregation of actual schedule rows; full payment uses the existing atomic executor. */
@Composable fun V6CreditStatement(vm:LedgerViewModel,accountId:String,due:String,dismiss:()->Unit,openBill:(Bill)->Unit) {
    val bills by vm.bills.collectAsState();val accounts by vm.accounts.collectAsState();val hidden by vm.hidden.collectAsState()
    val parts=bills.filter {it.loanAccount==accountId&&it.due==due&&it.status in listOf("Active","Paid")}
    val unpaid=parts.filter {it.status=="Active"};val amount=unpaid.sumOf {it.amount}
    var review by remember {mutableStateOf(false)}
    var source by remember {mutableStateOf(unpaid.firstOrNull()?.account.orEmpty())}
    Form(v6Text("Tagihan kartu kredit","Credit statement"),dismiss,fullScreen=true){
        GradientSummaryCard(v6Text("Belum dibayar","Unpaid"),hidden,{vm.setting("hidden",!hidden)},V6SummaryTone.Charcoal){V6MoneyText(visibleMoney(hidden,amount),fontSize=32.sp,fontWeight=FontWeight.SemiBold)}
        V6MenuGroup {
            V6DetailLine(v6Text("Kartu","Card"),accounts.firstOrNull {it.id==accountId}?.name?:"—")
            V6DetailLine(v6Text("Jatuh tempo","Due date"),due)
            V6DetailLine(v6Text("Pokok","Principal"),visibleMoney(hidden,unpaid.sumOf {it.principalAmount}))
            V6DetailLine(v6Text("Bunga & biaya","Interest & fees"),visibleMoney(hidden,unpaid.sumOf {it.interestAmount+it.feeAmount}))
        }
        if(unpaid.isNotEmpty()&&unpaid.all {it.installmentId.isNotBlank()})SaveButton(v6Text("Catat pembayaran statement","Record statement payment")){review=true}
        parts.forEach {bill->V6Link(bill.name,CoolIcons.CreditCard,"${UiCopy.text(bill.status)} · ${bill.due}",visibleMoney(hidden,bill.amount)){openBill(bill)}}
        if(parts.isEmpty())Caption(v6Text("Tagihan tidak lagi tersedia.","This statement is no longer available."))
    }
    if(review)Form(v6Text("Review pembayaran","Review payment"),{review=false},fullScreen=true,footer={SaveButton(v6Text("Konfirmasi pembayaran","Confirm payment")){
        vm.payCreditStatement(accountId,due,source,amount){review=false;dismiss()}
    }}){
        V6MoneyText(visibleMoney(false,amount),fontSize=32.sp,fontWeight=FontWeight.SemiBold)
        AccountSelector(accounts.filter {it.type!="Credit"},source,{source=it},R.string.ui_pay_from_8da1cae8)
        V6DetailLine(v6Text("Tanggal pembayaran","Payment date"),java.time.LocalDate.now().toString())
        Caption(v6Text("Mencatat pembayaran yang kamu lakukan; tidak mengirim uang.","Records a payment you made; does not send money."))
    }
}
