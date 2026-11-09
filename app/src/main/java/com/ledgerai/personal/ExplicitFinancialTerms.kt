package com.ledgerai.personal

import java.time.LocalDate
import java.time.YearMonth

/** Literal user terms constrain model slots. They do not authorize a financial write. */
object ExplicitFinancialTerms {
    private val feeLabel="(?:biaya\\s+(?:admin(?:istrasi)?|transfer)|admin(?:istrasi)?|(?:transfer\\s+)?fee)(?:-?nya)?"
    private val numericFee=Regex("(?i)\\b$feeLabel(?:\\s+(?:ternyata|sebesar|sejumlah|adalah|cuma|jadi|hanya|sekarang|now|is|of|was|just))*\\s*[:=]?\\s*(?:rp[.]?\\s*)?(\\d[\\d.,]*(?:\\s*(?:rb|ribu|k|jt|juta))?)")
    fun literalDate(text:String):LocalDate? {
        val dates=EvidenceDates.claims(text)
        if(dates.any {it.iso==null})return null
        return dates.mapNotNull {it.iso}.distinct().singleOrNull()?.let(LocalDate::parse)
    }
    fun eventDate(text:String,today:LocalDate):LocalDate? {
        if(EvidenceDates.claims(text).isNotEmpty())return literalDate(text)
        literalDate(text)?.let {return it}
        val yesterday=Regex("(?i)\\b(?:kemarin|yesterday)\\b").containsMatchIn(text)
        val current=Regex("(?i)\\b(?:tadi|barusan|today|hari ini)\\b").containsMatchIn(text)
        return when {yesterday&&!current->today.minusDays(1);current&&!yesterday->today;else->null}
    }
    fun singleAmount(text:String):Long? {
        if(Regex("(?i)\\b(?:bukan|jangan|not|ignore|batal|biaya(?:-?nya)?|admin(?:istrasi)?(?:-?nya)?|fee(?:-?nya)?|ongkir|diskon|discount|voucher|cashback)\\b|[+*/]").containsMatchIn(text))return null
        var amounts=text
        EvidenceDates.claims(text).forEach {amounts=amounts.replace(it.raw," ")}
        amounts=amounts.replace(Regex("(?i)\\b(?:tgl[.]?|tanggal|day)\\s+\\d{1,2}\\b")," ")
        return AgentLanguage.amounts(amounts).singleOrNull()
    }
    fun transferFee(text:String):Long? {
        val label=feeLabel
        // Negated/contradictory terms need semantic resolution rather than a literal override.
        if(Regex("(?i)\\b(?:bukan|jangan|not|ignore|batal)\\s+(?:\\w+\\s+){0,2}$label").containsMatchIn(text))return null
        val matches=numericFee.findAll(text).toList()
        if(matches.size>1)return null // Could be separate charges; the model must resolve/sum them.
        val value=matches.singleOrNull()?.groupValues?.get(1)?.let {runCatching {Money.parse(it.trimEnd('.',','))}.getOrNull()}
        val free=Regex("(?i)\\b(?:tanpa|bebas|gratis|no|without)\\s+(?:biaya\\s+)?$label\\b|\\b$label\\s+(?:gratis|nol|zero|free|waived)\\b").containsMatchIn(text)
        return if(free&&value!=null&&value!=0L)null else value?:0L.takeIf {free}
    }
    fun transferPrincipal(text:String):Long? {
        if(Regex("(?i)\\b(?:total|termasuk|include[ds]?|including|debit|bukan|jangan|not|ignore|batal)\\b").containsMatchIn(text)||transferFee(text)==null)return null
        return AgentLanguage.amounts(numericFee.replace(text," ")).singleOrNull()
    }
    /** Only an explicit additive delivery charge and one remaining principal are unambiguous.
     * Inclusive totals, discounts, negation, item counts and other charges defer to the model/review. */
    fun additivePurchaseTotal(text:String):Long? {
        if(Regex("(?i)\\b(?:total|termasuk|include[ds]?|inclusive|diskon|discount|voucher|potongan|bukan|jangan|not|ignore)\\b").containsMatchIn(text))return null
        val charges=Regex("(?i)(?:\\b(?:plus|ditambah|tambah)\\s+|\\+\\s*)(?:ongkir|(?:biaya\\s+)?(?:pengiriman|kirim)|delivery(?:\\s+fee)?|shipping(?:\\s+fee)?)\\s*[:=]?\\s*(?:rp[.]?\\s*)?(\\d[\\d.,]*(?:\\s*(?:rb|ribu|k|jt|juta))?)").findAll(text).toList()
        if(charges.size!=1)return null
        val principal=AgentLanguage.amounts(text.removeRange(charges.single().range)).singleOrNull()?:return null
        val extra=runCatching {Money.parse(charges.single().groupValues[1].trimEnd('.',','))}.getOrNull()?:return null
        return runCatching {Math.addExact(principal,extra)}.getOrNull()?.takeIf {it in 1..Money.MAX}
    }
    fun paymentCount(text:String):Int? = Regex("(?i)\\b(?:cicil(?:an)?(?:\\s+sebanyak)?|dibayar)\\s+(\\d{1,3})\\s*(?:kali|bulan|bln|months?|payments?)\\b").find(text)?.groupValues?.get(1)?.toIntOrNull()?.takeIf {it in 1..120}
    fun recurringDay(text:String):Int? = Regex("(?i)\\b(?:(?:se)?tiap\\s+(?:tgl[.]?|tanggal)|every\\s+day)\\s*(\\d{1,2})\\b").find(text)?.groupValues?.get(1)?.toIntOrNull()?.takeIf {it in 1..31}
    fun nextDue(day:Int,today:LocalDate):LocalDate {
        require(day in 1..31)
        val month=YearMonth.from(today)
        val candidate=month.atDay(minOf(day,month.lengthOfMonth()))
        val next=if(candidate<today)month.plusMonths(1)else month
        return next.atDay(minOf(day,next.lengthOfMonth()))
    }
}
