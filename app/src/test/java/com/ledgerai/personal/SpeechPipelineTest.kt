package com.ledgerai.personal

import android.speech.SpeechRecognizer
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

class SpeechPipelineTest {
    private fun sineWavePcm(
        durationMs: Int,
        sampleRate: Int = 16_000,
        amplitude: Double = 10_000.0,
        freqHz: Double = 320.0
    ): ShortArray {
        val count = sampleRate * durationMs / 1000
        return ShortArray(count) { i ->
            (amplitude * sin(2.0 * PI * freqHz * i / sampleRate)).toInt().toShort()
        }
    }

    @Test
    fun cleanSpeechTrimsLeadingTrailingSilenceWithPadding() {
        val leadSilence = ShortArray(16_000) // 1.0s silence
        val speech = sineWavePcm(1_000, amplitude = 11_000.0)
        val tailSilence = ShortArray(16_000) // 1.0s silence
        val combined = leadSilence + speech + tailSilence

        val analysis = AudioSignalAnalyzer.analyze(combined, 16_000)
        assertTrue(analysis.hasSpeech)
        assertFalse(analysis.isExcessiveNoise)
        assertTrue(analysis.speechDurationMs in 850L..1200L)
        assertTrue(analysis.snrDb > 10f)
        // Trimmed output should be noticeably shorter than 3.0s (~1.0s speech + 0.6s total padding)
        assertTrue(analysis.trimmedPcm.size in 20_000..30_000)
    }

    @Test
    fun pureSilenceIsClassifiedAsNoSpeechNotExcessiveNoise() {
        val nearSilence = ShortArray(24_000) { i -> ((i % 5) - 2).toShort() }
        val analysis = AudioSignalAnalyzer.analyze(nearSilence, 16_000)
        assertFalse(analysis.hasSpeech)
        assertFalse(analysis.isExcessiveNoise)
    }

    @Test
    fun severeClippingOrHighFloorIsClassifiedAsExcessiveNoise() {
        val clipped = ShortArray(16_000) { i -> if (i % 2 == 0) 32_700 else -32_700 }
        val analysis = AudioSignalAnalyzer.analyze(clipped, 16_000)
        assertTrue(analysis.isExcessiveNoise)
        assertTrue(analysis.clippingRatio > 0.5f)
    }

    @Test
    fun softSpeechGetsGentleGainWithoutDistortingSilence() {
        val leadSilence = ShortArray(8_000)
        val quietSpeech = sineWavePcm(900, amplitude = 2_400.0)
        val tailSilence = ShortArray(8_000)
        val analysis = AudioSignalAnalyzer.analyze(leadSilence + quietSpeech + tailSilence, 16_000)
        assertTrue(analysis.hasSpeech)
        assertFalse(analysis.isExcessiveNoise)
        val peak = analysis.trimmedPcm.maxOf { kotlin.math.abs(it.toInt()) }
        assertTrue("Expected gain boost on soft speech, got peak=$peak", peak >= 15_000)
    }

    @Test
    fun wavEncodeAndDecodeRoundTripPreservesSamples() {
        val src = sineWavePcm(250, amplitude = 9_000.0)
        val wav = AudioSignalAnalyzer.encodeWav(src, 16_000)
        val tmp = File.createTempFile("arq-test-", ".wav")
        try {
            tmp.writeBytes(wav)
            val decoded = AudioSignalAnalyzer.readWavFloats(tmp)
            assertNotNull(decoded)
            val (floats, sr) = decoded!!
            assertEquals(16_000, sr)
            assertEquals(src.size, floats.size)
            assertEquals(src[100] / 32_768f, floats[100], 0.001f)
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun androidErrorCodesMapDistinctlyAndNeverFakeTooLoud() {
        assertEquals(SpeechErrorKind.NO_SPEECH_DETECTED, SpeechErrorClassifier.classify(SpeechRecognizer.ERROR_NO_MATCH))
        assertEquals(SpeechErrorKind.TIMEOUT, SpeechErrorClassifier.classify(SpeechRecognizer.ERROR_SPEECH_TIMEOUT))
        assertEquals(SpeechErrorKind.MIC_UNAVAILABLE, SpeechErrorClassifier.classify(SpeechRecognizer.ERROR_AUDIO))
        assertEquals(SpeechErrorKind.PERMISSION_DENIED, SpeechErrorClassifier.classify(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS))
    }

    @Test
    fun postProcessorStripsSpecialTokensAndFlagsHallucinations() {
        val (clean, uncertain) = AsrPostProcessor.sanitize("<|id|><|transcribe|> Tadi beli kopi Rp35.000 pakai GoPay  ", 2200L)
        assertEquals("Tadi beli kopi Rp35.000 pakai GoPay", clean)
        assertFalse(uncertain)

        val (hallucinationRemoved, hallucinationFlag) = AsrPostProcessor.sanitize("谢谢观看 <|endoftext|>", 1800L)
        assertEquals("", hallucinationRemoved)
        assertTrue(hallucinationFlag)

        val hotwords = AsrPostProcessor.defaultHotwords(listOf(Account(name = "Tabungan Nikah", type = "Bank")))
        assertTrue(hotwords.contains("Tabungan Nikah"))
        assertTrue(hotwords.contains("GoPay"))
        assertTrue(hotwords.contains("myBCA"))
    }
}
