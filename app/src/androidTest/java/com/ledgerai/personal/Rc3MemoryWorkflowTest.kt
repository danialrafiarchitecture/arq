package com.ledgerai.personal

import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class Rc3MemoryWorkflowTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()

    @Test fun chatToSettingsApprovalToNextChatWithPrivacyBoundaries() {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        check(ctx.packageName=="com.ledgerai.personal.benchmark")
        lateinit var vm:LedgerViewModel
        compose.activityRule.scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
        compose.waitUntil(15000){vm.ready.value}
        val wasEnabled=vm.prefs.getBoolean("personalMemory",false)

        val marker="trip fixture "+uid().take(8)
        val before=runBlocking {vm.financialSnapshot()}
        val event=AiChatMessage("You","Remember this: "+marker,personalized=true)
        var owned:String?=null
        try {
            vm.setting("personalMemory",true)

            runBlocking {
                vm.openChatSession()
                vm.aiChat.value=listOf(event)
                val answer=AgentOrchestrator.respond(vm,"Assistant",event.text)
                assertEquals("AI memory",answer.viewPageForTools)
                val pending=vm.memoryStore().dao.page(0,20,0).first {it.content==marker}
                owned=pending.id
                assertEquals("SUGGESTED",pending.status)
                assertTrue(vm.memoryStore().recall(marker).none {it.id==owned})
            }
            compose.activityRule.scenario.onActivity {activity->activity.setContent {LedgerTheme(true){androidx.compose.foundation.layout.Column {MemorySettings(vm)}}}}
            compose.onNodeWithText(v6Text("Tinjau","Review")+" · "+marker).performClick()
            compose.onNodeWithText(v6Text("Setujui","Approve")).performClick()
            compose.waitUntil(10000){runBlocking {vm.db.memory().get(owned!!)?.status=="CONFIRMED"}}
            runBlocking {
                val first=vm.activeChatSessionId
                vm.openChatSession()
                assertNotEquals(first,vm.activeChatSessionId)
                val prompt="What do you remember about "+marker+"?"
                val answer=AgentOrchestrator.respond(vm,"Assistant",prompt)
                assertTrue(answer.reply.contains(marker))
                assertTrue(vm.ai.requestTimings().isEmpty())
                val exported=Backup.snapshot(vm)
                assertFalse(com.google.gson.Gson().toJson(exported).contains(marker))
                assertEquals(exported,Backup.decrypt(Backup.encrypt(exported,"synthetic-password"),"synthetic-password"))
                vm.quickAskOnly=true
                assertNull(vm.memoryTurn(prompt,vm.activeChatSessionId))
                vm.quickAskOnly=false
                vm.locked.value=true;vm.memoryAuthenticated=false
                assertNull(vm.memoryTurn(prompt,vm.activeChatSessionId))
                vm.locked.value=false
                vm.setting("personalMemory",false)
                assertNull(vm.memoryTurn(prompt,vm.activeChatSessionId))
                assertEquals(before.entries,vm.financialSnapshot().entries)
                assertEquals(before.budgets,vm.financialSnapshot().budgets)
            }
        } finally {
            runBlocking {owned?.let {vm.db.memory().forget(it)}}
            vm.quickAskOnly=false;vm.locked.value=vm.prefs.getBoolean("lock",false)
            vm.setting("personalMemory",wasEnabled)
        }
    }
}
