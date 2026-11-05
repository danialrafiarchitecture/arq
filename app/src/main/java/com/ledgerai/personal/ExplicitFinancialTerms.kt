package com.ledgerai.personal

import java.time.LocalDate
import java.time.YearMonth

/** Literal user terms constrain model slots. They do not authorize a financial write. */
object ExplicitFinancialTerms {
    fun transferFee(text:String):Long? = Regex("(?i)\\b(?:biaya\\s+admin|admin|transfer\\s+fee)\\s*(?:rp[.]?\\s*)?(\\d[\\d.,]*(?:\\s*(?:rb|ribu|k|jt|juta))?)").find(text)?.groupValues?.get(1)?.let {runCatching {Money.parse(it)}.getOrNull()}
    fun paymentCount(text:String):Int? = Regex("(?i)\\b(?:cicil(?:an)?(?:\\s+sebanyak)?|dibayar)\\s+(\\d{1,3})\\s*(?:kali|bulan|bln|months?|payments?)\\b").find(text)?.groupValues?.get(1)?.toIntOrNull()?.takeIf {it in 1..120}
    fun recurringDay(text:String):Int? = Regex("(?i)\\b(?:setiap\\s+(?:tgl[.]?|tanggal)|every\\s+day)\\s*(\\d{1,2})\\b").find(text)?.groupValues?.get(1)?.toIntOrNull()?.takeIf {it in 1..31}
    fun nextDue(day:Int,today:LocalDate):LocalDate {
        require(day in 1..31)
        val month=YearMonth.from(today)
        val candidate=month.atDay(minOf(day,month.lengthOfMonth()))
        val next=if(candidate<today)month.plusMonths(1)else month
        return next.atDay(minOf(day,next.lengthOfMonth()))
    }
}
