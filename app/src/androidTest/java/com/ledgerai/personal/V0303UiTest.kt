package com.ledgerai.personal

import androidx.activity.compose.setContent
import androidx.lifecycle.ViewModelProvider
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import android.graphics.Bitmap
import java.io.File

class V0303UiTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    @Test fun thinkingAndModelPreferencesPersistWithoutChangingLedger() {
        val vm=ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(20000){vm.ready.value}
        compose.runOnIdle {vm.aiChatActive.value=true;vm.prefs.edit().putBoolean("aiThinking",true).commit()}
        // The UI StateFlow can still be empty just after ready; compare authoritative DB rows.
        val entriesBefore=runBlocking {vm.db.ledger().allEntries().sortedBy {it.id}}
        compose.runOnUiThread {compose.activity.setContent {LedgerTheme(true){androidx.compose.material3.Surface {Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){AiSettings(vm)}}}}}
        compose.waitForIdle()
        compose.onNodeWithText("Thinking").assertExists()
        compose.onAllNodes(isToggleable())[0].performClick()
        compose.runOnIdle {assertFalse(vm.prefs.getBoolean("aiThinking",true))}
        compose.onAllNodes(isToggleable())[0].performClick()
        compose.runOnIdle {assertTrue(vm.prefs.getBoolean("aiThinking",false))}
        compose.onNodeWithText("Pengaturan model & instruksi").performScrollTo().performClick()
        compose.onNodeWithText("Ruang konteks").assertExists()
        compose.onNodeWithText("Instruksi tambahan").performScrollTo().performTextReplacement("Jawab dengan bahasa Indonesia yang singkat.")
        compose.onNodeWithText("Simpan pengaturan AI").performScrollTo().performClick()
        compose.runOnIdle {assertEquals("Jawab dengan bahasa Indonesia yang singkat.",vm.prefs.getString("aiUserInstruction",""));assertEquals(8192,vm.prefs.getInt("aiTokens",0))}
        assertEquals(entriesBefore,runBlocking {vm.db.ledger().allEntries().sortedBy {it.id}})
        compose.runOnUiThread {(compose.activity.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).hideSoftInputFromWindow(compose.activity.window.decorView.windowToken,0)};compose.waitForIdle()
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val bitmap=InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        File(ctx.getExternalFilesDir(null),"0303-model-settings.png").outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()
        runBlocking {vm.ai.release()}
    }
}
