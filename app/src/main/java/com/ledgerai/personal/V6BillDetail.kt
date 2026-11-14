package com.ledgerai.personal

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.LocalDate

/** Read-first bill view. All actions delegate to the existing recurrence/payment repositories. */
@Composable fun V6BillDetail(vm:LedgerViewModel,original:Bill,dismiss:()->Unit) {
    val bills by vm.bills.collectAsState();val accounts by vm.accounts.collectAsState();val entries by vm.entries.collectAsState();val hidden by vm.hidden.collectAsState()
    val bill=bills.firstOrNull {it.id==original.id}?:original
    var editing by remember {mutableStateOf(false)};var paying by remember {mutableStateOf(false)};var deleting by remember {mutableStateOf(false)};var skipping by remember {mutableStateOf(false)}
    val context=LocalContext.current
    Form(bill.name,dismiss,fullScreen=true){
        GradientSummaryCard(v6Text("Tagihan tercatat","Recorded bill"),hidden,{vm.setting("hidden",!hidden)}){V6MoneyText(visibleMoney(hidden,bill.amount),fontSize=32.sp,fontWeight=FontWeight.Bold,color=HeroForeground);Caption(UiCopy.text(bill.status))}
        Panel {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Caption(v6Text("Jatuh tempo","Due date"));Text(bill.due)}
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Caption(v6Text("Frekuensi","Frequency"));Text(UiCopy.text(bill.recurrence))}
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Caption(v6Text("Bayar dari","Pay from"));Text(accounts.firstOrNull {it.id==bill.account}?.name.orEmpty())}
        }
        if(bill.status=="Active")SaveButton(v6Text("Catat pembayaran","Record payment")){paying=true}
        if(bill.status!="Paid")OutlinedButton({editing=true},Modifier.fillMaxWidth(),shape=CircleShape){Text(v6Text("Edit jadwal","Edit schedule"))}
        if(bill.status=="Active"&&bill.loanAccount.isBlank()){
            OutlinedButton({vm.save(bill.copy(status="Paused"),dismiss)},Modifier.fillMaxWidth(),shape=CircleShape){Text(v6Text("Jeda jadwal","Pause schedule"))}
            TextButton({skipping=true}){Text(v6Text("Lewati kejadian ini","Skip this occurrence"))}
        }
        if(bill.status=="Paused")SaveButton(v6Text("Lanjutkan jadwal","Resume schedule")){vm.save(bill.copy(status="Active"),dismiss)}
        if(bill.status!="Paid")TextButton({if(bill.loanAccount.isNotBlank()){dismiss();vm.openLoans()}else deleting=true},Modifier.fillMaxWidth()){Text(v6Text(if(bill.loanAccount.isNotBlank())"Kelola melalui Pinjaman"else"Hapus jadwal",if(bill.loanAccount.isNotBlank())"Manage through Loans"else"Delete schedule"),color=MaterialTheme.colorScheme.error)}
        TextButton({CalendarExport.insert(context,bill)}){Text(v6Text("Tambahkan ke kalender","Add to calendar"))}
        val payment=entries.firstOrNull {it.billId==bill.id}
        payment?.let {V6Link(v6Text("Transaksi pembayaran","Payment transaction"),CoolIcons.Receipt,it.date,visibleMoney(hidden,it.amount)){dismiss();vm.openEntry(it.id)}}
    }
    if(editing)BillDialog(vm,{editing=false},bill)
    if(paying){
        var source by remember(bill.id){mutableStateOf(bill.account)};var date by remember {mutableStateOf(LocalDate.now().toString())}
        var confirmed by remember {mutableStateOf(false)}
        Form(v6Text("Catat pembayaran","Record payment"),{paying=false},fullScreen=true){
            Text(bill.name,fontSize=20.sp,fontWeight=FontWeight.SemiBold);V6MoneyText(visibleMoney(false,bill.amount),fontSize=28.sp,fontWeight=FontWeight.Bold)
            AccountSelector(accounts.filter {bill.loanAccount.isBlank()||it.type!="Credit"},source,{source=it},R.string.ui_pay_from_8da1cae8)
            DateField(R.string.ui_date_48d609ff,date){date=it}
            Caption(v6Text("Mencatat pembayaran yang sudah kamu lakukan; tidak mengirim uang.","Records a payment you made; does not send money."))
            SaveButton(v6Text("Review pembayaran","Review payment")){confirmed=true}
            if(confirmed)V6Confirmation(v6Text("Review pembayaran","Review payment"),v6Text("Konfirmasi pembayaran","Confirm payment"),{confirmed=false},{vm.pay(bill,source,date){confirmed=false;paying=false;dismiss()}}){
                V6MoneyText(visibleMoney(false,bill.amount),fontSize=32.sp,fontWeight=FontWeight.SemiBold)
                V6MenuGroup {V6DetailLine(v6Text("Tagihan","Bill"),bill.name);V6DetailLine(v6Text("Bayar dari","Pay from"),accounts.firstOrNull {it.id==source}?.name.orEmpty());V6DetailLine(UiCopy.text("Date"),date)}
            }
        }
    }
    if(skipping)V6Confirmation(v6Text("Lewati kejadian ini?","Skip this occurrence?"),v6Text("Lewati jadwal","Skip occurrence"),{skipping=false},{vm.skip(bill);skipping=false;dismiss()}){
        V6MenuGroup {V6DetailLine(v6Text("Tagihan","Bill"),bill.name);V6DetailLine(v6Text("Jadwal saat ini","Current occurrence"),bill.due)}
        Caption(v6Text("Tidak membuat transaksi pembayaran. Jadwal berikutnya mengikuti pengulangan tersimpan.","No payment transaction is created. The next date follows the saved recurrence."))
    }
    if(deleting)V6Confirmation(v6Text("Hapus jadwal tagihan?","Delete bill schedule?"),UiCopy.text("Delete"),{deleting=false},{vm.deleteBill(bill){deleting=false;dismiss()}},danger=true){
        Text(bill.name,fontSize=16.sp,fontWeight=FontWeight.SemiBold)
        Caption(v6Text("Jadwal dan tagihan belum dibayar dihapus. Catatan pembayaran yang sudah ada tetap tersimpan.","The schedule and unpaid bills are removed. Existing payment records are preserved."))
    }
}
