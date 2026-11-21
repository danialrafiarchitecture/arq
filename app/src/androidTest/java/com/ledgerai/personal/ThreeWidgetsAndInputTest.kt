package com.ledgerai.personal

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Debug
import android.os.SystemClock
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.google.gson.GsonBuilder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import java.io.File
import java.io.FileInputStream

/** Owned emulator package only. Validates the 3 passive widgets, direct entry routing, offline Sherpa-ONNX ASR, and myBCA durable spool + ingest. */
class ThreeWidgetsAndInputTest {
    private val compose = createEmptyComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private var previousLock = false

    private val setup = object : ExternalResource() {
        override fun before() {
            check(context.packageName == "com.ledgerai.personal.benchmark")
            val prefs = context.getSharedPreferences("settings", 0)
            previousLock = prefs.getBoolean("lock", false)
            prefs.edit().putBoolean("lock", false).putString("language", "en").commit()
        }

        override fun after() {
            context.getSharedPreferences("settings", 0).edit().putBoolean("lock", previousLock).commit()
        }
    }

    @get:Rule(order = 0)
    val rules: RuleChain = RuleChain.outerRule(setup).around(compose)

    private fun shell(cmd: String) {
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(cmd).use { fd ->
            FileInputStream(fd.fileDescriptor).use { it.readBytes() }
        }
    }

