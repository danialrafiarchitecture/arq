package com.ledgerai.personal

import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.google.gson.Gson
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Separate backend/slot-copy fidelity from orchestration. Synthetic visible outputs only. */
class OnePatchRuntimeProbeTest {
    @Test fun literalAmountsSurviveShortInference():Unit=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        val args=InstrumentationRegistry.getArguments()
        val backend=args.getString("arq_probe_backend")?:"GPU"
        require(backend in setOf("GPU","CPU"))
        val prefs=context.getSharedPreferences("settings",0)
        val previous=prefs.getString("aiBackend","GPU")
        prefs.edit().putString("aiBackend",backend).commit()
        val ai=LocalAi(context)
        val rows=mutableListOf<Map<String,Any?>>()
        val failures=mutableListOf<String>()
        ActivityScenario.launch(MainActivity::class.java).use {
            try {
                assertTrue(ai.installed())
                listOf(60875L,860125L).forEach {amount->
                    assertTrue("Stop rather than heat-stress the phone",AiBenchmark.thermal(context)<2)
                    val lease=AiTaskService.begin(context){ai.cancel()}
                    val start=android.os.SystemClock.elapsedRealtime()
                    var raw="";var error:String?=null
                    try {
                        raw=ai.infer("Extract this NEW transaction. Return only JSON keys type, amount (integer rupiah), source. Expense is money paid; Income is money received. Preserve the exact digits.","Bayar makan siang di Kedai Embun $amount rupiah lewat GoPay.",thinking=false,outputTokens=128,structured=true)
                        val obj=requireNotNull(AgentPlanCodec.objectFrom(raw))
                        assertEquals(amount,obj.get("amount").asLong)
                        assertEquals("Expense",obj.get("type").asString)
                        assertEquals("GoPay",obj.get("source").asString)
                    } catch(e:Throwable){error=e.message?:e.javaClass.simpleName;failures+=error}
                    finally {
                        AiTaskService.finish(context,lease)
                        val memory=android.os.Debug.MemoryInfo();android.os.Debug.getMemoryInfo(memory)
                        rows+=mapOf("backend" to backend,"inputAmount" to amount,"visibleOutput" to raw.take(512),"error" to error,"elapsedMs" to android.os.SystemClock.elapsedRealtime()-start,"pssKbAfter" to memory.totalPss,"timings" to ai.requestTimings())
                    }
                }
            } finally {
                ai.release();prefs.edit().putString("aiBackend",previous).commit()
                File(context.getExternalFilesDir(null),"qa-onepatch-runtime-$backend.json").writeText(Gson().toJson(rows))
            }
        }
        assertTrue(failures.joinToString("; "),failures.isEmpty())
    }
}
