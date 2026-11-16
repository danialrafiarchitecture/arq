package com.ledgerai.personal

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

/** Immutable review snapshot. Confirm invokes the native idempotent write, never the UI itself. */
@Composable fun V6TransactionReview(entry:Entry,accounts:List<Account>,installments:InstallmentDraft?,dismiss:()->Unit,confirm:()->Unit) {
    Form(v6Text("Review transaksi","Review transaction"),dismiss,fullScreen=true,footer={
        Button(confirm,Modifier.fillMaxWidth().height(52.dp),enabled=!LocalTransactionSaving.current,colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.onBackground,contentColor=MaterialTheme.colorScheme.background)){Text(v6Text("Konfirmasi simpan","Confirm & save"),fontSize=12.sp)}
        TextButton(dismiss,Modifier.fillMaxWidth(),enabled=!LocalTransactionSaving.current){Text(v6Text("Sesuaikan","Adjust"),fontSize=12.sp)}
    }){
        Panel {Text(UiCopy.text(entry.type),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant);V6MoneyText(DisplayMoney.format(entry.amount),fontSize=32.sp,fontWeight=FontWeight.SemiBold)}
        V6MenuGroup {
            V6DetailLine(v6Text("Nama","Name"),entry.merchant.ifBlank {"—"})
            V6DetailLine(UiCopy.text("Account"),accounts.firstOrNull {it.id==entry.account}?.name?:"—")
            if(entry.destination.isNotBlank())V6DetailLine(v6Text("Tujuan","Destination"),accounts.firstOrNull {it.id==entry.destination}?.name?:"—")
            V6DetailLine(UiCopy.text("Date"),entry.date)
            if(entry.type in listOf("Expense","Income","Refund"))V6DetailLine(UiCopy.text("Category"),UiCopy.text(entry.category))
            if(entry.transferFee>0)V6DetailLine(v6Text("Biaya admin","Admin fee"),DisplayMoney.format(entry.transferFee))
            if(entry.transferFee>0)V6DetailLine(v6Text("Total terdebit","Total debited"),DisplayMoney.format(entry.amount+entry.transferFee))
            if(installments!=null)V6DetailLine(v6Text("Cicilan","Installments"),v6Text("${installments.months} pembayaran","${installments.months} payments"))
        }
        if(entry.splits.isNotBlank())Panel {entry.splits.split(';').forEach {part->V6DetailLine(UiCopy.text(part.substringBefore('|')),DisplayMoney.format(Money.parse(part.substringAfter('|'))))}}
        if(entry.note.isNotBlank())Text(entry.note,fontSize=12.sp)
    }
}

@Composable fun V6DuplicateReview(entry:Entry,existing:Entry,accounts:List<Account>,dismiss:()->Unit,view:()->Unit,proceed:()->Unit) {
    Form(v6Text("Kemungkinan duplikat","Possible duplicate"),dismiss,fullScreen=true,footer={
        SaveButton(v6Text("Periksa catatan","View existing record"),view)
        TextButton(proceed,Modifier.fillMaxWidth()){Text(v6Text("Simpan sebagai transaksi berbeda","Save as a different transaction"),fontSize=12.sp)}
    }){
        Panel {Text(v6Text("Catatan serupa ditemukan","Similar record found"),fontSize=16.sp,fontWeight=FontWeight.SemiBold);Text(existing.merchant,fontSize=13.sp);V6MoneyText(DisplayMoney.format(existing.amount),fontSize=26.sp);Caption("${existing.date} · ${accounts.firstOrNull {it.id==existing.account}?.name.orEmpty()}")}
        Text(v6Text("Tanggal, akun, jenis, nominal, dan merchant sama dengan catatan yang ada.","Date, account, type, amount and merchant match an existing record."),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
