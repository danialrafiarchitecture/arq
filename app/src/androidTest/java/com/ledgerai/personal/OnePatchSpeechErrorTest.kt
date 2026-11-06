package com.ledgerai.personal

import android.os.Build
import android.speech.SpeechRecognizer
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

/** No microphone capture: reproduce the real platform error callback that used to recurse. */
class OnePatchSpeechErrorTest {
    @Test fun installedLanguageProbeCompletesWithoutStartingMicrophone() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val context=instrumentation.targetContext
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        assumeTrue(Build.VERSION.SDK_INT>=33&&SpeechRecognizer.isOnDeviceRecognitionAvailable(context))
        val done=java.util.concurrent.CountDownLatch(1)
        var support:Boolean?=null
        lateinit var engine:AndroidOfflineSpeechEngine
        instrumentation.runOnMainSync {
            engine=AndroidOfflineSpeechEngine(context,onTranscript={fail("Probe must not transcribe")},onListening={assertFalse(it)},onError={fail("Probe must not begin recognition")})
            engine.checkLanguage("id-ID"){support=it;done.countDown()}
        }
        try {
            assertTrue("Provider did not finish support inspection",done.await(10,java.util.concurrent.TimeUnit.SECONDS))
            println("Offline id-ID installed: $support")
        } finally {instrumentation.runOnMainSync {engine.close()}}
    }

    @Test fun recognitionErrorsDispatchOnceAndClosedListenersIgnoreLateCallbacks() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val context=instrumentation.targetContext
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        assumeTrue(Build.VERSION.SDK_INT>=31&&SpeechRecognizer.isOnDeviceRecognitionAvailable(context))
        val errors=mutableListOf<Int>();val listening=mutableListOf<Boolean>()
        instrumentation.runOnMainSync {
            val engine=AndroidOfflineSpeechEngine(context,onTranscript={},onListening={listening+=it},onError={errors+=it})
            try {
                engine.listener.onError(SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE)
                engine.listener.onError(SpeechRecognizer.ERROR_NO_MATCH)
                assertEquals(listOf(SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE,SpeechRecognizer.ERROR_NO_MATCH),errors)
                assertEquals(listOf(false,false),listening)
                engine.close()
                engine.listener.onError(SpeechRecognizer.ERROR_CLIENT)
                assertEquals(2,errors.size)
            } finally {engine.close()}
        }
    }
}
