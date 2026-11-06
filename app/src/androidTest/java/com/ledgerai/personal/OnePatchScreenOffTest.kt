package com.ledgerai.personal

import android.content.Context
import android.os.PowerManager
import android.os.SystemClock
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.google.gson.Gson
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

/** Actual model work through the same bounded request service as chat; no financial writes. */
class OnePatchScreenOffTest {
    @Test fun realRequestFinishesWhileScreenOffThenReleasesService() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val context=instrumentation.targetContext
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        val power=context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val wasInteractive=power.isInteractive
        var proposal:AiProposal?=null
        var finished=false
        ActivityScenario.launch(MainActivity::class.java).use {scenario->
            lateinit var vm:LedgerViewModel
            scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
            val readyDeadline=SystemClock.elapsedRealtime()+15000
            while(!vm.ready.value&&SystemClock.elapsedRealtime()<readyDeadline)Thread.sleep(50)
            assertTrue(vm.ready.value);assertTrue(vm.ai.installed());assertTrue(AiBenchmark.thermal(context)<2)
            val day=LocalDate.of(2026,11,6)
            val snapshot=FinancialSnapshot(listOf(Account(id="qa-screen-bank",name="BCA")),emptyList(),emptyList(),emptyList(),emptyList(),emptyList(),day)
            val start=SystemClock.elapsedRealtime()
            try {
                scenario.onActivity {vm.launchAiRequest {
                    proposal=AgentOrchestrator.chat(vm.ai,snapshot,YearMonth.from(day),"Transactions","Habis makan sore di Dapur Komet 46750 rupiah, bayarnya BCA. Catatin ya.",Taxonomy.defaults.map {Category(it,if(it in Taxonomy.income)"Income"else"Expense")},emptyList(),AgentConversation())
                    finished=true
                }}
                Thread.sleep(500)
                assertTrue("Request service must be active before screen off",AiTaskService.active())
                instrumentation.uiAutomation.executeShellCommand("input keyevent 223").close()
                val deadline=start+90000
                while(vm.aiWorking.value&&SystemClock.elapsedRealtime()<deadline)Thread.sleep(100)
                assertFalse("Bounded request must finish",vm.aiWorking.value)
                assertTrue(vm.aiRequestError.value,finished)
                assertEquals("transaction",proposal?.action);assertEquals("Expense",proposal?.type)
                assertEquals(4675000L,Money.parse(proposal!!.amount));assertEquals("qa-screen-bank",proposal!!.account)
                assertFalse("Finished work must release its service lease",AiTaskService.active())
                val serviceDeadline=SystemClock.elapsedRealtime()+5000
                while(AiTaskService.running()&&SystemClock.elapsedRealtime()<serviceDeadline)Thread.sleep(50)
                assertFalse("No idle background service",AiTaskService.running())
                File(context.getExternalFilesDir(null),"qa-onepatch-screen-off.json").writeText(Gson().toJson(mapOf("elapsedMs" to SystemClock.elapsedRealtime()-start,"finishedWithScreenOff" to !power.isInteractive,"serviceActiveAfter" to AiTaskService.active(),"serviceRunningAfter" to AiTaskService.running(),"proposal" to proposal,"timings" to vm.ai.requestTimings())))
            } finally {
                scenario.onActivity {if(vm.aiWorking.value)vm.cancelAiRequest()}
                runBlocking {vm.ai.release()}
                if(wasInteractive)instrumentation.uiAutomation.executeShellCommand("input keyevent 224").close()
            }
        }
    }
}
