package com.ledgerai.personal

import java.time.LocalDate

/** An explicit date wins over contradictory relative wording in generated prose. */
object NarrativeDates {
    fun validateSample(text:String,purchaseCount:Int) {
        require(purchaseCount>=3||!Regex("(?i)(?:adalah|merupakan|menjadi)\\s+(?:pengeluaran|kebiasaan)\\s+rutin|(?:establishes|proves)\\s+a?\\s*(?:routine|habit)").containsMatchIn(text)) {
            "Too few observations to establish a routine; show the clearly labelled native summary instead"
        }
    }
    fun ground(text:String,today:LocalDate):String = Regex("(?i)\\b(besok|lusa|hari ini|kemarin|tomorrow|today|yesterday),?\\s+(\\d{4}-\\d{2}-\\d{2})").replace(text) {match->
        val date=runCatching {LocalDate.parse(match.groupValues[2])}.getOrNull()
        val delta=when(match.groupValues[1].lowercase()){"besok","tomorrow"->1L;"lusa"->2L;"kemarin","yesterday"->-1L;else->0L}
        if(date==today.plusDays(delta))match.value else match.groupValues[2]
    }
}
