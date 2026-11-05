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
    fun format(value:Long):String = if(decimals)Money.format(value)else
        "Rp."+NumberFormat.getNumberInstance(Locale("id","ID")).apply {minimumFractionDigits=0;maximumFractionDigits=0}.format(BigDecimal.valueOf(value,2))
}

