package com.ledgerai.personal

import androidx.lifecycle.ViewModelProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Production pipeline, finite Thinking, actual installed model. No canned model responses. */
class V0304PerformanceTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    @Test fun boundedThinkingPreservesCaptureCorrectionAndGroundedContext()=runBlocking {
        val vm=ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(20000){vm.ready.value};compose.runOnIdle {vm.aiChatActive.value=true}
        vm.prefs.edit().putString("aiBackend","CPU").putInt("aiTokens",8192).putBoolean("aiThinking",true).putString("aiReasoningProfile","BALANCED").putFloat("aiTemperature",.7f).commit()
        vm.ai.release()
        assertTrue(vm.ai.installed())
        val today=LocalDate.of(2026,10,3);val month=YearMonth.from(today)
        val accounts=listOf(Account(id="bca",name="BCA"),Account(id="gopay",name="GoPay",type="E-money"),Account(id="credit",name="GoPayLater",type="Credit"))
        val s=FinancialSnapshot(accounts,listOf(Entry(id="pln",merchant="PLN",amount=34900000,account="bca",category="Home & Utilities",date="2026-10-02"),Entry(id="tobys",merchant="Tobys",amount=3450000,account="gopay",category="Food & Dining",date="2026-09-30"),Entry(id="salary",type="Income",merchant="Gaji",amount=600000000,account="bca",category="Salary",date="2026-10-01"),Entry(merchant="Warung",amount=2000000,account="gopay",date="2026-09-23")),listOf(Bill(name="SD Maid 2",amount=1622800,due="2026-09-20"),Bill(name="BPJS",amount=15150000,due="2026-10-10"),Bill(name="Google One",amount=3552000,due="2026-10-12")),emptyList(),listOf(Goal(id="trip",name="Liburan",target=500000000,due="2027-01-01")),listOf(InstallmentPlan(id="headset",name="Headset",loanAccount="credit",months=6,monthlyRate="2",interestMethod="Monthly reducing")),today)
        val categories=listOf(Category("Food & Dining"),Category("Home & Utilities"),Category("Shopping"),Category("Other"),Category("Salary","Income"))
        val memory=AgentConversation();var pending:AiProposal?=null
        val entriesBefore=vm.db.ledger().allEntries().sortedBy {it.id}
        suspend fun ask(q:String):AiProposal {
            val started=android.os.SystemClock.elapsedRealtime()
            val p=AgentOrchestrator.chat(vm.ai,s,month,"Transactions",q,categories,emptyList(),memory,pending=pending,options=AiModelOptions.read(vm.prefs))
            if(p.action=="transaction")pending=p
            if(p.action=="draft_cancel")pending=null
            println("ARQ0304_PERF $q -> $p [totalMs=${android.os.SystemClock.elapsedRealtime()-started}, timings=${vm.ai.requestTimings()}, tools=${vm.ai.lastToolNames}]")
            return p
        }
        fun checkCoffee(p:AiProposal){assertEquals("transaction",p.action);assertEquals("Expense",p.type);assertEquals("gopay",p.account);assertEquals(4250000L,Money.parse(p.amount));assertEquals("2026-10-02",p.date);assertEquals("Food & Dining",p.category);assertTrue(vm.ai.lastToolNames.contains("prepare_transaction"))}
        try {
            val cold=ask("yesterday I bought coffee 42.5k using GoPay");checkCoffee(cold)
            assertTrue(vm.ai.requestTimings().sumOf {it.thinkingChars}>0)
            memory.clear();pending=null
            val warm=ask("yesterday I bought coffee 42.5k using GoPay");checkCoffee(warm)
            assertEquals(0L,vm.ai.requestTimings().sumOf {it.initializationMs})
            val correction=ask("eh yg kopi tadi salah, harusnya 40rb bukan 42.5k")
            assertEquals("transaction",correction.action);assertEquals(warm.requestId,correction.requestId);assertEquals(4000000L,Money.parse(correction.amount))
            val cancel=ask("ga jadi, batalin draftnya aja")
            assertEquals("draft_cancel",cancel.action);assertEquals(warm.requestId,cancel.targetId)
            memory.clear();pending=null
            val transfer=ask("trf 73rb dr BCA ke GoPay, admin 2500")
            assertEquals("Transfer",transfer.type);assertEquals("bca",transfer.account);assertEquals("gopay",transfer.destination);assertEquals(7300000L,Money.parse(transfer.amount));assertEquals(250000L,Money.parse(transfer.fee))
            memory.clear();pending=null
            val nearest=ask("Tagihan mana yang paling dekat?")
            assertTrue(nearest.reply.contains("BPJS",true));assertFalse(nearest.reply.contains("paling dekat adalah SD Maid",true))
            val follow=ask("kok bukan SD Maid? jelasin bedanya sama BPJS")
            assertTrue(follow.reply.contains("BPJS",true));assertTrue(follow.reply.contains("SD Maid",true));assertFalse(follow.reply.contains("tidak menemukan informasi",true))
            assertEquals(entriesBefore,vm.db.ledger().allEntries().sortedBy {it.id})
            println("ARQ0304_FINITE_THINKING_REGRESSIONS_PASS")
        } finally {vm.ai.release()}
    }
}
