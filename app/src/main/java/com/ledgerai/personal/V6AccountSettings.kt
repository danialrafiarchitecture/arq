package com.ledgerai.personal

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalDate

/** Separate V6 routes reuse the reviewed account write; identity and opening balance stay intact. */
@Composable fun V6AccountSettings(vm:LedgerViewModel,account:Account,credit:Boolean,dismiss:()->Unit) {
    val request=remember(account.id){uid()}
    var provider by remember {mutableStateOf(account.provider)};var kind by remember {mutableStateOf(account.loanKind)}
    var limit by remember {mutableStateOf(Money.edit(account.creditLimit))}
    var statement by remember {mutableStateOf(account.statementDay.takeIf {it>0}?.toString().orEmpty())}
    var due by remember {mutableStateOf(account.dueDay.takeIf {it>0}?.toString().orEmpty())}
    var monthly by remember {mutableStateOf(account.monthlyEnabled)}
    var rate by remember {mutableStateOf(account.annualRate)};var tax by remember {mutableStateOf((account.interestTaxBps.toBigDecimal()/100.toBigDecimal()).toPlainString())}
    var admin by remember {mutableStateOf(Money.edit(account.adminFee))};var card by remember {mutableStateOf(Money.edit(account.cardFee))}
    var start by remember {mutableStateOf(account.interestStart.ifBlank {LocalDate.now().toString()})}
    var posting by remember {mutableStateOf(account.nextPosting.ifBlank {LocalDate.now().plusMonths(1).toString()})}
    var legacy by remember {mutableStateOf(account.interestMode=="Legacy fixed")}
    var error by remember {mutableStateOf<String?>(null)}
    Form(v6Text(if(credit)"Pengaturan kredit"else"Bunga & biaya rekening",if(credit)"Credit settings"else"Interest & account fees"),dismiss,fullScreen=true,footer={SaveButton(v6Text("Simpan pengaturan","Save settings")){
        runCatching {
            val updated=if(credit){
                val s=statement.toIntOrNull()?:0;val d=due.toIntOrNull()?:0
                require(s in 0..31&&d in 0..31){v6Text("Gunakan tanggal 1–31.","Use days 1–31.")}
                account.copy(provider=provider.trim(),loanKind=kind,creditLimit=Money.parse(limit),statementDay=s,dueDay=d)
            }else{
                val next=LocalDate.parse(posting);val taxBps=tax.replace(',','.').toBigDecimal().multiply(100.toBigDecimal()).intValueExact()
                account.copy(monthlyEnabled=monthly,annualRate=CreditEngine.rate(rate).toPlainString(),interestTaxBps=taxBps,adminFee=Money.parse(admin),cardFee=Money.parse(card),interestStart=LocalDate.parse(start).toString(),nextPosting=next.toString(),postingDay=if(account.nextPosting==posting)account.postingDay else next.dayOfMonth,interestMode=if(legacy)"Legacy fixed"else"Daily annual")
            }
            vm.saveReviewed(updated,request,dismiss)
        }.onFailure {error=it.message}
    }}){
        Caption(account.name)
        if(credit){
            Field("Provider",provider,{provider=it});Choice(v6Text("Jenis kredit","Loan kind"),kind,listOf("Credit card","PayLater","Personal loan","Installment","Other")){kind=it}
            Field(v6Text("Limit · IDR","Limit · IDR"),limit,{limit=it});Field(v6Text("Tanggal cetak · 1–31","Statement day · 1–31"),statement,{statement=it});Field(v6Text("Jatuh tempo · 1–31","Due day · 1–31"),due,{due=it})
        }else{
            Toggle(v6Text("Bunga & biaya bulanan","Monthly interest & fees"),"",monthly){monthly=it}
            if(legacy){Caption(v6Text("Bunga tetap lama dipertahankan.","Existing fixed interest is preserved."));TextButton({legacy=false}){Text(v6Text("Gunakan bunga tahunan","Use annual interest"))}}
            if(!legacy)Field(v6Text("Bunga tahunan · %","Annual interest · %"),rate,{rate=it})
            Field(v6Text("Pajak bunga · %","Interest tax · %"),tax,{tax=it});Field(v6Text("Biaya admin bulanan · IDR","Monthly admin fee · IDR"),admin,{admin=it});Field(v6Text("Biaya kartu · IDR","Monthly card fee · IDR"),card,{card=it})
            DateField(v6Text("Awal periode bunga","Interest period starts"),start){start=it};DateField(v6Text("Tanggal posting berikutnya","Next posting date"),posting){posting=it}
        }
        InlineValidationMessage(error)
    }
}
