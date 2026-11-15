package com.ledgerai.personal

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable fun V6AccountDetail(vm:LedgerViewModel,account:Account,edit:(Entry)->Unit,requestEdit:Boolean=false,onEditConsumed:()->Unit={}) {
    val entries by vm.entries.collectAsState();val hidden by vm.hidden.collectAsState()
    var editing by remember {mutableStateOf(false)};var reconcile by remember {mutableStateOf(false)}
    var accountSettings by remember {mutableStateOf(false)}
    var allActivity by remember {mutableStateOf(false)}
    LaunchedEffect(requestEdit){if(requestEdit){editing=true;onEditConsumed()}}
    V6Heading(LocalV6PageSection.current,account.name)
    GradientSummaryCard(v6Text("Saldo tercatat","Recorded balance"),hidden,{vm.setting("hidden",!hidden)},tone=when(account.type){"Savings"->V6SummaryTone.Straw;"Credit"->V6SummaryTone.Charcoal;else->V6SummaryTone.Neutral}){V6MoneyText(visibleMoney(hidden,Finance.balance(account,entries)),fontSize=32.sp,fontWeight=FontWeight.Bold,color=HeroForeground,maxLines=1,overflow=TextOverflow.Ellipsis)}
    V6Section(v6Text("Aktivitas rekening","Account activity"),v6Text(if(allActivity)"Terbaru"else"Semua",if(allActivity)"Recent"else"All")){allActivity=!allActivity}
    val activity=remember(entries,account.id){entries.filter {it.account==account.id||it.destination==account.id}}
    if(activity.isEmpty())Caption(v6Text("Belum ada aktivitas.","No activity yet."))
    activity.take(if(allActivity)80 else 5).forEach {EntryRow(it,vm.accounts.value,hidden){edit(it)}}
    if(allActivity&&activity.size>80)TextButton({vm.requestedPage.value="Search"}){Text(v6Text("Cari aktivitas lainnya","Search more activity"))}
    V6MenuGroup {
        V6Link(v6Text("Detail rekening","Account details"),CoolIcons.Settings){editing=true}
    if(account.type=="Credit"){
        V6Link(v6Text("Pengaturan kredit","Credit settings"),CoolIcons.CreditCard){accountSettings=true}
    }else {
        V6Link(v6Text("Bunga & biaya rekening","Interest & account fees"),ArqIcons.Tune){accountSettings=true}
        V6Link(v6Text("Rekonsiliasi saldo","Reconcile balance"),CoolIcons.Check){reconcile=true}
    }
    }
    if(editing)AccountDialog(vm,{editing=false},account)
    if(accountSettings)V6AccountSettings(vm,account,account.type=="Credit"){accountSettings=false}
    if(reconcile)ReconciliationSheet(vm,account){reconcile=false}
}

