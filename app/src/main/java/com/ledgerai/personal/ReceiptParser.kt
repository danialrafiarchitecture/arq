package com.ledgerai.personal

import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Conservative offline suggestions. Ambiguous totals stay zero for manual review. */
object ReceiptParser {
    fun parse(text:String,account:String,rules:List<Rule>):Entry {
        val lines=text.lines().map {it.trim()}.filter {it.isNotEmpty()}
        val totals=lines.filter {Regex("(?i)\\b(grand total|total bayar|total payment|amount due|total)\\b").containsMatchIn(it) && !Regex("(?i)sub\\s*total|change|kembali|cash|tunai").containsMatchIn(it)}
        fun amounts(line:String)=Regex("(?:Rp\\s*)?\\d[\\d.,]*").findAll(line).mapNotNull {runCatching {Money.parse(it.value)}.getOrNull()}.filter {it>0}.toList()
        val preferred=totals.filter {Regex("(?i)grand total|total bayar|amount due").containsMatchIn(it)}.ifEmpty {totals}
        val candidates=preferred.mapNotNull {amounts(it).lastOrNull()}.distinct()
        val amount=candidates.singleOrNull()?:0L
        val iso=Regex("\\b20\\d{2}-\\d{2}-\\d{2}\\b").find(text)?.value
        val local=Regex("\\b\\d{2}[/.-]\\d{2}[/.-]20\\d{2}\\b").find(text)?.value
        val date=runCatching {if(iso!=null)LocalDate.parse(iso) else if(local!=null)LocalDate.parse(local.replace('.','/').replace('-','/'),DateTimeFormatter.ofPattern("dd/MM/uuuu")) else LocalDate.now()}.getOrDefault(LocalDate.now())
        val missing=buildList {add("payment account");if(iso==null && local==null)add("date");if(amount==0L)add("total")}
        return Entry(amount=amount,account=account,merchant=lines.firstOrNull().orEmpty().take(120),category=Finance.category(text,rules),date=date.toString(),method="receipt_scan",note="Review ${missing.joinToString()}; ${if(iso==null && local==null)"date defaulted to today; " else ""}verify items, discounts, tax and payment method.\n"+text.take(3000))
    }
}
