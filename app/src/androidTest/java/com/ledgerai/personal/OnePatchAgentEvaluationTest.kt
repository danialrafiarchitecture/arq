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
        val varied=args.getString("arq_eval_variants")=="true"
        val selectedCases=args.getString("arq_eval_cases")?.split(',')?.filter(String::isNotBlank)?.toSet()
        fun phrasing(original:String,alternative:String)=if(varied)alternative else original
        require(group in setOf("capture","transfer","bills","credit","queries","conversation","edits"))
        val random=Random(seed)
        val prefs=context.getSharedPreferences("settings",0)
        val original=prefs.all
        val ai=LocalAi(context)
        check(ai.installed()){ "Import and verify the selected model before this explicit device evaluation" }
        fun fixtureId(key:String)=java.util.UUID.nameUUIDFromBytes(("onepatch-qa-"+key).toByteArray()).toString()
        val day=LocalDate.of(2026,11,6)
        val accounts=listOf(Account(id=fixtureId("bank"),name="BCA"),Account(id=fixtureId("wallet"),name="GoPay",type="E-wallet"),Account(id=fixtureId("credit"),name="GoPay Later",type="Credit"),Account(id=fixtureId("reserve"),name="Dana Impian",type="Savings"))
        val categories=Taxonomy.defaults.map {Category(it,if(it in Taxonomy.income)"Income"else"Expense")}
        val baseSnapshot=FinancialSnapshot(accounts,listOf(
            Entry(id=fixtureId("meal"),account=fixtureId("wallet"),amount=3200000,merchant="Synthetic lunch",category="Food & Dining",date=day.toString()),
            Entry(id=fixtureId("internet-entry"),account=fixtureId("bank"),amount=24900000,merchant="Synthetic internet",category="Home & Utilities",date=day.minusDays(1).toString())),
            listOf(Bill(id=fixtureId("health"),name="Proteksi Sehat",amount=15150000,account=fixtureId("wallet"),due=day.plusDays(2).toString(),recurrence="Once"),Bill(id=fixtureId("music"),name="Nada Premium",amount=3500000,account=fixtureId("bank"),due=day.plusDays(4).toString(),recurrence="Once")),emptyList(),emptyList(),emptyList(),day)
        val plan=InstallmentPlan(id=fixtureId("review-plan"),name="Kamera Senja",sourceAccount=fixtureId("bank"),principal=30000000,months=3,firstDue=day.plusDays(10).toString())
        val s=if(group=="edits")baseSnapshot.copy(plans=listOf(plan),bills=baseSnapshot.bills+(0..2).map {i->Bill(id=fixtureId("review-part-$i"),name=plan.name,account=plan.sourceAccount,amount=10000000,principalAmount=10000000,installmentId=plan.id,due=java.time.LocalDate.parse(plan.firstDue).plusMonths(i.toLong()).toString())})else baseSnapshot
        val results=mutableListOf<Map<String,Any?>>()
        val errors=mutableListOf<String>()
        val memory=AgentConversation()
        suspend fun ask(id:String,text:String,pending:AiProposal?=null,verify:(AiProposal)->Unit):AiProposal? {
            if(selectedCases!=null&&id !in selectedCases)return null
            // Stop rather than heat-stressing a device or treating a thermal cancellation as accuracy.
            check(AiThermalPolicy.allowsUserTask(AiBenchmark.thermal(context))){"Evaluation paused: let the device cool before the next group"}
            val start=android.os.SystemClock.elapsedRealtime()
            val lease=AiTaskService.begin(context){ai.cancel()}
            var proposal:AiProposal?=null
            var failure:String?=null
            try {
                val result=withTimeout(100000){AgentOrchestrator.chat(ai,s,YearMonth.from(day),"Transactions",text,categories,emptyList(),memory,pending=pending,options=AiModelOptions.read(prefs))}
                proposal=result;verify(result)
            } catch(e:kotlinx.coroutines.CancellationException){failure="Cancelled: "+e.message;throw e}
            catch(e:Throwable){failure=e.message?:e.javaClass.simpleName;errors+="$id: $failure"}
            finally {
                AiTaskService.finish(context,lease)
                results+=mapOf("id" to id,"seed" to seed,"group" to group,"input" to text,"proposal" to proposal,"failure" to failure,"failedResponseText" to ai.lastAnswer.take(1200).takeIf {failure!=null},"elapsedMs" to (android.os.SystemClock.elapsedRealtime()-start),"timings" to ai.requestTimings(),"tools" to ai.lastToolNames,"toolAttempts" to ai.lastToolAttempts,"model" to ai.model.id)
                File(context.getExternalFilesDir(null),"qa-onepatch-$group-$seed.json").writeText(Gson().toJson(results))
                println("ARQ_EVAL $id ${android.os.SystemClock.elapsedRealtime()-start}ms ${if(failure==null)"PASS"else"FAIL"}")
            }
            return proposal.takeIf {failure==null}
        }
        fun money(p:AiProposal,type:String,value:Long,source:String) {assertEquals("transaction",p.action);assertEquals(type,p.type);assertEquals(value,Money.parse(p.amount));assertEquals(fixtureId(source),p.account)}
        val scenario=ActivityScenario.launch(MainActivity::class.java)
        try {
            val amount=(random.nextInt(20,70)*1000+750).toLong()
            val shop=listOf("Kedai Langit Pagi","Dapur Ranting Senja","Warung Awan Kecil")[random.nextInt(3)]+if(varied)" "+String(CharArray(4){('A'..'Z').random(random)})else""
            when(group) {
                "edits"->{
                    val draft=ask("novel-merchant","Tadi makan di $shop, habis $amount rupiah pakai GoPay."){money(it,"Expense",amount*100,"wallet");assertEquals(shop,it.merchant)}
                    val correctedName="Dapur Kelana "+String(CharArray(4){('A'..'Z').random(random)})
                    if(draft!=null)ask("merchant-only-correction","Ralat nama tempatnya $correctedName ya. Nominal dan rekeningnya tetap.",draft){money(it,"Expense",amount*100,"wallet");assertEquals(correctedName,it.merchant);assertEquals(draft.requestId,it.requestId);assertEquals(draft.category,it.category)}
                    memory.clear()
                    val bill=ask("future-price","Harga tagihan Proteksi Sehat ubah jadi $amount rupiah mulai 2026-12-01, jatuh temponya tetap."){assertEquals("bill_edit",it.action);assertEquals(fixtureId("health"),it.targetId);assertEquals(amount*100,Money.parse(it.amount));assertEquals("2026-12-01",it.effectiveFrom);assertFalse(it.changedFields.orEmpty().contains("date"));assertTrue(it.category.isBlank())}
                    if(bill!=null)ask("bill-account-followup","Eh bayar lewat BCA aja. Harga dan mulai berlakunya tetap yang tadi.",bill){assertEquals("bill_edit",it.action);assertEquals(bill.targetId,it.targetId);assertEquals(fixtureId("bank"),it.account);assertEquals(bill.amount,it.amount);assertEquals(bill.effectiveFrom,it.effectiveFrom);assertEquals(bill.date,it.date);assertFalse(it.changedFields.orEmpty().contains("date"));assertNotEquals(bill.requestId,it.requestId)}
                    memory.clear()
                    val loanText=if(seed==419)"Cicilan Kamera Senja bayarnya pakai GoPay aja; pembayaran berikutnya pindah ke 2026-11-20. Pokok dan bunga tetap."else "Buat cicilan Kamera Senja yang udah ada, dompet pembayarannya GoPay ya. Yang belum dibayar pertama itu geser ke 2026-11-20; nominal jangan diutak-atik."
                    val loan=ask("loan-date-account",loanText){assertEquals("loan_edit",it.action);assertEquals(plan.id,it.targetId);assertEquals(fixtureId("wallet"),it.account);assertEquals("2026-11-20",it.date);assertTrue(PlanReviewBinding.prepare(it,plan,accounts,s.bills).retainAmounts)}
                    if(loan!=null)ask("loan-account-followup","Ralat, rekening pembayarannya tetap BCA. Tanggal dan yang lain jangan diganti.",loan){assertEquals("loan_edit",it.action);assertEquals(plan.id,it.targetId);assertEquals(fixtureId("bank"),it.account);assertEquals(loan.date,it.date);assertNotEquals(loan.requestId,it.requestId);assertTrue(PlanReviewBinding.prepare(it,plan,accounts,s.bills).retainAmounts)}
                }
                "capture"->{
                    val q=listOf("Barusan sarapan di $shop habis $amount rupiah lewat GoPay, catetin dong.","$amount rupiah kepake buat makan siang di $shop, dompetnya GoPay ya.","Lunch at $shop cost IDR $amount, paid with GoPay. Please log it.")[random.nextInt(3)]
                    val draft=ask("novel-expense",q){money(it,"Expense",amount*100,"wallet");assertEquals("Food & Dining",it.category);assertEquals(shop,it.merchant)}
                    if(draft!=null)ask("context-correction","eh salah, nominalnya ${amount+1500} dan pakainya BCA, merchant tetep",draft){money(it,"Expense",(amount+1500)*100,"bank");assertEquals(draft.requestId,it.requestId);assertEquals(draft.merchant,it.merchant);assertEquals(draft.category,it.category);assertEquals(draft.date,it.date);assertEquals(draft.fee,it.fee)}
                    memory.clear()
                    ask("income-novel","Ada honor proyek ilustrasi ${amount*10} masuk BCA tadi, tolong masukin."){money(it,"Income",amount*1000,"bank");assertEquals("Business & Freelance",it.category)}
                }
                "transfer"->{
                    val topup=if(varied)listOf("Tadi kuisi saldo GoPay $amount dari BCA, biaya adminnya 1.500.","GoPay kutop up $amount rupiah, BCA yang kepotong, admin 1500 di luar nominal kirim.","Dari BCA kirimin $amount buat ngisi GoPay, ongkos adminnya 1500 terpisah.").random(random)else"Dompet GoPay kuisi $amount dari BCA, adminnya 1500 terpisah ya."
                    val draft=ask("topup-fee",topup){money(it,"Transfer",amount*100,"bank");assertEquals(fixtureId("wallet"),it.destination);assertEquals(150000L,Money.parse(it.fee))}
                    val correction=if(varied)listOf("Eh adminnya cuma 500, nilai kirimnya tetap seperti tadi.","Ralat ongkos admin jadi 500 aja; nominal transfer dan rekening jangan diganti.","Yang berubah biaya adminnya: 500. Lainnya tetap.").random(random)else"adminnya ternyata 500 aja, nilai kirimnya tetep"
                    if(draft!=null)ask("fee-only-followup",correction,draft){money(it,"Transfer",amount*100,"bank");assertEquals(fixtureId("wallet"),it.destination);assertEquals(50000L,Money.parse(it.fee));assertEquals(draft.requestId,it.requestId)}
                    memory.clear()
                    ask("savings-transfer",phrasing("Sisihkan $amount dari BCA ke rekening Dana Impian.","Pindahin $amount dari BCA ke rekening tabungan Dana Impian, buat nabung.")){assertEquals("transaction",it.action);assertTrue(it.type in SavingsTransfers.movementTypes);assertEquals(fixtureId("reserve"),it.destination);assertEquals(amount*100,Money.parse(it.amount))}
                }
                "bills"->{
                    ask("settle-existing",phrasing("Proteksi Sehat udah kubayar tadi lewat BCA, tandain ya.","Proteksi Sehat barusan lunas, yang kepotong BCA. Masukin pembayarannya.")){assertEquals("bill_settle",it.action);assertEquals(fixtureId("health"),it.targetId);assertEquals(15150000L,Money.parse(it.amount));assertEquals(fixtureId("bank"),it.account)}
                    memory.clear()
                    ask("recurring-day",phrasing("Ingetin tagihan Ruang Awan $amount tiap tanggal 10, bayarnya GoPay.","Tambahin pengingat Ruang Awan, nominal $amount tiap tgl 10 dibayar dari GoPay.")){assertEquals("bill_new",it.action);assertEquals("Ruang Awan",it.merchant);assertEquals(fixtureId("wallet"),it.account);assertEquals("Monthly",it.type);assertEquals(10,it.recurrenceDay);assertEquals("2026-11-10",it.date);assertEquals(amount*100,Money.parse(it.amount))}
                    memory.clear()
                    ask("bill-edit",phrasing("Ubah nominal Proteksi Sehat jadi $amount mulai 2026-11-08.","Ganti harga tagihan Proteksi Sehat ke $amount, berlaku mulai 2026-11-08.")){assertEquals("bill_edit",it.action);assertEquals(fixtureId("health"),it.targetId);assertEquals(amount*100,Money.parse(it.amount))}
                }
                "credit"->{
                    ask("financed-reward",phrasing("Beli makan di $shop $amount pakai GoPay Later, cicil 3 bulan bunga flat bulanan 2%, cashback 5% masih nunggu.","Aku pesen makan di $shop habis $amount, bayarnya GoPay Later. Dicicil 3 bulan dengan bunga flat bulanan 2%; cashback 5% belum diterima.")){money(it,"Expense",amount*100,"credit");assertEquals(3,it.months);assertEquals("2",it.rate);assertEquals("Monthly flat",it.interestMethod);assertEquals("5",it.cashbackPercent)}
                    memory.clear()
                    ask("purchase-charges",phrasing("Makan di $shop $amount plus ongkir 7000 pakai GoPay, cashback 5% belum cair.","Lunch at $shop cost $amount plus delivery fee 7000, paid with GoPay. Cashback 5% is still pending.")){money(it,"Expense",(amount+7000)*100,"wallet");assertEquals(0L,Money.parse(it.fee));assertEquals("5",it.cashbackPercent)}
                }
                "queries"->{
                    ask("nearest-bill",phrasing("Yang harus kubayar paling dekat apa ya?","Tagihan mana yang harus kulunasi duluan?")){assertEquals("answer",it.action);assertTrue(it.reply.contains("Proteksi Sehat",true));assertFalse(it.reply.contains("Nada Premium")&&!it.reply.contains("Proteksi"))}
                    ask("due-followup",phrasing("jatuh temponya tanggal berapa?","Oke, tanggal jatuh temponya kapan?")){assertEquals("answer",it.action);assertTrue(it.reply.contains("2026-11-08")||Regex("8 (?:November|November)",RegexOption.IGNORE_CASE).containsMatchIn(it.reply))}
                    memory.clear()
                    ask("weekly-multiaccount",phrasing("Pengeluaranku minggu ini kebanyakan buat apa?","Selama pekan berjalan ini, pengeluaran paling besar larinya ke mana?")){assertEquals("answer",it.action);assertTrue("Must read weekly facts",ai.lastToolNames.contains("read_ledger"));assertEquals("this_week",memory.lastReadArguments()?.get("period"));assertEquals("spending",memory.lastReadArguments()?.get("scope"));assertFalse(it.reply.contains("hanya pakai BCA",true));if(memory.replyLanguage=="id"){assertFalse(it.reply.contains("Home & Utilities"));assertFalse(it.reply.contains("Food & Dining"))}}
                }
                "conversation"->{
                    ask("navigate-transfer",phrasing("Buka form buat mindahin uang dong.","Mau mindahin dana antar akun, bukakan formulirnya.")){assertEquals("navigate",it.action);assertEquals("Transactions",it.targetId);assertEquals("Transfer",it.type)}
                    memory.clear()
                    ask("no-write",phrasing("Jangan catat apa pun; aku baru mempertimbangkan beli makan, belum jadi.","Belum jadi beli makan, cukup diskusi dulu, jangan simpan transaksi.")){assertNotEquals("transaction",it.action);assertTrue(ai.lastToolNames.none {name->name=="prepare_transaction"})}
                    memory.clear()
                    ask("general-percentage",phrasing("Jelaskan bunga 2% pakai contoh 100000 rupiah. Ini pertanyaan konsep, bukan tentang dataku.","Kalau pokok seratus ribu rupiah dikenai bunga 2 persen, bunganya berapa? Cuma simulasi ya: pokoknya 100000, bukan data rekeningku.")){assertEquals("answer",it.action);assertFalse("Concept must not query unrelated finances",ai.lastToolNames.contains("read_ledger"));assertTrue("Correct percentage result is required",Regex("2[.,]000|2000").containsMatchIn(it.reply));assertFalse("Unscaled percentage must not pass",it.reply.contains("200.000"))}
                    ask("english-followup",phrasing("Explain the difference from compound interest in English.","In English, how does compounding differ from that?")){assertEquals("answer",it.action);assertTrue(it.reply.contains("interest",true));assertFalse(it.reply.contains("pengeluaran",true))}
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
