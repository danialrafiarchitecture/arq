package com.ledgerai.personal

import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import com.google.gson.Gson

class V0307NarrativeTest {
    @Test fun actualMenuInsights()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        context.getSharedPreferences("settings",0).edit().putBoolean("aiAutomaticInsights",false).putString("aiBackend","GPU").putString("language","id").commit()
        ActivityScenario.launch(MainActivity::class.java).use {scenario->
            lateinit var vm:LedgerViewModel
            scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
            val end=android.os.SystemClock.elapsedRealtime()+20000
            while(!vm.ready.value&&android.os.SystemClock.elapsedRealtime()<end)delay(100)
            assertTrue(vm.ready.value)
            val day=LocalDate.of(2026,11,2)
            val a=Account(id="bca",name="BCA",opening=100000000)
            val entries=listOf(
                Entry(type="Income",amount=600000000,account=a.id,merchant="Salary",category="Salary",date=day.toString()),
                Entry(amount=3000000,account=a.id,merchant="Kedai Pelangi",category="Food & Dining",date=day.toString()),
                Entry(amount=2500000,account=a.id,merchant="Kedai Pelangi",category="Food & Dining",date=day.minusDays(1).toString()))
            val s=FinancialSnapshot(listOf(a),entries,listOf(Bill(name="Internet",amount=20000000,account=a.id,due=day.plusDays(2).toString())),emptyList(),emptyList(),emptyList(),day)
            val results=mutableListOf<Map<String,Any>>()
            try {
                for(page in listOf("Income","Transactions","Bills")) {
                    assertTrue("Device must remain cool",AiBenchmark.thermal(context)<2)
                    val start=android.os.SystemClock.elapsedRealtime()
                    val lease=AiTaskService.begin(context){vm.ai.cancel()}
                    val result=try {withTimeout(90000){
                        try {OverviewNarrative.generate(vm,s,page,YearMonth.from(day))}
                        catch(e:IllegalArgumentException) {
                            if(e.message?.startsWith("Too few observations")==true)OverviewNarrative.fallback(s,page,YearMonth.from(day)) else throw e
                        }
                    }}finally{AiTaskService.finish(context,lease)}
                    results+=mapOf("page" to page,"text" to result,"elapsedMs" to android.os.SystemClock.elapsedRealtime()-start)
                    println("ARQ0307_INSIGHT "+Gson().toJson(results.last()))
                    assertTrue(result.isNotBlank())
                }
                assertEquals(3,results.map {it["text"]}.distinct().size)
            } finally {
                File(context.getExternalFilesDir(null),"qa-v0307-insights.json").writeText(Gson().toJson(results))
                vm.ai.release()
            }
        }
    }
}
