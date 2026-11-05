package com.ledgerai.personal

import android.os.SystemClock
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.google.gson.Gson
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate
import java.time.YearMonth

/** Always run in .benchmark package: synthetic financial state only. */
class V0305MobileTest {
    private val instrumentation=InstrumentationRegistry.getInstrumentation()
    private val context=instrumentation.targetContext
    private val day=LocalDate.of(2026,10,7)
    private val accounts=listOf(Account(id="bank",name="BCA"),Account(id="wallet",name="GoPay",type="E-wallet"),Account(id="credit",name="GoPayLater",type="Credit"))
    private val snapshot=FinancialSnapshot(accounts,emptyList(),emptyList(),emptyList(),emptyList(),emptyList(),day)
    private val categories=Taxonomy.defaults.map {Category(it,if(it in Taxonomy.income)"Income"else"Expense")}
    private fun isolated(){assertEquals("com.ledgerai.personal.benchmark",context.packageName)}
    private fun verify(pack:AiModelPack) {
        val file=File(context.getExternalFilesDir(null),"models/${pack.filename}");println("ARQ_MODEL_FILE ${file.absolutePath} exists=${file.exists()} readable=${file.canRead()} files=${file.parentFile?.list()?.toList()}");assertEquals(pack.size,file.length())
        val digest=MessageDigest.getInstance("SHA-256");file.inputStream().buffered().use {val b=ByteArray(1024*1024);while(true){val n=it.read(b);if(n<0)break;digest.update(b,0,n)}}
        assertEquals(pack.hash,digest.digest().joinToString(""){"%02x".format(it)})
        context.getSharedPreferences("ai_pack",0).edit().putString("verified-${pack.id}",pack.hash).commit()
    }
    @Test fun fastCaptureDoesNotLoadModel()=runBlocking {
        isolated();val ai=LocalAi(context);val start=SystemClock.elapsedRealtime()
        repeat(100){i->val p=AgentOrchestrator.chat(ai,snapshot,YearMonth.from(day),"Transactions","beli makan Warung${('A'.code+i%26).toChar()} ${10000+i*337} pake gopay",categories,emptyList(),AgentConversation());assertEquals("transaction",p.action);assertEquals((10000+i*337)*100L,Money.parse(p.amount));assertTrue(ai.requestTimings().isEmpty())}
        println("ARQ0305_FAST_100_MS=${SystemClock.elapsedRealtime()-start}")
    }
    @Test fun requestSurvivesScreenOffAndReleasesService() {
        isolated();ActivityScenario.launch(MainActivity::class.java).use {scenario->
            lateinit var vm:LedgerViewModel
            scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java];vm.aiChatActive.value=true;vm.launchAiRequest {delay(6000);vm.aiChat.value=listOf(AiChatMessage("arq.","Selesai saat layar mati"))}}
            Thread.sleep(1200);assertTrue(AiTaskService.active())
            val originalInteractive=(context.getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager).isInteractive
            try {
                instrumentation.uiAutomation.executeShellCommand("input keyevent 223").close()
                val end=SystemClock.elapsedRealtime()+15000
                while(vm.aiWorking.value&&SystemClock.elapsedRealtime()<end)Thread.sleep(100)
                assertFalse(vm.aiWorking.value);assertEquals("Selesai saat layar mati",vm.aiChat.value.last().text)
                assertFalse(AiTaskService.active());assertEquals(vm.aiChat.value,AiChatJournal.read(context))
                val bytes=File(context.noBackupFilesDir,"ai-chat.bin").readBytes();assertFalse(String(bytes).contains("Selesai saat layar mati"))
                println("ARQ0305_SCREEN_OFF_PASS")
            } finally {if(originalInteractive)instrumentation.uiAutomation.executeShellCommand("input keyevent 224").close()}
        }
    }
    @Test fun qualityGpuActualThinkingAndDraft()=runBlocking {
        isolated();verify(AiModels.quality)
        val prefs=context.getSharedPreferences("settings",0);prefs.edit().putString("aiModel","quality").putString("aiBackend","GPU").putInt("aiTokens",8192).putBoolean("aiThinking",true).putString("aiReasoningProfile","BALANCED").commit()
        val ai=LocalAi(context);val before=AiBenchmark.thermal(context);assertTrue("Phone too warm for inference",before<2)
        try {
            val start=SystemClock.elapsedRealtime()
            val raw=ai.infer("Return ONLY JSON with keys amount (integer rupiah), months, rate (monthly percent), cashbackStatus. Understand Indonesian abbreviations. A cashback that has not arrived is pending.","beli McD 90rb pake GoPayLater cicil 3bln bunga bulanan 2%, cashback 45% blm masuk",thinking=true,chatOptions=true)
            val result=requireNotNull(AgentPlanCodec.objectFrom(raw))
            assertEquals(90000L,result.get("amount").asLong);assertEquals(3,result.get("months").asInt);assertEquals(2.0,result.get("rate").asDouble,.01);assertEquals("pending",result.get("cashbackStatus").asString.lowercase())
            println("ARQ0305_QUALITY ${Gson().toJson(mapOf("elapsedMs" to SystemClock.elapsedRealtime()-start,"timings" to ai.requestTimings(),"thermalBefore" to before,"thermalAfter" to AiBenchmark.thermal(context)))}")
            File(context.getExternalFilesDir(null),"quality-result.json").writeText(Gson().toJson(ai.requestTimings()))
        } finally {ai.release()}
    }
    @Test fun benchmarkInstalledPacks()=runBlocking {
        isolated();AiModels.all.filter {File(context.getExternalFilesDir(null),"models/${it.filename}").isFile}.forEach(::verify)
        val report=AiBenchmark.run(context,LocalAi(context),packs=listOf(AiModels.light,AiModels.medium),backends=listOf("GPU")){println("ARQ0305_BENCH_PROGRESS $it")}
        File(context.getExternalFilesDir(null),"benchmark-result.json").writeText(Gson().toJson(report));println("ARQ0305_BENCH ${Gson().toJson(report)}")
        assertTrue("No model/backend passed two correctness checks",report.recommendedModel.isNotBlank())
    }
    @Test fun qualityBenchmarkGpu()=runBlocking {
        isolated();verify(AiModels.quality)
        val report=AiBenchmark.run(context,LocalAi(context),packs=listOf(AiModels.quality),backends=listOf("GPU")){println("ARQ0305_BENCH_PROGRESS $it")}
        File(context.getExternalFilesDir(null),"quality-benchmark-result.json").writeText(Gson().toJson(report));println("ARQ0305_QUALITY_BENCH ${Gson().toJson(report)}")
        assertTrue(report.samples.isNotEmpty())
        if(report.recommendedModel.isNotBlank())assertTrue(report.samples.all {it.passed})
    }
    @Test fun qualityAgentUsesSkillsAndContext()=runBlocking {
        isolated();verify(AiModels.quality)
        val prefs=context.getSharedPreferences("settings",0)
        prefs.edit().putString("aiModel","quality").putString("aiBackend","GPU").putInt("aiTokens",8192).putBoolean("aiThinking",true).putString("aiReasoningProfile","BALANCED").commit()
        val ai=LocalAi(context);val memory=AgentConversation()
        try {
            val draft=AgentOrchestrator.chat(ai,snapshot,YearMonth.from(day),"Transactions","beli makan McD 90rb pake GoPayLater cicil 3bln bunga bulanan 2%, cashback 45% blm masuk",categories,emptyList(),memory,options=AiModelOptions.read(prefs))
            println("ARQ0305_AGENT_DRAFT ${Gson().toJson(draft)} tools=${ai.lastToolNames} timings=${Gson().toJson(ai.requestTimings())}")
            assertEquals("transaction",draft.action);assertEquals("Expense",draft.type);assertEquals("McD",draft.merchant);assertEquals("Food & Dining",draft.category);assertEquals("credit",draft.account);assertEquals(9000000L,Money.parse(draft.amount));assertEquals(3,draft.months);assertEquals("2",draft.rate);assertEquals("45",draft.cashbackPercent)
            assertTrue("No production skill call",ai.lastToolNames.contains("prepare_transaction"))
            println("ARQ0305_AGENT_CREATE ${Gson().toJson(ai.requestTimings())}")
            val corrected=AgentOrchestrator.chat(ai,snapshot,YearMonth.from(day),"Transactions","eh salah, yang tadi cicilnya 4 bulan aja",categories,emptyList(),memory,pending=draft,options=AiModelOptions.read(prefs))
            assertEquals("transaction",corrected.action);assertEquals(4,corrected.months);assertEquals(9000000L,Money.parse(corrected.amount));assertEquals("credit",corrected.account)
            println("ARQ0305_AGENT_CONTEXT ${Gson().toJson(ai.requestTimings())}")
        } finally {ai.release()}
    }
}
