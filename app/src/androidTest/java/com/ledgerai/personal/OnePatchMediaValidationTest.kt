package com.ledgerai.personal

import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.google.gson.Gson
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Explicit device QA: no microphone/camera capture and no financial commit. */
class OnePatchMediaValidationTest {
    private var observedProposal:AiProposal?=null
    private fun exercise(name:String,action:suspend (LedgerViewModel)->AiProposal):Unit=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        var proposal:AiProposal?=null;var failure:String?=null
        val started=android.os.SystemClock.elapsedRealtime()
        lateinit var vm:LedgerViewModel
        ActivityScenario.launch(MainActivity::class.java).use {scenario->
            scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
            withTimeout(15000){while(!vm.ready.value)delay(25)}
            withContext(Dispatchers.Main){vm.openChatSession()}
            val before=vm.entries.value
            val lease=AiTaskService.begin(context){vm.ai.cancel()}
            try {
                proposal=withTimeout(90000){action(vm)}
                assertEquals("Preparation must not write financial records",before,vm.entries.value)
            } catch(t:Throwable){failure=t.message?:t.javaClass.simpleName;throw t}
            finally {
                AiTaskService.finish(context,lease)
                File(context.getExternalFilesDir(null),"qa-onepatch-media-$name.json").writeText(Gson().toJson(mapOf("proposal" to (proposal?:observedProposal),"failure" to failure,"failedResponseText" to vm.ai.lastAnswer.take(1500).takeIf {failure!=null},"elapsedMs" to android.os.SystemClock.elapsedRealtime()-started,"timings" to vm.ai.requestTimings(),"attempts" to vm.ai.lastToolAttempts)))
                vm.ai.release()
            }
        }
    }

    @Test fun verifiedVoiceTextUsesProductionInputAndPreparesTransferOnly()=exercise("voice-text") {vm->
        val input=AgentInput(vm.activeChatSessionId,source=InputSource.VOICE,rawUserText="Tadi aku top up GoPay 110.000 dari BCA. Biaya adminnya 2.500.",processingText="Transcribe this recording.",locale="id")
        AgentOrchestrator.respondInput(vm,"Transactions",input).also {p->
            observedProposal=p
            assertEquals("transaction",p.action);assertEquals("Transfer",p.type)
            assertEquals(11000000L,Money.parse(p.amount));assertEquals(250000L,Money.parse(p.fee))
            assertEquals("BCA",vm.accounts.value.single {it.id==p.account}.name)
            assertEquals("GoPay",vm.accounts.value.single {it.id==p.destination}.name)
            assertEquals(11250000L,Math.addExact(Money.parse(p.amount),Money.parse(p.fee)))
            assertTrue(p.requestId.isNotBlank())
        }
    }

    @Test fun suppliedReceiptUsesProductionVisionWithoutInventingFunding()=exercise("receipt") {vm->
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val args=InstrumentationRegistry.getArguments()
        val expectedAmount=Money.parse(requireNotNull(args.getString("arq_receipt_amount")))
        val expectedMerchant=requireNotNull(args.getString("arq_receipt_merchant"))
        val file=File(context.getExternalFilesDir(null),"qa-onepatch-receipt.png")
        assertTrue("Explicitly provision the owned QA receipt",file.isFile)
        val image=ReceiptInput.imageBytes(context,android.net.Uri.fromFile(file))
        val input=AgentInput(vm.activeChatSessionId,source=InputSource.PHOTO,rawUserText="Prepare this receipt for review. Leave unknown fields empty.",locale="id")
        AgentOrchestrator.respondInput(vm,"Transactions",input,image).also {p->
            observedProposal=p
            assertEquals("transaction",p.action);assertEquals(expectedAmount,Money.parse(p.amount))
            assertTrue("Receipt merchant must identify the printed retailer",Taxonomy.normalized(p.merchant).replace(" ","").contains(Taxonomy.normalized(expectedMerchant).replace(" ","")));assertTrue("No printed funding account",p.account.isBlank())
        }
    }
}
