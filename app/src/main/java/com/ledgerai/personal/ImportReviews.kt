package com.ledgerai.personal

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import java.time.LocalDate

object ScheduleRows {
    fun parse(table:List<List<String>>):Pair<String,List<CreditEngine.Part>> {
        require(table.size in 2..121){"Use 1–120 schedule rows"};val header=table.first().map {it.trim().lowercase()};val identifiers=mutableSetOf<String>()
        val parts=table.drop(1).mapIndexed {i,row->fun cell(name:String)=row.getOrElse(header.indexOf(name)){""}.trim()
            identifiers+=cell("plan_id");require(cell("status").let {it.isBlank()||it in listOf("Unpaid","Active")}){"Paid rows are preserved. Import only unpaid schedule rows."}
            require(cell("payment_number").toIntOrNull()==(table[1].getOrElse(header.indexOf("payment_number")){""}.toIntOrNull()?:1)+i){"Payment numbers must be consecutive"}
            val part=CreditEngine.Part(LocalDate.parse(cell("due_date")),Money.parse(cell("principal")),Money.parse(cell("interest").ifBlank {"0"}),Money.parse(cell("fee").ifBlank {"0"}))
            require(part.total==Money.parse(cell("total"))){"Payment ${i+1}: total does not equal principal + interest + fee"};part
        };require(identifiers.size==1 && identifiers.single().isNotBlank()){"Choose one plan per schedule"};CreditEngine.validate(parts.sumOf {it.principal},parts);return identifiers.single() to parts
    }
}

@Composable fun ScheduleImportReview(vm:LedgerViewModel,external:String,parts:List<CreditEngine.Part>,dismiss:()->Unit) {
    val plans by vm.installments.collectAsState();val bills by vm.bills.collectAsState();var planId by remember {mutableStateOf("")};var error by remember {mutableStateOf<String?>(null)}
    val plan=plans.firstOrNull {it.id==planId}
    Form("Review provider schedule",dismiss){Text(UiCopy.text("Reference $external"));Choice("Existing plan",plan?.name.orEmpty(),plans.filter {it.status=="Active"}.map {"${it.name} · ${it.createdDate}"}){label->planId=plans.first {"${it.name} · ${it.createdDate}"==label}.id};Text(UiCopy.text("${parts.size} payments · ${DisplayMoney.format(parts.sumOf {it.total})}"),fontWeight=FontWeight.Bold);parts.forEachIndexed {i,row->Text(UiCopy.text("${i+1} · ${row.due}"));Caption("${DisplayMoney.format(row.principal)} + ${DisplayMoney.format(row.interest)} interest + ${DisplayMoney.format(row.fee)} fees = ${DisplayMoney.format(row.total)}")};ErrorText(error);SaveButton("Apply unpaid schedule"){runCatching {val selected=plan?:error("Import the purchase/plan first, then choose it here");val old=bills.filter {it.installmentId==selected.id&&it.status in listOf("Active","Paid")}.sortedBy {it.due};val active=old.filter {it.status=="Active"};CreditEngine.validate(active.sumOf {it.principalAmount},parts);if(old.any {it.status=="Paid"}){require(active.size==parts.size){"Paid history is fixed. Match the remaining payment count"};vm.correctUnpaid(selected,active.zip(parts),dismiss,method="Provider schedule",calculated=CreditEngine.encode(parts))}else vm.revisePlan(selected,parts,selected.sourceAccount,"Provider schedule",selected.monthlyRate,CreditEngine.encode(parts),dismiss)}.onFailure {error=it.message}}}
}

@Composable fun TableMappingReview(table:List<List<String>>,accounts:List<Account>,complete:(List<List<String>>)->Unit,dismiss:()->Unit) {
    val headers=table.firstOrNull().orEmpty();val optional=listOf("(none)")+headers
    fun guess(vararg aliases:String)=headers.firstOrNull {h->aliases.any {h.equals(it,true)}}.orEmpty()
    var date by remember {mutableStateOf(guess("date","tanggal","transaction date"))};var amount by remember {mutableStateOf(guess("amount","nominal","jumlah"))};var merchant by remember {mutableStateOf(guess("merchant","description","keterangan","title"))};var type by remember {mutableStateOf(guess("type","jenis").ifBlank {"(none)"})};var category by remember {mutableStateOf(guess("category","kategori").ifBlank {"(none)"})};var accountCol by remember {mutableStateOf(guess("account","rekening").ifBlank {"(none)"})};var reference by remember {mutableStateOf(guess("external_id","reference_id","reference").ifBlank {"(none)"})};var commonAccount by remember {mutableStateOf("")};var commonType by remember {mutableStateOf("Signed amount")};var error by remember {mutableStateOf<String?>(null)}
    Form("Map statement columns",dismiss){Choice("Date",date,headers){date=it};Choice("Amount",amount,headers){amount=it};Choice("Merchant",merchant,headers){merchant=it};Choice("Type column",type,optional){type=it};if(type=="(none)")Choice("Transaction type",commonType,listOf("Signed amount","Expense","Income","Refund","Transfer")){commonType=it};Choice("Category",category,optional){category=it};Choice("Account column",accountCol,optional){accountCol=it};if(accountCol=="(none)")Choice("Account",commonAccount,accounts.map {it.name}){commonAccount=it};Choice("Reference",reference,optional){reference=it};ErrorText(error);SaveButton("Prepare reviews"){runCatching {require(date.isNotBlank()&&amount.isNotBlank()&&merchant.isNotBlank()){"Map date, amount and merchant"};fun cell(row:List<String>,column:String):String {return row.getOrElse(headers.indexOf(column)){""}.trim()}
val normalized=table.drop(1).map {row->listOf(cell(row,date),cell(row,amount),cell(row,merchant),if(type=="(none)")commonType.takeUnless {it=="Signed amount"}.orEmpty()else cell(row,type),cell(row,category),if(accountCol=="(none)")commonAccount else cell(row,accountCol),cell(row,reference),cell(row,guess("destination","destination_account")),cell(row,guess("fee")),cell(row,guess("currency")))};complete(listOf(listOf("date","amount","merchant","type","category","account","external_id","destination","fee","currency"))+normalized);dismiss()}.onFailure {error=it.message}}}
}