    private fun savePng(bitmap: Bitmap, name: String) {
        val dir = File(context.filesDir, "widget-qa").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun exactlyThreeWidgetsRegisteredWithMatchingTwoByOneGeometry() {
        val providers = AppWidgetManager.getInstance(context).installedProviders
            .filter { it.provider.packageName == context.packageName }
        val expectedClasses = setOf(
            AskArqWidget::class.java.name,
            VoiceArqWidget::class.java.name,
            ScanArqWidget::class.java.name
        )
        assertEquals("App must expose exactly 3 widget providers", 3, providers.size)
        assertEquals(expectedClasses, providers.map { it.provider.className }.toSet())
        providers.forEach { info ->
            assertEquals(2, info.targetCellWidth)
            assertEquals(1, info.targetCellHeight)
            assertEquals(0, info.updatePeriodMillis)
        }

        val density = context.resources.displayMetrics.density
        val specs = listOf(
            Triple("ask", "Ask arq.") { id: Int, h: Int -> AskArqWidget.views(context, id, h) },
            Triple("voice", "Voice arq.") { id: Int, h: Int -> VoiceArqWidget.views(context, id, h) },
            Triple("scan", "Scan arq.") { id: Int, h: Int -> ScanArqWidget.views(context, id, h) }
        )
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            specs.forEachIndexed { idx, (key, expectedLabel, builder) ->
                for (widthDp in listOf(160, 200, 280)) {
                    for (heightDp in listOf(48, 72, 96)) {
                        val root = builder(7100 + idx, heightDp).apply(context, FrameLayout(context))
                        root.measure(
                            View.MeasureSpec.makeMeasureSpec((widthDp * density).toInt(), View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec((heightDp * density).toInt(), View.MeasureSpec.EXACTLY)
                        )
                        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
                        val label = root.findViewById<TextView>(R.id.widgetAskText)
                        val logo = root.findViewById<ImageView>(R.id.widgetAskLogo)
                        val pill = root.findViewById<View>(R.id.widgetAskPill)
                        val badge = logo.parent as View
                        assertEquals(expectedLabel, label.text.toString())
                        assertEquals(1, label.maxLines)
                        assertTrue(label.width > 0)
                        assertTrue(root.isClickable)
                        assertEquals(0.30f, logo.width / pill.height.toFloat(), 0.05f)
                        assertEquals(badge.width / 2f, logo.x + logo.width / 2f, 1.5f)
                        assertEquals(badge.height / 2f, logo.y + logo.height / 2f, 1.5f)
                        if (widthDp == 200 && heightDp == 72) {
                            val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
                            root.draw(Canvas(bmp))
                            savePng(bmp, "$key-200-72")
                            bmp.recycle()
                        }
                    }
                }
            }
        }
    }

    @Test
    fun voiceWidgetLaunchesMinimalVoiceActivityWithoutLedgerWrites() {
        shell("pm grant ${context.packageName} android.permission.RECORD_AUDIO")
        val db = (context.applicationContext as LedgerApplication).db
        val before = runBlocking { db.ledger().currentEntries() }

        ActivityScenario.launch<QuickVoiceActivity>(VoiceArqWidget.launchIntent(context)).use { scenario ->
            compose.waitUntil(10_000) {
                compose.onAllNodesWithTag("quick-voice-screen").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("quick-voice-screen").assertIsDisplayed()
            compose.onNodeWithText("Voice arq.").assertExists()
            compose.onAllNodesWithTag("v6-dock").assertCountEquals(0)

            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        }
        assertEquals(before, runBlocking { db.ledger().currentEntries() })
    }

    @Test
    fun scanWidgetLaunchesDirectCameraAndVoiceHandoffPopulatesEditableAsk() {
        shell("pm grant ${context.packageName} android.permission.CAMERA")
        val db = (context.applicationContext as LedgerApplication).db
        val before = runBlocking { db.ledger().currentEntries() }

        ActivityScenario.launch<QuickAskActivity>(ScanArqWidget.launchIntent(context)).use { _: ActivityScenario<QuickAskActivity> ->
            compose.waitUntil(10_000) {
                compose.onAllNodesWithTag("receipt-camera").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("receipt-camera").assertIsDisplayed()
            compose.onAllNodesWithTag("v6-dock").assertCountEquals(0)
        }

        val sample = "Tadi gue beli kopi tiga puluh lima ribu pakai GoPay."
        ActivityScenario.launch<QuickAskActivity>(
            QuickAskActivity.voiceResultIntent(context, sample, autoSubmit = false)
        ).use { _: ActivityScenario<QuickAskActivity> ->
            compose.waitUntil(10_000) {
                compose.onAllNodesWithTag("ask-message-input").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("ask-message-input").assertTextContains(sample)
            compose.onAllNodesWithTag("v6-dock").assertCountEquals(0)
        }

        assertEquals(before, runBlocking { db.ledger().currentEntries() })
    }

    @Test
    fun offlineSherpaAsrTranscribesIndonesianAndCodeSwitchingSamplesOnEmulator() {
        val asrRoot = File(context.filesDir, "asr-qa")
        val force = InstrumentationRegistry.getArguments().getString("arq_asr_qa") == "true"
        val runQwen = InstrumentationRegistry.getArguments().getString("arq_asr_qwen") == "true"
        val whisperDir = File(asrRoot, "whisper-small")
        val qwenDir = File(asrRoot, "qwen3-asr-0.6b")
        val wavDir = File(asrRoot, "wavs")
        val (pack, dir, outName) = if (runQwen) {
            Triple(AsrModels.qwen3Asr, qwenDir, "emulator-asr-qwen3.json")
        } else {
            Triple(AsrModels.whisperSmall, whisperDir, "emulator-asr-whisper.json")
        }
        val modelMarker = if (runQwen) File(dir, "encoder.int8.onnx") else File(dir, "small-encoder.int8.onnx")
        val hasStage = modelMarker.isFile && wavDir.isDirectory
        if (!hasStage && force) {
            fail("arq_asr_qa=true was set, but ${modelMarker.absolutePath} or ${wavDir.absolutePath} is missing")
        }
        assumeTrue("No staged emulator ASR fixtures at ${dir.absolutePath}", hasStage)

        val wavNames = listOf(
            "id_casual_1.wav",
            "id_transfer_3.wav",
            "en_4.wav",
            "mix_5.wav",
            "id_casual_1_noisy12db.wav"
        ).filter { File(wavDir, it).isFile }
        assertTrue("Expected staged WAV samples in $wavDir", wavNames.isNotEmpty())

        val outFile = File(File(context.filesDir, "widget-qa").apply { mkdirs() }, outName)
        val reportRows = mutableListOf<Map<String, Any?>>()
        shell("svc wifi disable")
        shell("svc data disable")
        try {
            val engine = SherpaOnnxAsrEngine(pack, dir)
            try {
                val hotwords = AsrPostProcessor.defaultHotwords()
                for ((index, name) in wavNames.withIndex()) {
                    val decoded = AudioSignalAnalyzer.readWavFloats(File(wavDir, name))!!
                    val started = SystemClock.elapsedRealtime()
                    val res = runBlocking {
                        engine.transcribe(decoded.first, decoded.second, "auto", hotwords)
                    }
                    val elapsed = SystemClock.elapsedRealtime() - started
                    val normalized = SpokenNumberNormalizer.normalize(res.text)
                    val pssKb = Debug.getPss()
                    reportRows += mapOf(
                        "model" to pack.id,
                        "sample" to name,
                        "firstCall" to (index == 0),
                        "rawTranscript" to res.text,
                        "normalizedText" to normalized,
                        "lowConfidence" to res.lowConfidence,
                        "errorKind" to res.errorKind?.name,
                        "latencyMs" to elapsed,
                        "pssMb" to (pssKb / 1024.0)
                    )
                    outFile.writeText(GsonBuilder().setPrettyPrinting().create().toJson(reportRows))
                    if (index == 0) {
                        assertNull("Expected offline decode errorKind=null, got ${res.errorKind}", res.errorKind)
                        assertTrue("Expected non-empty offline transcript for $name", res.text.isNotBlank())
                    }
                }
            } finally {
                engine.close()
            }
        } finally {
            shell("svc wifi enable")
            shell("svc data enable")
        }

        assertTrue(reportRows.any { (it["rawTranscript"] as? String).orEmpty().isNotBlank() })
    }

    @Test
    fun myBcaNotificationSpoolAndIngestProducesReviewableCandidate() {
        val app = context.applicationContext as LedgerApplication
        val db = app.db
        val repo = CaptureRepository(db)
        val before = runBlocking { db.ledger().currentEntries() }
        var createdCandidateId = ""
        val noticeIds = mutableListOf<String>()
        val spoolFile = File(context.noBackupFilesDir, "capture-spool.enc")

        val otpEvent = CapturedEvent(
            source = "com.bca.mybca.omni.android",
            key = "otp-test",
            posted = System.currentTimeMillis(),
            title = "Kode OTP",
            text = "OTP 882190 untuk pembayaran Rp250.000"
        )
        CaptureSpool.enqueue(context, otpEvent)
        assertFalse("OTP must never enter encrypted spool", CaptureSpool.drain(context).any { it.key == "otp-test" })

        val qrisEvent = CapturedEvent(
            source = "com.bca.mybca.omni.android",
            key = "mybca-qa-${System.currentTimeMillis()}",
            posted = System.currentTimeMillis(),
            title = "Pembayaran QRIS Berhasil",
            text = "Transaksi QRIS Rp35.000 di Kopi Kenangan berhasil. Sisa saldo Rp1.465.000 Ref: QR2026112101"
        )
        CaptureSpool.enqueue(context, qrisEvent)
        try {
            assertTrue("Encrypted spool file should exist", spoolFile.isFile)
            val cipherText = String(spoolFile.readBytes(), Charsets.ISO_8859_1)
            assertFalse("Spool ciphertext must not contain plaintext merchant", cipherText.contains("Kopi Kenangan"))
            assertFalse("Spool ciphertext must not contain plaintext ref", cipherText.contains("QR2026112101"))

            val drained = CaptureSpool.drain(context)
            assertTrue(drained.any { it.key == qrisEvent.key })

            val ingest = runBlocking { repo.ingestWithOutcome(qrisEvent, allowUnmappedSelected = true) }
            val candidate = requireNotNull(ingest.candidate) { "Expected candidate for myBCA QRIS: ${ingest.outcome}" }
            createdCandidateId = candidate.id
            val entry = repo.entry(candidate)
            assertEquals("Expense", entry.type)
            assertEquals(3_500_000L, entry.amount)
            assertEquals("Kopi Kenangan", entry.merchant)

            CaptureSpool.ack(context, qrisEvent)
            assertFalse(CaptureSpool.drain(context).any { it.key == qrisEvent.key })
            assertEquals("Candidate must not write to ledger before user review", before, runBlocking { db.ledger().currentEntries() })
        } finally {
            CaptureSpool.ack(context, qrisEvent)
            if (createdCandidateId.isNotBlank()) {
                runBlocking {
                    db.capture().candidate(createdCandidateId)?.let {
                        db.capture().put(it.copy(state = "DISMISSED", updatedAt = System.currentTimeMillis()))
                    }
                    noticeIds.forEach { db.capture().complete(it, "DISMISSED", System.currentTimeMillis()) }
                }
            }
        }
    }
}
