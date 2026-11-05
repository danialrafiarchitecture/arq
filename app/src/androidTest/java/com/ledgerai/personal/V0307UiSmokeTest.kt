package com.ledgerai.personal

import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.lifecycle.ViewModelProvider
import android.graphics.Bitmap
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class V0307UiSmokeTest {
    @Test fun nativeStitchLayoutsAndScreenOffService() {
        val ins=InstrumentationRegistry.getInstrumentation();val context=ins.targetContext
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        context.getSharedPreferences("settings",0).edit().putBoolean("aiAutomaticInsights",false).putString("language","id").putBoolean("hidden",false).putBoolean("moneyDecimals",false).commit()
        ActivityScenario.launch(MainActivity::class.java).use {scenario->
            lateinit var vm:LedgerViewModel
            scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
            val end=android.os.SystemClock.elapsedRealtime()+20000
            while(!vm.ready.value&&android.os.SystemClock.elapsedRealtime()<end)Thread.sleep(100)
            assertTrue(vm.ready.value)
            scenario.onActivity {if(vm.accounts.value.isEmpty())vm.demo();vm.setting("hidden",false)}
            while(vm.accounts.value.isEmpty()&&android.os.SystemClock.elapsedRealtime()<end)Thread.sleep(100)
            assertTrue(vm.accounts.value.isNotEmpty())
            assertEquals("Dibayar Rp.1.000",UiCopy.text("Paid Rp.1.000"))
            assertEquals("Makanan & Minuman",UiCopy.text("Food & Dining"))
            scenario.onActivity {it.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)}
            fun shot(name:String){Thread.sleep(1200);ins.waitForIdleSync();val bitmap=ins.uiAutomation.takeScreenshot();assertNotNull(bitmap);File(context.getExternalFilesDir(null),name).outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()}
            shot("qa-ui-home.png")
            scenario.onActivity {vm.requestedPage.value="Transactions"}
            shot("qa-ui-transactions.png")
            scenario.onActivity {
                vm.aiChat.value=listOf(AiChatMessage("You","beli makan di Kedai Lembayung 38.750 pakai BCA"),
                    AiChatMessage("arq.","",AiProposal(action="transaction",type="Expense",amount="38750",merchant="Kedai Lembayung",account=vm.accounts.value.first {it.type!="Credit"}.id,category="Food & Dining",date=java.time.LocalDate.now().toString(),requestId="ui-only-draft")))
                vm.requestedPage.value="Assistant"
            }
            shot("qa-ui-ask.png")
            scenario.onActivity {UiCopy.set(context,"en")}
            assertEquals("Home",UiCopy.text("Home"))
            assertEquals("Calendar",UiCopy.text("Kalender"))
            shot("qa-ui-ask-en.png")
            scenario.onActivity {DisplayMoney.decimals=false;vm.requestedPage.value="Settings"}
            // Close the chat with Android Back before inspecting Settings.
            ins.uiAutomation.executeShellCommand("input keyevent 4").close()
            shot("qa-ui-settings-en.png")
            ins.uiAutomation.executeShellCommand("input swipe 700 2350 700 1050 450").close()
            shot("qa-ui-settings-options-en.png")
            scenario.onActivity {UiCopy.set(context,"id")}
            shot("qa-ui-settings-options-id.png")
            scenario.onActivity {UiCopy.set(context,"en");vm.requestedPage.value="Home"}
            shot("qa-ui-home-en.png")
        }
    }
}

