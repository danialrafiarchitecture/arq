package com.ledgerai.personal

import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.google.gson.Gson
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import kotlin.random.Random

/** Actual production-model evaluation, intentionally separate from executor/fixture unit tests.
 * Run ONLY after device-stage consent. Never downloads a model or writes financial records.
 * arq_eval_seed varies amounts, unfamiliar names and wording; arq_eval_group runs one cool batch.
 */
class OnePatchAgentEvaluationTest {
    @Test fun variedConversationsUseProductionOrchestration():Unit=runBlocking {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val context=instrumentation.targetContext
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        val args=InstrumentationRegistry.getArguments()
        val seed=args.getString("arq_eval_seed")?.toIntOrNull()?:1
        val group=args.getString("arq_eval_group")?:"capture"
        require(group in setOf("capture","transfer","bills","credit","queries","conversation"))
        val random=Random(seed)
        val prefs=context.getSharedPreferences("settings",0)
        val original=prefs.all
        val ai=LocalAi(context)
        check(ai.installed()){ "Import and verify the selected model before this explicit device evaluation" }
        val day=LocalDate.of(2026,11,6)
        val accounts=listOf(Account(id="bank",name="BCA"),Account(id="wallet",name="GoPay",type="E-wallet"),Account(id="credit",name="GoPay Later",type="Credit"),Account(id="reserve",name="Dana Impian",type="Savings"))
        val categories=Taxonomy.defaults.map {Category(it,if(it in Taxonomy.income)"Income"else"Expense")}
        val s=FinancialSnapshot(accounts,listOf(
            Entry(id="meal",account="wallet",amount=3200000,merchant="Synthetic lunch",category="Food & Dining",date=day.toString()),
            Entry(id="internet-entry",account="bank",amount=24900000,merchant="Synthetic internet",category="Home & Utilities",date=day.minusDays(1).toString())),
            listOf(Bill(id="health",name="Proteksi Sehat",amount=15150000,account="wallet",due=day.plusDays(2).toString(),recurrence="Once"),Bill(id="music",name="Nada Premium",amount=3500000,account="bank",due=day.plusDays(4).toString(),recurrence="Once")),emptyList(),emptyList(),emptyList(),day)
        val results=mutableListOf<Map<String,Any?>>()
        val errors=mutableListOf<String>()
        val memory=AgentConversation()
        suspend fun ask(id:String,text:String,pending:AiProposal?=null,verify:(AiProposal)->Unit):AiProposal? {
            // Stop rather than heat-stressing a device or treating a thermal cancellation as accuracy.
            check(AiBenchmark.thermal(context)<2){"Evaluation paused: let the device cool before the next group"}
            val start=android.os.SystemClock.elapsedRealtime()
            val lease=AiTaskService.begin(context){ai.cancel()}
            var proposal:AiProposal?=null
            var failure:String?=null
            try {
                val result=withTimeout(100000){AgentOrchestrator.chat(ai,s,YearMonth.from(day),"Transactions",text,categories,emptyList(),memory,pending=pending,options=AiModelOptions.read(prefs))}
                proposal=result;verify(result)
            } catch(e:kotlinx.coroutines.CancellationException){throw e}
            catch(e:Throwable){failure=e.message?:e.javaClass.simpleName;errors+="$id: $failure"}
            finally {
                AiTaskService.finish(context,lease)
                results+=mapOf("id" to id,"seed" to seed,"group" to group,"input" to text,"proposal" to proposal,"failure" to failure,"elapsedMs" to (android.os.SystemClock.elapsedRealtime()-start),"timings" to ai.requestTimings(),"tools" to ai.lastToolNames,"model" to ai.model.id)
            }
            return proposal
        }
        fun money(p:AiProposal,type:String,value:Long,source:String) {assertEquals("transaction",p.action);assertEquals(type,p.type);assertEquals(value,Money.parse(p.amount));assertEquals(source,p.account)}
        val scenario=ActivityScenario.launch(MainActivity::class.java)
        try {
            val amount=(random.nextInt(20,70)*1000+750).toLong()
            val shop=listOf("Kedai Langit Pagi","Dapur Ranting Senja","Warung Awan Kecil")[random.nextInt(3)]
            when(group) {
                "capture"->{
                    val q=listOf("Barusan sarapan di $shop habis $amount rupiah lewat GoPay, catetin dong.","$amount rupiah kepake buat makan siang di $shop, dompetnya GoPay ya.","Lunch at $shop cost IDR $amount, paid with GoPay. Please log it.")[random.nextInt(3)]
                    val draft=ask("novel-expense",q){money(it,"Expense",amount*100,"wallet");assertEquals("Food & Dining",it.category)}
                    if(draft!=null)ask("context-correction","eh salah, nominalnya ${amount+1500} dan pakainya BCA, merchant tetep",draft){money(it,"Expense",(amount+1500)*100,"bank");assertEquals(draft.requestId,it.requestId);assertEquals(draft.merchant,it.merchant)}
                    memory.clear()
                    ask("income-novel","Ada honor proyek ilustrasi ${amount*10} masuk BCA tadi, tolong masukin."){money(it,"Income",amount*1000,"bank")}
                }
                "transfer"->{
                    val draft=ask("topup-fee","Dompet GoPay kuisi $amount dari BCA, adminnya 1500 terpisah ya."){money(it,"Transfer",amount*100,"bank");assertEquals("wallet",it.destination);assertEquals(150000L,Money.parse(it.fee))}
                    if(draft!=null)ask("fee-only-followup","adminnya ternyata 500 aja, nilai kirimnya tetep",draft){money(it,"Transfer",amount*100,"bank");assertEquals("wallet",it.destination);assertEquals(50000L,Money.parse(it.fee));assertEquals(draft.requestId,it.requestId)}
                    memory.clear()
                    ask("savings-transfer","Sisihkan $amount dari BCA ke rekening Dana Impian."){assertEquals("transaction",it.action);assertTrue(it.type in SavingsTransfers.movementTypes);assertEquals("reserve",it.destination);assertEquals(amount*100,Money.parse(it.amount))}
                }
                "bills"->{
                    ask("settle-existing","Proteksi Sehat udah kubayar tadi lewat BCA, tandain ya."){assertEquals("bill_settle",it.action);assertEquals("health",it.targetId);assertEquals(15150000L,Money.parse(it.amount));assertEquals("bank",it.account)}
                    memory.clear()
                    ask("recurring-day","Ingetin tagihan Ruang Awan $amount tiap tanggal 10, bayarnya GoPay."){assertEquals("bill_new",it.action);assertEquals("Monthly",it.type);assertEquals(10,it.recurrenceDay);assertEquals("2026-11-10",it.date);assertEquals(amount*100,Money.parse(it.amount))}
                    memory.clear()
                    ask("bill-edit","Ubah nominal Proteksi Sehat jadi $amount mulai 2026-11-08."){assertEquals("bill_edit",it.action);assertEquals("health",it.targetId);assertEquals(amount*100,Money.parse(it.amount))}
                }
                "credit"->{
                    ask("financed-reward","Beli makan di $shop $amount pakai GoPay Later, cicil 3 bulan bunga flat bulanan 2%, cashback 5% masih nunggu."){money(it,"Expense",amount*100,"credit");assertEquals(3,it.months);assertEquals("2",it.rate);assertEquals("Monthly flat",it.interestMethod);assertEquals("5",it.cashbackPercent)}
                    memory.clear()
                    ask("purchase-charges","Makan di $shop $amount plus ongkir 7000 pakai GoPay, cashback 5% belum cair."){money(it,"Expense",(amount+7000)*100,"wallet");assertEquals(0L,Money.parse(it.fee));assertEquals("5",it.cashbackPercent)}
                }
                "queries"->{
                    ask("nearest-bill","Yang harus kubayar paling dekat apa ya?"){assertEquals("answer",it.action);assertTrue(it.reply.contains("Proteksi Sehat",true));assertFalse(it.reply.contains("Nada Premium")&&!it.reply.contains("Proteksi"))}
                    ask("due-followup","jatuh temponya tanggal berapa?"){assertEquals("answer",it.action);assertTrue(it.reply.contains("2026-11-08")||Regex("8 (?:November|November)",RegexOption.IGNORE_CASE).containsMatchIn(it.reply))}
                    memory.clear()
                    ask("weekly-multiaccount","Pengeluaranku minggu ini kebanyakan buat apa?"){assertEquals("answer",it.action);assertTrue("Must read weekly facts",ai.lastToolNames.contains("read_ledger"));assertFalse(it.reply.contains("hanya pakai BCA",true))}
                }
                "conversation"->{
                    ask("navigate-transfer","Buka form buat mindahin uang dong."){assertEquals("navigate",it.action);assertEquals("Transactions",it.targetId);assertEquals("Transfer",it.type)}
                    memory.clear()
                    ask("no-write","Jangan catat apa pun; aku baru mempertimbangkan beli makan, belum jadi."){assertNotEquals("transaction",it.action);assertTrue(ai.lastToolNames.none {name->name=="prepare_transaction"})}
                    memory.clear()
                    ask("general-percentage","Jelaskan bunga 2% pakai contoh 100000 rupiah. Ini pertanyaan konsep, bukan tentang dataku."){assertEquals("answer",it.action);assertFalse("Concept must not query unrelated finances",ai.lastToolNames.contains("read_ledger"));assertTrue(it.reply.isNotBlank())}
                    ask("english-followup","Explain the difference from compound interest in English."){assertEquals("answer",it.action);assertTrue(it.reply.contains("interest",true));assertFalse(it.reply.contains("pengeluaran",true))}
                }
            }
        } finally {
            ai.release();scenario.close()
            File(context.getExternalFilesDir(null),"qa-onepatch-$group-$seed.json").writeText(Gson().toJson(results))
            // No financial data or model file is removed here. The host cleans exact QA artifacts.
            prefs.edit().clear().also {editor->original.forEach {(key,value)->when(value){is String->editor.putString(key,value);is Boolean->editor.putBoolean(key,value);is Int->editor.putInt(key,value);is Long->editor.putLong(key,value);is Float->editor.putFloat(key,value);is Set<*>->editor.putStringSet(key,value.filterIsInstance<String>().toSet())}}}.commit()
        }
        assertTrue(errors.joinToString("\n"),errors.isEmpty())
    }
}
