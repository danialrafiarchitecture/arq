package com.ledgerai.personal

import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.google.gson.Gson
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Capability probe only; production still validates semantics and reviews every write. */
class OnePatchConstrainedOutputTest {
    @Test fun nativeRegexAndJsonSchemaWorkWithSelectedBackend():Unit=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        val backend=InstrumentationRegistry.getArguments().getString("arq_constraint_backend")?:"GPU"
        require(backend in setOf("GPU","CPU"))
        val prefs=context.getSharedPreferences("settings",0)
        val previous=prefs.getString("aiBackend","GPU")
        prefs.edit().putString("aiBackend",backend).commit()
        val ai=LocalAi(context)
        val rows=mutableListOf<Map<String,Any?>>()
        ActivityScenario.launch(MainActivity::class.java).use {
            try {
                assertTrue(ai.installed())
                for(kind in listOf("regex","json","planner")) {
                    assertTrue("Existing ARQ thermal protection",AiBenchmark.thermal(context)<2)
                    val lease=AiTaskService.begin(context){ai.cancel()}
                    val started=android.os.SystemClock.elapsedRealtime()
                    var raw="";var failure:String?=null
                    ai.beginRequestTiming()
                    try {
                        if(kind=="regex") {
                            raw=ai.infer("Classify the requested outcome. There is an UNSAVED transfer draft. Return one word: answer, ledger, capture, review, revise, navigate or compose. Correcting this draft is revise.","Adminnya cuma 500, nominal transfer tetap seperti tadi.",thinking=false,outputTokens=64,structured=true,localizeProse=false,responsePattern="(answer|ledger|capture|review|revise|navigate|compose)")
                            assertEquals("revise",raw.trim())
                        } else if(kind=="json") {
                            val schema=mapOf<String,Any>("type" to "object","properties" to mapOf("type" to mapOf("type" to "string","enum" to listOf("Expense","Income","Transfer")),"amount" to mapOf("type" to "string"),"source" to mapOf("type" to "string","enum" to listOf("BCA","GoPay"))),"required" to listOf("type","amount","source"),"additionalProperties" to false)
                            raw=ai.infer("Extract a new purchase as JSON with type, amount in rupiah and source. Preserve digits; purchases are Expense.","Bayar makan di Kedai Zevana 60875 rupiah lewat GoPay.",thinking=false,outputTokens=128,structured=true,localizeProse=false,responseSchema=schema)
                            val result=JsonParser.parseString(raw.trim()).asJsonObject
                            assertEquals(setOf("type","amount","source"),result.keySet())
                            assertEquals("Expense",result["type"].asString);assertEquals("60875",result["amount"].asString);assertEquals("GoPay",result["source"].asString)
                        } else {
                            val payment=mapOf("type" to "object","properties" to mapOf("name" to mapOf("type" to "string","enum" to listOf("prepare_bill_payment")),"arguments" to mapOf("type" to "object","properties" to mapOf("target" to mapOf("type" to "string"),"source" to mapOf("type" to "string")),"required" to listOf("target"),"additionalProperties" to false)),"required" to listOf("name","arguments"),"additionalProperties" to false)
                            val answer=mapOf("type" to "object","properties" to mapOf("name" to mapOf("type" to "string","enum" to listOf("answer")),"reply" to mapOf("type" to "string")),"required" to listOf("name","reply"),"additionalProperties" to false)
                            raw=ai.infer("Choose one tool or answer using JSON. An existing unpaid bill is Proteksi Sehat. Reporting it already paid calls prepare_bill_payment with target set to its name and source BCA. The tool prepares review only.","Proteksi Sehat barusan lunas, yang kepotong BCA. Masukin pembayarannya.",thinking=false,outputTokens=192,structured=true,localizeProse=false,responseSchema=mapOf("oneOf" to listOf(payment,answer)))
                            JsonParser.parseString(raw.trim()).asJsonObject
                            val call=requireNotNull(AgentPlanCodec.call(raw))
                            assertEquals("prepare_bill_payment",call.name);assertEquals("Proteksi Sehat",call.arguments["target"]);assertEquals("BCA",call.arguments["source"])
                        }
                    } catch(t:kotlinx.coroutines.CancellationException){failure=t.message?:"Cancelled";throw t}
                    catch(t:Throwable){failure=t.message?:t.javaClass.simpleName}
                    finally {
                        AiTaskService.finish(context,lease)
                        rows+=mapOf("kind" to kind,"backend" to backend,"visibleOutput" to raw.take(500),"failure" to failure,"elapsedMs" to android.os.SystemClock.elapsedRealtime()-started,"timings" to ai.requestTimings())
                    }
                }
                assertTrue(rows.filter {it["failure"]!=null}.joinToString {it["kind"].toString()+": "+it["failure"]},rows.all {it["failure"]==null})
            } finally {
                ai.release();prefs.edit().putString("aiBackend",previous).commit()
                File(context.getExternalFilesDir(null),"qa-onepatch-constrained-$backend.json").writeText(Gson().toJson(rows))
            }
        }
    }
}
