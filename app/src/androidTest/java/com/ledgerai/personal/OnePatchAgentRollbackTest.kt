package com.ledgerai.personal

import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

/** Disabling orchestration must preserve stored data and the usable legacy tool bridge. */
class OnePatchAgentRollbackTest {
    @Test fun disabledV2UsesLegacyNavigationWithoutChangingStoredFinance():Unit=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        val prefs=context.getSharedPreferences("settings",0)
        val hadFlag=prefs.contains("arqAgentV2Enabled")
        val oldFlag=prefs.getBoolean("arqAgentV2Enabled",false)
        prefs.edit().putBoolean("arqAgentV2Enabled",false).commit()
        lateinit var vm:LedgerViewModel
        try {
            ActivityScenario.launch(MainActivity::class.java).use {scenario->
                scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
                withTimeout(15000){while(!vm.ready.value)delay(25)}
                assertFalse(vm.aiUxV2)
                val before=vm.financialSnapshot()
                assertTrue(vm.ai.installed())
                check(AiBenchmark.thermal(context)<2)
                val lease=AiTaskService.begin(context){vm.ai.cancel()}
                try {
                    val result=withTimeout(60000){AgentOrchestrator.respond(vm,"Home","Open the new transfer transaction form.")}
                    assertEquals("navigate",result.action)
                    assertEquals("Transactions",result.targetId)
                    assertEquals("Transfer",result.type)
                    assertFalse(vm.ai.lastToolAttempts.any {it.name=="route"})
                    assertTrue(vm.ai.lastToolNames.contains("open_page"))
                    assertEquals(before,vm.financialSnapshot())
                } finally {AiTaskService.finish(context,lease);vm.ai.release()}
            }
        } finally {
            prefs.edit().also {if(hadFlag)it.putBoolean("arqAgentV2Enabled",oldFlag)else it.remove("arqAgentV2Enabled")}.commit()
        }
    }
}
