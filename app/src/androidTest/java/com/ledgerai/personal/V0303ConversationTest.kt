package com.ledgerai.personal

import androidx.lifecycle.ViewModelProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Uses the production orchestration, not a separate test prompt or isolated model requests. */
class V0303ConversationTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    @Test fun screenshotConversationsAndCorrectionsWithActualOfflineModel()=runBlocking {
        val vm=ViewModelProvider(compose.activity)[LedgerViewModel::class.java];compose.waitUntil(20000){vm.ready.value};compose.runOnIdle {vm.aiChatActive.value=true}
        vm.prefs.edit().putString("aiBackend","CPU").putInt("aiTokens",8192).putBoolean("aiThinking",true).putFloat("aiTemperature",.7f).commit()
        assertTrue(vm.ai.installed())
        val today=LocalDate.of(2026,10,3);val month=YearMonth.from(today)
        val accounts=listOf(Account(id="bca",name="BCA"),Account(id="gopay",name="GoPay",type="E-money"),Account(id="credit",name="GoPayLater",type="Credit"))
        val s=FinancialSnapshot(accounts,listOf(Entry(id="pln",merchant="PLN",amount=34900000,account="bca",category="Home & Utilities",date="2026-10-02"),Entry(id="tobys",merchant="Tobys",amount=3450000,account="gopay",category="Food & Dining",date="2026-09-30"),Entry(id="salary",type="Income",merchant="Gaji",amount=600000000,account="bca",category="Salary",date="2026-10-01"),Entry(merchant="Warung",amount=2000000,account="gopay",date="2026-09-23")),listOf(Bill(name="SD Maid 2",amount=1622800,due="2026-09-20"),Bill(name="BPJS",amount=15150000,due="2026-10-10"),Bill(name="Google One",amount=3552000,due="2026-10-12")),emptyList(),listOf(Goal(id="trip",name="Liburan",target=500000000,due="2027-01-01")),listOf(InstallmentPlan(id="headset",name="Headset",loanAccount="credit",months=6,monthlyRate="2",interestMethod="Monthly reducing")),today)
        val categories=listOf(Category("Food & Dining"),Category("Home & Utilities"),Category("Shopping"),Category("Other"),Category("Salary","Income"))
        val memory=AgentConversation();var pending:AiProposal?=null;var sawThinking=false
        if(androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("overviewOnly")=="true") {
            try {
                val income=OverviewNarrative.generate(vm,s,"Income",month);println("ARQ0303_FINAL_INCOME_OVERVIEW $income")
                assertFalse(Regex("(?i)category_name|\\bscope\\b|kategori\\s+\\d").containsMatchIn(income))
                assertTrue(!income.contains("stabil",true)||income.contains("belum",true))
                assertTrue(income.contains("gaji",true)||income.contains("Salary",true)||income.contains("sumber",true))
                val spending=OverviewNarrative.generate(vm,s,"Transactions",month);println("ARQ0303_FINAL_SPENDING_OVERVIEW $spending")
                assertFalse(Regex("(?i)category_name|\\bscope\\b|kategori\\s+\\d").containsMatchIn(spending))
                assertTrue(spending.contains("Home",true)||spending.contains("PLN",true)||spending.contains("rumah",true)||spending.contains("utilitas",true))
                println("ARQ0303_FINAL_OVERVIEWS_PASS")
            } finally {vm.ai.release()}
            return@runBlocking
        }
        val failures=mutableListOf<String>()
        val focus=androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("focus")=="true"
        val englishOnly=androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("englishOnly")=="true"
        val purchaseOnly=androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("purchaseOnly")=="true"
        val repairsOnly=androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("repairsOnly")=="true"
        fun check(name:String,condition:Boolean){if(!condition)failures+=name;println("ARQ0303_CHECK $name = $condition")}
        suspend fun ask(q:String):AiProposal {
            val started=System.currentTimeMillis()
            return try {
                val p=AgentOrchestrator.chat(vm.ai,s,month,"Transactions",q,categories,emptyList(),memory,pending=pending,options=AiModelOptions.read(vm.prefs))
                if(p.action=="transaction")pending=p
                if(p.action=="draft_cancel")pending=null
                sawThinking=sawThinking||vm.ai.lastThinkingChars>0
                println("ARQ0303_CHAT $q -> $p [${System.currentTimeMillis()-started} ms, thoughtChars=${vm.ai.lastThinkingChars}, tools=${vm.ai.lastToolNames}, history=${memory.history(18000).map {it.role}}]")
                if(p.action=="transaction"&&vm.ai.lastToolNames.isEmpty())println("ARQ0303_NO_SKILL_RESPONSE ${vm.ai.lastAnswer}")
                p
            }catch(e:Exception){failures+="$q failed: ${e.message}";println("ARQ0303_ERROR $q ${e.stackTraceToString()}");AiProposal(reply="ERROR")}
        }
        try {
            if(!focus) {
            val ambiguous=ask("Belanja di Alfamart 80.000 800 pakai BCA.");check("dictation ambiguity asks instead of searching",ambiguous.action=="answer"&&ambiguous.reply.contains("?")&&!ambiguous.reply.contains("tidak menemukan"))
            val purchase=ask("Belanja Di Alfamart 80800 pake bca");check("clear Alfamart creates expense",purchase.action=="transaction"&&purchase.type=="Expense"&&purchase.account=="bca"&&runCatching {Money.parse(purchase.amount)==8080000L}.getOrDefault(false)&&purchase.merchant.contains("Alfamart",true))
            val correction=ask("yang tadi nominalnya ubah jadi 82500");check("unsaved draft correction keeps identity",correction.action=="transaction"&&correction.requestId==purchase.requestId&&runCatching {Money.parse(correction.amount)==8250000L}.getOrDefault(false))
            }
            // Default production agent uses thinking. Non-thinking diagnostics are retained separately.
            memory.clear();pending=null
            if(!englishOnly&&!repairsOnly) {
            val weekly=ask("Pengeluaranku minggu ini gimana?");check("weekly specific grounded explanation",weekly.reply.contains("PLN",true)||weekly.reply.contains("Home",true)||weekly.reply.contains("349.000")||weekly.reply.contains("383.500"));check("weekly not unrelated monthly income summary",!weekly.reply.contains("5.329.910")&&!weekly.reply.contains("kategori 100"))
            val why=ask("kenapa kok ceknya di rekening bca? pengeluaranku juga pake gopay");check("accepts multi account correction",(why.reply.contains("GoPay",true)||why.reply.contains("semua akun",true)||why.reply.contains("berbagai akun",true))&&!why.reply.contains("hanya menggunakan BCA",true))
            val follow=ask("349k itu pengeluaran apa ya?");check("amount followup finds actual merchant",follow.reply.contains("PLN",true))
            }
            if(!focus) {
            memory.clear()
            val nearest=ask("Tagihan mana yang paling dekat?");check("next future bill BPJS",nearest.reply.contains("BPJS",true)&&(!nearest.reply.contains("SD Maid",true)||nearest.reply.contains("lewat",true)||nearest.reply.contains("terlambat",true)||nearest.reply.contains("September",true)))
            val dueCorrection=ask("kok bukan SD Maid? jelasin bedanya sama BPJS");check("bill correction remembers both real names",dueCorrection.reply.contains("BPJS",true)&&dueCorrection.reply.contains("SD Maid",true)&&!dueCorrection.reply.contains("tidak menemukan informasi",true))
            memory.clear()
            val transfer=ask("trf 73rb dr BCA ke GoPay, admin 2500");check("unseen shorthand transfer with fee",transfer.type=="Transfer"&&transfer.account=="bca"&&transfer.destination=="gopay"&&runCatching {Money.parse(transfer.amount)==7300000L&&Money.parse(transfer.fee)==250000L}.getOrDefault(false))
            val salary=ask("gajian 6jt masuk bca");check("income draft",salary.type=="Income"&&salary.account=="bca"&&runCatching {Money.parse(salary.amount)==600000000L}.getOrDefault(false))
            val bill=ask("buat tagihan Internet 350rb tiap bulan, bayar dari bca, jatuh tempo 10 Oktober 2026");check("new recurring bill skill",bill.action=="bill_new"&&bill.type=="Monthly"&&bill.account=="bca"&&bill.date=="2026-10-10"&&runCatching {Money.parse(bill.amount)==35000000L}.getOrDefault(false))
            val nav=ask("buka menu tf dong");check("open transfer form",nav.action=="navigate"&&nav.targetId=="Transactions"&&nav.type=="Transfer")
            memory.clear();pending=null
            val chat=ask("aku capek hari ini, bantu aku pelan-pelan ya");check("natural conversation stays conversational",chat.action=="answer"&&chat.reply.isNotBlank()&&!chat.reply.contains("Rp")&&!chat.reply.contains("ERROR"))
            val overview=OverviewNarrative.generate(vm,s,"Income",month);println("ARQ0303_INCOME_OVERVIEW $overview");check("income overview category meaning",!Regex("(?i)kategori\\s+\\d|alokasi\\s+11").containsMatchIn(overview)&&!overview.contains("bebas dibelanjakan",true)&&!overview.contains("category_name")&&(!overview.contains("stabil",true)||overview.contains("belum",true))&&(overview.contains("Salary",true)||overview.contains("gaji",true)||overview.contains("sumber",true)))
            }
            // Broader unseen scenarios: language, missing fields, corrections, finance terms and mutations.
            memory.clear();pending=null
            val coffee=ask("yesterday I bought coffee 42.5k using GoPay");check("English expense and relative date",coffee.action=="transaction"&&coffee.account=="gopay"&&coffee.date=="2026-10-02"&&runCatching {Money.parse(coffee.amount)==4250000L}.getOrDefault(false))
            check("English purchase model prepares category through actual skill",coffee.category=="Food & Dining"&&vm.ai.lastToolNames.contains("prepare_transaction"))
            if(purchaseOnly){check("thinking channel actually produced",sawThinking);assertTrue(failures.joinToString("\n"),failures.isEmpty());return@runBlocking}
            val correctedCoffee=ask("eh yg kopi tadi salah, harusnya 40rb bukan 42.5k");check("correction with negated old amount",correctedCoffee.action=="transaction"&&correctedCoffee.requestId==coffee.requestId&&runCatching {Money.parse(correctedCoffee.amount)==4000000L}.getOrDefault(false))
            val cancelled=ask("ga jadi, batalin draftnya aja");check("cancel draft without deleting saved entries",cancelled.action=="draft_cancel"&&cancelled.targetId==coffee.requestId)
            if(englishOnly){check("thinking channel actually produced",sawThinking);assertTrue(failures.joinToString("\n"),failures.isEmpty());return@runBlocking}
            if(!repairsOnly) {
            memory.clear();pending=null
            val missing=ask("beli kopi di Kafe Senja pake GoPay");check("missing amount never fabricated",missing.action=="answer"&&missing.reply.contains("?")||missing.action=="transaction"&&missing.amount.isBlank())
            memory.clear();pending=null
            val unknown=ask("beli buku 50rb pake BNI");check("unknown account never replaced by known bank",unknown.action=="answer"||unknown.action=="transaction"&&unknown.account.isBlank())
            memory.clear();pending=null
            val financed=ask("beli headset 900rb lewat GoPay Later, cicilan 3 bulan bunga 2% flat, cashback 10% belum cair");check("credit installment and pending cashback terms",financed.action=="transaction"&&financed.account=="credit"&&financed.months==3&&financed.rate=="2"&&financed.cashbackPercent=="10"&&runCatching {Money.parse(financed.amount)==90000000L}.getOrDefault(false))
            memory.clear();pending=null
            val billEdit=ask("ubah tagihan BPJS jadi 165rb");check("edit actual existing bill",billEdit.action=="bill_edit"&&billEdit.targetId==s.bills.first {it.name=="BPJS"}.id&&runCatching {Money.parse(billEdit.amount)==16500000L}.getOrDefault(false))
            }
            val loanEdit=ask("cicilan Headset ubah bunga jadi 1% tapi tetap menurun");check("edit actual loan preserves reducing method",loanEdit.action=="loan_edit"&&loanEdit.targetId=="headset"&&loanEdit.rate=="1"&&loanEdit.interestMethod=="Monthly reducing")
            val deletion=ask("hapus transaksi PLN");check("delete means review actual record not immediate mutation",deletion.action=="transaction_delete"&&deletion.targetId=="pln"&&s.entries.any {it.id=="pln"})
            memory.clear();pending=null
            if(!repairsOnly){val scenario=ask("kalau aku sisihkan 20rb sehari selama 30 hari, jadi berapa?");check("scenario arithmetic grounded not forecast",scenario.reply.contains("600.000")&&!scenario.reply.contains("ERROR"))}
            val goal=ask("target Liburan yang sudah ada ubah nominalnya jadi 7 juta");check("existing goal does not become duplicate",goal.action=="goal"&&goal.targetId=="trip"&&runCatching {Money.parse(goal.amount)==700000000L}.getOrDefault(false))
            check("thinking channel actually produced",sawThinking)
            assertTrue(failures.joinToString("\n"),failures.isEmpty())
        } finally {vm.ai.release()}
    }
}
