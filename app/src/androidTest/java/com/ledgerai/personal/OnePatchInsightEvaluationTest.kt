package com.ledgerai.personal

import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.google.gson.Gson
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

/** Explicit foreground model evaluation; automatic insight generation stays off during QA. */
class OnePatchInsightEvaluationTest {
    @Test fun menuInsightsAreGeneratedGroundedAndDifferent():Unit=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        val previousLanguage=UiCopy.language
        val args=InstrumentationRegistry.getArguments()
        val prefs=context.getSharedPreferences("settings",0)
        val previousBackend=prefs.getString("aiBackend","GPU")
        args.getString("arq_insight_backend")?.let {require(it in setOf("GPU","CPU"));prefs.edit().putString("aiBackend",it).commit()}
        val language=args.getString("arq_insight_language")?:"id"
        require(language in setOf("id","en"))
        val batch=args.getString("arq_insight_batch")?.toIntOrNull()?:0
        val pages=when(batch){0->listOf("Transactions","Monthly Budgets","Income");1->listOf("Bills","Goals","Loans");else->listOf("Accounts","Overview","Spending")}
        val day=LocalDate.of(2026,11,6);val month=YearMonth.from(day)
        val bank=Account(id="bank",name="BCA",opening=100000000)
        val plan=InstallmentPlan(id="plan",name="Laptop Ilustrasi",sourceAccount=bank.id,principal=30000000,months=3,firstDue=day.plusDays(3).toString())
        val snapshot=FinancialSnapshot(listOf(bank),listOf(
            Entry(id="salary",type="Income",account=bank.id,amount=600000000,merchant="Studio Embun",category="Salary",date=day.toString()),
            Entry(id="meal",account=bank.id,amount=8000000,merchant="Dapur Ranting",category="Food & Dining",date=day.toString()),
            Entry(id="rent",account=bank.id,amount=70000000,merchant="Sewa Rumah",category="Home & Utilities",date=day.minusDays(1).toString())),
            listOf(Bill(id="bill",name="Proteksi Sehat",amount=15000000,account=bank.id,due=day.plusDays(2).toString()),Bill(id="part",name=plan.name,amount=10000000,account=bank.id,due=plan.firstDue,installmentId=plan.id,principalAmount=10000000)),
            listOf(Budget(category="Food & Dining",amount=5000000,month=month.toString())),listOf(Goal(name="Dana Darurat",saved=100000000,target=500000000,due=day.plusMonths(2).toString())),listOf(plan),day)
        val results=mutableListOf<Map<String,Any?>>()
        val errors=mutableListOf<String>()
        lateinit var vm:LedgerViewModel
        ActivityScenario.launch(MainActivity::class.java).use {scenario->
            scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java];UiCopy.set(it,language)}
            withTimeout(15000){while(!vm.ready.value)delay(25)}
            try {
                pages.forEach {page->
                    check(AiBenchmark.thermal(context)<2){"Insight evaluation paused: allow device to cool"}
                    val start=android.os.SystemClock.elapsedRealtime()
                    vm.ai.beginRequestTiming()
                    var text:String?=null;var failure:String?=null
                    val lease=AiTaskService.begin(context){vm.ai.cancel()}
                    try {
                        text=withTimeout(45000){OverviewNarrative.generate(vm,snapshot,page,month)}
                        assertTrue(text!!.isNotBlank());assertFalse(text!!.contains("category_name"))
                        assertFalse("Generated insight must not repeat the record counter",text!!.startsWith("Aktivitas periode"))
                    } catch(e:CancellationException){failure="Cancelled: "+e.message;throw e}
                    catch(e:Throwable){failure=e.message?:e.javaClass.simpleName;errors+="$page: $failure"}
                    finally {
                        AiTaskService.finish(context,lease)
                        results+=mapOf("page" to page,"language" to language,"text" to text,"failure" to failure,"failedVisibleOutput" to vm.ai.lastAnswer.take(1200).takeIf {failure!=null},"elapsedMs" to android.os.SystemClock.elapsedRealtime()-start,"timings" to vm.ai.requestTimings())
                    }
                }
                val generated=results.mapNotNull {it["text"] as? String}
                assertEquals("Menu insights must not be identical",generated.size,generated.distinct().size)
            } finally {
                vm.ai.release();UiCopy.set(context,previousLanguage);prefs.edit().putString("aiBackend",previousBackend).commit()
                File(context.getExternalFilesDir(null),"qa-onepatch-insights-$language-$batch.json").writeText(Gson().toJson(results))
            }
        }
        assertTrue(errors.joinToString("\n"),errors.isEmpty())
    }
}
