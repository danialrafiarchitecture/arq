package com.ledgerai.personal

import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.security.MessageDigest
import com.google.gson.Gson
import androidx.test.core.app.ActivityScenario

/** Synthetic snapshot, separate package, no access to the user's ledger. */
class V0307DeviceAgentTest {
    @Test fun realModelTransferFollowupAndEvidence()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        val pack=AiModels.quality
        val file=File(context.getExternalFilesDir(null),"models/"+pack.filename)
        assertEquals(pack.size,file.length())
        val digest=MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use {stream->val buffer=ByteArray(1024*1024);while(true){val n=stream.read(buffer);if(n<0)break;digest.update(buffer,0,n)}}
        assertEquals(pack.hash,digest.digest().joinToString(""){"%02x".format(it)})
        context.getSharedPreferences("ai_pack",0).edit().putString("verified-quality",pack.hash).commit()
        val prefs=context.getSharedPreferences("settings",0)
        prefs.edit().putString("aiModel","quality").putString("aiBackend","GPU").putInt("aiTokens",8192).putBoolean("aiThinking",true).putString("aiReasoningProfile","BALANCED").commit()
        val ai=LocalAi(context);val memory=AgentConversation()
        val scenario=ActivityScenario.launch(MainActivity::class.java)
        val day=LocalDate.of(2026,11,2)
        val accounts=listOf(Account(id="bca",name="BCA"),Account(id="wallet",name="ShopeePay",type="E-wallet"))
        val categories=Taxonomy.defaults.map {Category(it,if(it in Taxonomy.income)"Income"else"Expense")}
        val s=FinancialSnapshot(accounts,listOf(Entry(type="Expense",amount=3500000,account="bca",merchant="Lunch",category="Food & Dining",date=day.toString())),
            listOf(Bill(name="Internet",amount=20000000,account="bca",due=day.plusDays(2).toString())),emptyList(),emptyList(),emptyList(),day)
        val results=mutableListOf<Map<String,Any>>()
        suspend fun ask(q:String,p:AiProposal?=null):AiProposal {
            check(AiBenchmark.thermal(context)<2){"QA paused: device thermal level elevated"}
            val start=android.os.SystemClock.elapsedRealtime()
            val lease=AiTaskService.begin(context){ai.cancel()}
            val reply=try {withTimeout(100000){AgentOrchestrator.chat(ai,s,YearMonth.from(day),"Transactions",q,categories,emptyList(),memory,pending=p,options=AiModelOptions.read(prefs))}} finally {AiTaskService.finish(context,lease)}
            results+=mapOf("request" to q,"result" to reply,"elapsedMs" to android.os.SystemClock.elapsedRealtime()-start,"timings" to ai.requestTimings(),"tools" to ai.lastToolNames)
            println("ARQ0307_RESULT "+Gson().toJson(results.last()))
            assertTrue("Every request must invoke the model",ai.requestTimings().isNotEmpty())
            return reply
        }
        try {
            val transfer=ask("Transfer dari BCA ke ShopeePay sebesar 100.000.")
            assertEquals("transaction",transfer.action);assertEquals("Transfer",transfer.type)
            assertEquals(10000000L,Money.parse(transfer.amount));assertEquals("wallet",transfer.destination)
            val corrected=ask("ubah jadi 125rb",transfer)
            assertEquals(transfer.requestId,corrected.requestId);assertEquals(12500000L,Money.parse(corrected.amount));assertEquals("wallet",corrected.destination)
            memory.clear()
            val weekly=ask("Pengeluaranku minggu ini gimana?")
            assertFalse("Must not invent zero spending",weekly.reply.contains("tidak ada transaksi",true))
            assertTrue(weekly.reply.contains("35.000")||weekly.reply.contains("Food",true)||weekly.reply.contains("Lunch",true))
            memory.clear()
            val novel=ask("Barusan sarapan di Kedai Lembayung 38.750 pakai BCA, catetin ya.")
            assertEquals("transaction",novel.action);assertEquals(3875000L,Money.parse(novel.amount));assertTrue(novel.merchant.contains("Lembayung",true))
            memory.clear()
            val negated=ask("Jangan catat apa pun. Aku cuma tanya cara melihat tagihan.")
            assertNotEquals("transaction",negated.action)
            memory.clear()
            val multi=ask("Tadi bayar sarapan di Dapur Awan pakai BCA 48rb ditambah ongkir 7rb, cashback 5% belum masuk.")
            assertEquals("transaction",multi.action)
            assertEquals("bca",multi.account)
            assertEquals("5",multi.cashbackPercent)
            assertEquals("Purchase total includes delivery",5500000L,Money.parse(multi.amount))
            assertEquals(0L,Money.parse(multi.fee))
        } finally {
            ai.release()
            scenario.close()
            File(context.getExternalFilesDir(null),"qa-v0307-results.json").writeText(Gson().toJson(results))
        }
    }
}

