package com.ledgerai.personal

import com.google.gson.JsonParser
import com.google.ai.edge.litertlm.ToolCall
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Executor contract fixtures, NOT evidence that a model selected these arguments correctly. */
class OnePatchGoldTest {
    private val accounts=listOf(Account(id="bank",name="BCA"),Account(id="wallet",name="GoPay",type="E-wallet"),Account(id="shop",name="ShopeePay",type="E-wallet"),Account(id="credit",name="GoPay Later",type="Credit"))
    private val snapshot=FinancialSnapshot(accounts,emptyList(),listOf(Bill(id="subscription",name="Langganan A",amount=34900000,account="wallet",due="2026-11-01")),emptyList(),emptyList(),emptyList(),LocalDate.of(2026,11,2))
    @Test fun allSyntheticGoldActionsPreserveExplicitAmountsDatesAndRelationsWithoutWriting() {
        val cases=javaClass.getResourceAsStream("/onepatch-gold.json")!!.bufferedReader().use {JsonParser.parseReader(it).asJsonArray}
        cases.forEach {row->
            val c=row.asJsonObject;val id=c["id"].asString
            val tools=AgentTools(snapshot,YearMonth.of(2026,11),Taxonomy.defaults.map {Category(it,if(it in Taxonomy.income)"Income"else"Expense")},emptyList(),request=c["text"].asString)
            val args=c["args"].asJsonObject.entrySet().associate {(key,value)->key to value.asString}
            tools.execute(ToolCall(c["skill"].asString,args))
            assertFalse(id,tools.lastExecutionFailed)
            val p=tools.proposal
            c["expected"].asJsonObject.entrySet().forEach {(key,value)->
                when(key) {
                    "navigation"->assertEquals(id,value.asString,tools.navigation)
                    "amountMinor"->assertEquals(id,value.asLong,Money.parse(p!!.amount))
                    "feeMinor"->assertEquals(id,value.asLong,Money.parse(p!!.fee))
                    "source"->assertEquals(id,value.asString,p!!.account)
                    "months"->assertEquals(id,value.asInt,p!!.months)
                    "recurrenceDay"->assertEquals(id,value.asInt,p!!.recurrenceDay)
                    else->assertEquals("$id.$key",value.asString,com.google.gson.Gson().toJsonTree(p).asJsonObject[key].asString)
                }
            }
            assertTrue(snapshot.entries.isEmpty())
        }
    }
    @Test fun ambiguityAndUnfamiliarCategoriesNeverUseTheShortcut() {
        val categories=Taxonomy.defaults.map {Category(it)}
        listOf("jangan beli kopi 30rb BCA","kalau beli kopi 30rb BCA gimana?","beli novel Arunika 45rb BCA lalu transfer 10rb ke GoPay","beli qzxv 80rb BCA").forEach {text->assertNull(text,HybridUnderstanding.prepare(text,snapshot,categories,emptyList(),null))}
    }
}
