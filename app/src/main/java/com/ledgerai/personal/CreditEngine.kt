package com.ledgerai.personal

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth

/** Calculated schedules are estimates. Explicit provider amounts take precedence. */
object CreditEngine {
    val methods=listOf("Monthly flat", "Monthly reducing", "Total percentage", "Fixed interest", "Provider schedule")
    data class Cycle(val start:LocalDate,val statement:LocalDate,val due:LocalDate)
    data class Part(val due:LocalDate,val principal:Long,val interest:Long,val fee:Long=0) {
        val total:Long get()=Math.addExact(Math.addExact(principal,interest),fee)
    }
    fun rate(text:String):BigDecimal=text.trim().replace(',','.').toBigDecimal().also {require(it>=BigDecimal.ZERO && it<=BigDecimal(100)){"Use a rate from 0 to 100%"}}
    fun day(month:YearMonth,day:Int)=month.atDay(day.coerceIn(1,month.lengthOfMonth()))
    fun cycle(posted:LocalDate,statementDay:Int,dueDay:Int):Cycle {
        require(statementDay in 1..31 && dueDay in 1..31){"Set the credit account's statement day and due day first"}
        var closing=day(YearMonth.from(posted),statementDay)
        if(posted>closing)closing=day(YearMonth.from(posted).plusMonths(1),statementDay)
        var due=day(YearMonth.from(closing),dueDay)
        if(due<=closing)due=day(YearMonth.from(closing).plusMonths(1),dueDay)
        return Cycle(day(YearMonth.from(closing).minusMonths(1),statementDay).plusDays(1),closing,due)
    }
    private fun rounded(n:BigDecimal)=n.setScale(0,RoundingMode.HALF_UP).longValueExact()
    fun schedule(principal:Long,months:Int,first:LocalDate,method:String,rate:String,fixed:Long=0,anchor:Int=first.dayOfMonth):List<Part> {
        require(principal in 1..Money.MAX && months in 1..120 && principal>=months){"Use 1–120 payments with at least Rp.0,01 principal per payment"}
        require(method in methods)
        val r=if(method in listOf("Fixed interest","Provider schedule"))BigDecimal.ZERO else rate(rate).divide(BigDecimal(100))
        val totalInterest=when(method){"Monthly flat"->rounded(principal.toBigDecimal()*r*months.toBigDecimal());"Total percentage"->rounded(principal.toBigDecimal()*r);else->fixed}
        require(totalInterest in 0..Money.MAX)
        var left=principal
        val parts=(0 until months).map {i->
            val p=if(i==months-1)left else rounded(principal.toBigDecimal().divide(months.toBigDecimal(),12,RoundingMode.HALF_UP))
            val interest=if(method=="Monthly reducing")rounded(left.toBigDecimal()*r) else totalInterest/months+if(i==months-1)totalInterest%months else 0
            left-=p
            Part(day(YearMonth.from(first).plusMonths(i.toLong()),anchor),p,interest)
        }
        validate(principal,parts)
        return parts
    }
    fun validate(principal:Long,parts:List<Part>) {
        require(parts.isNotEmpty() && parts.size<=120)
        require(parts.all {it.principal>=0 && it.interest>=0 && it.fee>=0 && it.total in 1..Money.MAX}){"Each payment must have nonnegative components and a positive total"}
        require(parts.sumOf {it.principal}==principal){"Principal difference: ${Money.format(principal-parts.sumOf {it.principal})}"}
        require(parts.sumOf {it.total}<=Money.MAX)
        require(parts.zipWithNext().all {(a,b)->b.due>a.due}){"Payment dates must be in increasing order"}
    }
    fun encode(parts:List<Part>):String=com.google.gson.Gson().toJson(parts.map {listOf(it.due.toString(),it.principal.toString(),it.interest.toString(),it.fee.toString())})
    fun decode(value:String):List<Part> = runCatching {
        com.google.gson.JsonParser.parseString(value).asJsonArray.map {row->val a=row.asJsonArray;Part(LocalDate.parse(a[0].asString),a[1].asLong,a[2].asLong,a[3].asLong)}
    }.getOrDefault(emptyList())
    fun reconcile(principal:Long,parts:List<Part>,distribute:Boolean):List<Part> {
        require(parts.isNotEmpty())
        val difference=principal-parts.sumOf {it.principal}
        val result=parts.mapIndexed {i,p->p.copy(principal=p.principal+if(distribute)difference/parts.size+if(i==parts.lastIndex)difference%parts.size else 0 else if(i==parts.lastIndex)difference else 0)}
        validate(principal,result);return result
    }
    fun dailyInterest(account:Account,entries:List<Entry>,start:LocalDate,endExclusive:LocalDate,annualRate:String):Long {
        require(endExclusive>start && endExclusive<=start.plusYears(2)){"Interest period must be between one day and two years"}
        val rate=rate(annualRate).divide(BigDecimal(100));var day=start;var sum=BigDecimal.ZERO
        while(day<endExclusive) {
            val balance=Finance.balance(account,entries,day).coerceAtLeast(0)
            sum+=balance.toBigDecimal().multiply(rate).divide(day.lengthOfYear().toBigDecimal(),20,RoundingMode.HALF_UP)
            day=day.plusDays(1)
        }
        return rounded(sum)
    }
}
