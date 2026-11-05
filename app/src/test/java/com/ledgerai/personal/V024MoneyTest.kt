package com.ledgerai.personal

import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test
import androidx.compose.ui.text.AnnotatedString

class V024MoneyTest {
    @Test fun centsRoundTripWithoutFloatingPointLoss() {
        listOf("1.000.000,56" to 100000056L,"1000000" to 100000000L,"0,01" to 1L,"Rp.1.234,50" to 123450L,"1,25+2,75" to 400L).forEach {(input,minor)->
            assertEquals(minor,Money.parse(input));assertEquals(minor,Money.parse(Money.format(minor)));assertEquals(minor,Money.parse(Money.edit(minor)))
        }
        assertEquals("Rp.1.000.000,00",Money.format(100000000))
        assertEquals("Rp.1.000.000,56",Money.format(100000056))
        assertTrue(runCatching {Money.parse("0,0012")}.isFailure)
    }
    @Test fun paddedDecimalsKeepEveryCursorPositionValid() {
        listOf("1000000","1000000,","1000000,5","1000000,56","0,01","-1000,5").forEach {raw->
            val result=RupiahVisualTransformation.filter(AnnotatedString(raw))
            (0..raw.length).forEach {i->assertEquals(i,result.offsetMapping.transformedToOriginal(result.offsetMapping.originalToTransformed(i)))}
            (0..result.text.length).forEach {assertTrue(result.offsetMapping.transformedToOriginal(it) in 0..raw.length)}
        }
        assertEquals("1.000.000,50",RupiahVisualTransformation.filter(AnnotatedString("1000000,5")).text.text)
    }
    @Test fun oldBackupConversionIsOnceOnlyAndPreservesRatesAndSplitText() {
        val old="""{"version":1,"accounts":[{"opening":1000000,"monthlyInterest":1000,"interestTaxBps":2000}],"entries":[{"amount":1500,"splits":"Food & Dining|1500"}],"histories":[{"payload":"{\"amount\":1500}"}]}"""
        val converted=MoneyMigration.backupJson(old);val root=JsonParser.parseString(converted).asJsonObject
        assertEquals(100000000L,root["accounts"].asJsonArray[0].asJsonObject["opening"].asLong)
        assertEquals(2000,root["accounts"].asJsonArray[0].asJsonObject["interestTaxBps"].asInt)
        assertEquals("Food & Dining|1500",root["entries"].asJsonArray[0].asJsonObject["splits"].asString)
        assertEquals(150000L,JsonParser.parseString(root["histories"].asJsonArray[0].asJsonObject["payload"].asString).asJsonObject["amount"].asLong)
        assertEquals(converted,MoneyMigration.backupJson(converted))
    }
}
