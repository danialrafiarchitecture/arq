package com.ledgerai.personal

import java.time.LocalDate

/** Verify date tokens as well as money; a fluent follow-up must not invent a due date. */
object EvidenceDates {
    data class Claim(val raw:String,val iso:String?)
    private val months=listOf("january|januari|jan","february|februari|feb","march|maret|mar","april|apr","may|mei","june|juni|jun","july|juli|jul","august|agustus|aug|agu","september|sep","october|oktober|oct|okt","november|nov","december|desember|dec|des")
    private val monthPattern=months.joinToString("|")
    private fun date(year:String,month:Int?,day:String):String?=runCatching {require(year.length==4);LocalDate.of(year.toInt(),requireNotNull(month),day.toInt()).toString()}.getOrNull()
    fun claims(text:String):List<Claim> {
        val iso=Regex("(?<![0-9])([0-9]{1,5})([-/.])([0-9]{1,3})([-/.])([0-9]{1,5})(?![0-9])").findAll(text)
            .filter {it.groupValues[2]!="."||it.groupValues[4]!="."} // grouped money is not a date
            .map {match->val a=match.groupValues[1];val b=match.groupValues[3];val c=match.groupValues[5]
                val value=when {a.length==4&&b.length<=2&&c.length<=2->date(a,b.toIntOrNull(),c);c.length==4&&a.length<=2&&b.length<=2->date(c,b.toIntOrNull(),a);else->null}
                Claim(match.value,value)}.toList()
        fun month(value:String)=months.indexOfFirst {Regex("(?i)^(?:$it)$").matches(value)}.takeIf {it>=0}?.plus(1)
        val dayFirst=Regex("(?i)\\b([0-9]{1,2})\\s+($monthPattern)\\s+([0-9]{4})\\b").findAll(text).map {Claim(it.value,date(it.groupValues[3],month(it.groupValues[2]),it.groupValues[1]))}
        val monthFirst=Regex("(?i)\\b($monthPattern)\\s+([0-9]{1,2}),?\\s+([0-9]{4})\\b").findAll(text).map {Claim(it.value,date(it.groupValues[3],month(it.groupValues[1]),it.groupValues[2]))}
        return iso+dayFirst.toList()+monthFirst.toList()
    }
}
