package com.ledgerai.personal

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

/** Presentation preference only. Money.format remains canonical for tools, exports and validation. */
object DisplayMoney {
    var decimals by mutableStateOf(true)
    fun format(value:Long,showDecimals:Boolean=decimals):String = if(showDecimals)Money.format(value)else
        "Rp."+NumberFormat.getNumberInstance(Locale("id","ID")).apply {minimumFractionDigits=0;maximumFractionDigits=0}.format(BigDecimal.valueOf(value,2))
    /** Render canonical amounts after inference; stored evidence, exports and user messages stay exact. */
    fun prose(text:String):String = if(decimals)text else Regex("(?i)Rp[.]?\\s*(-?[0-9]+(?:\\.[0-9]{3})*,[0-9]{2})(?![0-9])").replace(text) {match->
        val raw=match.groupValues[1]
        val value=runCatching {Money.parse(raw.removePrefix("-"))*(if(raw.startsWith('-'))-1L else 1L)}.getOrNull()
        value?.let {format(it,false)}?:match.value
    }
}

