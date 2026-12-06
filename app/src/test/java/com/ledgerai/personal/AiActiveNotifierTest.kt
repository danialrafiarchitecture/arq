package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class AiActiveNotifierTest {
    @Test
    fun channelIdNotificationIdAndActionConstantsMatchContract() {
        assertEquals("ai-active-popup", AiActiveNotifier.CHANNEL_ID)
        assertNotEquals("ai-task", AiActiveNotifier.CHANNEL_ID)
        assertEquals(7305, AiActiveNotifier.NOTIFICATION_ID)
        assertEquals("com.ledgerai.personal.ACTION_AI_STOP", AiActiveNotifier.ACTION_STOP)
    }

    @Test
    fun activeAiTaskHasExpectedDefaultsAndSupportsProgress() {
        val basic = ActiveAiTask(title = "Ask arq. thinking")
        assertEquals("Ask arq. thinking", basic.title)
        assertEquals("", basic.detail)
        assertEquals("", basic.modelName)
        assertNull(basic.progress)

        val detailed = basic.copy(
            detail = "Gemma 4 E2B · 2/4",
            modelName = "Gemma 4 E2B",
            progress = 2 to 4
        )
        assertEquals("Gemma 4 E2B · 2/4", detailed.detail)
        assertEquals("Gemma 4 E2B", detailed.modelName)
        assertEquals(2 to 4, detailed.progress)
    }

    @Test
    fun resolveProgressFormatsDeterminateAndIndeterminateStates() {
        assertEquals(Triple(0, 0, true), AiActiveNotifier.resolveProgress(null))
        assertEquals(Triple(0, 0, true), AiActiveNotifier.resolveProgress(0 to 0))
        assertEquals(Triple(4, 2, false), AiActiveNotifier.resolveProgress(2 to 4))
        assertEquals(Triple(4, 0, false), AiActiveNotifier.resolveProgress(-1 to 4))
        assertEquals(Triple(4, 4, false), AiActiveNotifier.resolveProgress(7 to 4))
    }

    @Test
    fun resolveDetailFallsBackWhenBlankAndTrimsOtherwise() {
        val fallback = "Stops automatically when finished"
        assertEquals(fallback, AiActiveNotifier.resolveDetail("", fallback))
        assertEquals(fallback, AiActiveNotifier.resolveDetail("   ", fallback))
        assertEquals("Gemma 4 E2B · Generating…", AiActiveNotifier.resolveDetail("  Gemma 4 E2B · Generating… ", fallback))
    }
}
