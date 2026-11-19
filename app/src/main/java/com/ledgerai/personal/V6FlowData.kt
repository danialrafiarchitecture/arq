package com.ledgerai.personal

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth

/** Display comparisons only: reuse ledger income/refund semantics, never persist chart values. */
object V6FlowData {
    data class Series(val month:YearMonth,val current:List<Long>,val previous:List<Long>,val average:List<Long>,val cutoff:Int)
    data class Presentation(val chart:Series,val income:Series,val spending:Series)
    fun presentation(entries:List<Entry>,month:YearMonth,mode:String,today:LocalDate=LocalDate.now()):Presentation {
        val income=build(entries,month,"Income",today)
        val spending=build(entries,month,"Spending",today)
        return Presentation(when(mode){"Income"->income;"Spending"->spending;else->build(entries,month,"Overview",today)},income,spending)
    }
    fun build(entries:List<Entry>,month:YearMonth,mode:String,today:LocalDate=LocalDate.now()):Series {
        val cutoff=when {month>YearMonth.from(today)->0;month==YearMonth.from(today)->today.dayOfMonth;else->month.lengthOfMonth()}
        fun series(period:YearMonth):List<Long> {
            val daily=LongArray(period.lengthOfMonth())
            entries.forEach {entry->
                val date=runCatching {LocalDate.parse(entry.date)}.getOrNull()
                if(!entry.deleted&&date!=null&&date<=today&&YearMonth.from(date)==period){
                    val value = when (mode) {
                        "Income" -> FinancialActivity.income(entry)
                        "Spending" -> FinancialActivity.spending(entry)
                        else -> Math.subtractExact(FinancialActivity.income(entry), FinancialActivity.spending(entry))
                    }
                    daily[date.dayOfMonth-1]=Math.addExact(daily[date.dayOfMonth-1],value)
                }
            }
            var total=0L
            return daily.map {total=Math.addExact(total,it);total}
        }
        val current=series(month)
        val prior=(1L..3L).map {series(month.minusMonths(it))}
        val previous=List(month.lengthOfMonth()){day->prior[0][day.coerceAtMost(prior[0].lastIndex)]}
        val average=List(month.lengthOfMonth()){day->prior.fold(BigDecimal.ZERO){sum,values->sum+BigDecimal.valueOf(values[day.coerceAtMost(values.lastIndex)])}.divide(BigDecimal(3),0,RoundingMode.HALF_UP).longValueExact()}
        return Series(month,current,previous,average,cutoff)
    }
}