@Composable fun V6TransactionDetail(vm:LedgerViewModel,entry:Entry,edit:()->Unit,back:()->Unit,withinAssistant:Boolean=false) {
    val accounts by vm.accounts.collectAsState();val hidden by vm.hidden.collectAsState();val plans by vm.installments.collectAsState();val bills by vm.bills.collectAsState()
    val linked=plans.firstOrNull {it.originEntry==entry.id||bills.any {bill->bill.id==entry.billId&&bill.installmentId==it.id}}
    var confirm by remember {mutableStateOf(false)}
    var options by remember {mutableStateOf(false)}
    var refund by remember {mutableStateOf(false)}
    var paymentBill by remember {mutableStateOf<Bill?>(null)}
    fun deleteOrRoute(){
        if(linked!=null)vm.openLoanPlan(linked.id)
        else if(entry.billId.isNotBlank())paymentBill=bills.firstOrNull {it.id==entry.billId}
        else confirm=true
    }
    Form(v6Text("Detail transaksi","Transaction details"),back,fullScreen=true,actions={IconButton({options=true}){Icon(ArqIcons.MoreHoriz,v6Text("Opsi transaksi","Transaction options"))}},footer={
        OutlinedButton(edit,Modifier.fillMaxWidth().height(52.dp),shape=CircleShape){Text(v6Text("Sesuaikan transaksi","Adjust transaction"),fontSize=12.sp)}
        Button(back,Modifier.fillMaxWidth().height(52.dp),shape=CircleShape,colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.onBackground,contentColor=MaterialTheme.colorScheme.background)){Text(if(withinAssistant)v6Text("Kembali ke Ask arq.","Back to Ask arq.")else v6Text("Kembali ke transaksi","Back to transactions"),fontSize=12.sp)}
    }){
    Caption(LocalDate.parse(entry.date).format(DateTimeFormatter.ofPattern("d MMMM yyyy").withLocale(UiCopy.locale)))
    Panel {
        Icon(categoryIcon(entry.category),null,Modifier.size(25.dp))
        Spacer(Modifier.height(8.dp));Text(entry.merchant.ifBlank {UiCopy.text(entry.type)},fontSize=19.sp,fontWeight=FontWeight.SemiBold)
        Text((if(entry.type in listOf("Income","Refund"))"+ "else if(entry.destination.isNotBlank())""else"− ")+visibleMoney(hidden,entry.amount),fontSize=32.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
    }
    if(withinAssistant){
        V6DetailLine(UiCopy.text("Account"),accounts.firstOrNull {it.id==entry.account}?.name.orEmpty())
        if(entry.destination.isNotBlank())V6DetailLine(v6Text("Tujuan transfer","Transfer destination"),accounts.firstOrNull {it.id==entry.destination}?.name.orEmpty())
        if(entry.type in listOf("Expense","Income","Refund"))V6DetailLine(UiCopy.text("Category"),UiCopy.text(entry.category))
    }else {
        V6Link(UiCopy.text("Account"),CoolIcons.Wallet,accounts.firstOrNull {it.id==entry.account}?.name.orEmpty()){vm.requestedPage.value="Accounts"}
        if(entry.destination.isNotBlank())V6Link(v6Text("Tujuan transfer","Transfer destination"),CoolIcons.Wallet,accounts.firstOrNull {it.id==entry.destination}?.name.orEmpty()){vm.requestedPage.value="Accounts"}
        if(entry.type in listOf("Expense","Income","Refund"))V6Link(UiCopy.text("Category"),CoolIcons.Shopping,UiCopy.text(entry.category)){vm.requestedPage.value="Rules"}
    }
    if(entry.transferFee>0)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Caption(v6Text("Biaya admin","Admin fee"));Text(visibleMoney(hidden,entry.transferFee))}
    if(entry.splits.isNotBlank())Panel {Caption(v6Text("Split kategori","Category splits"));entry.splits.split(';').mapNotNull { part->val pair=part.split('|');if(pair.size==2)runCatching {pair[0] to Money.parse(pair[1])}.getOrNull()else null}.forEach {(category,amount)->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(UiCopy.text(category));Text(visibleMoney(hidden,amount))}}}
    if(entry.note.isNotBlank())Panel {Text(entry.note)}
    HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha=.35f))
    Caption(v6Text("${if(entry.method=="manual")"Pencatatan manual"else"Catatan direview"} · Ledger lokal","${if(entry.method=="manual")"Manual record"else"Reviewed record"} · Local ledger"))
    if(linked!=null)V6Link(v6Text("Rencana cicilan","Installment plan"),CoolIcons.CreditCard,linked.name){vm.openLoanPlan(linked.id)}
    }
    if(options)Form(v6Text("Opsi transaksi","Transaction options"),{options=false}){
        V6Link(v6Text("Sesuaikan transaksi","Adjust transaction"),CoolIcons.Settings){options=false;edit()}
        if(entry.type=="Expense")V6Link(v6Text("Catat refund","Record refund"),CoolIcons.Incoming){options=false;refund=true}
        if(entry.type!="Balance adjustment")V6Link(v6Text("Hapus transaksi","Delete transaction"),CoolIcons.Close){options=false;deleteOrRoute()}
    }
    if(refund)TransactionDialog(vm,Entry(type="Refund",account=entry.account,merchant=entry.merchant,category=entry.category,amount=entry.amount),{refund=false},expectedOriginal=null)
    paymentBill?.let {V6BillDetail(vm,it){paymentBill=null}}
    if(confirm)V6Confirmation(v6Text("Hapus transaksi?","Delete transaction?"),UiCopy.text("Delete"),{confirm=false},{confirm=false;vm.delete(entry,back)},danger=true){
        Panel {Text(entry.merchant,fontSize=16.sp,fontWeight=FontWeight.SemiBold);V6MoneyText(visibleMoney(false,entry.amount),fontSize=28.sp)}
        Caption(v6Text("Saldo akan diperbarui. Kamu bisa membatalkan penghapusan dari daftar transaksi.","Balances will update. You can undo this deletion from the transaction list."))
    }
}
