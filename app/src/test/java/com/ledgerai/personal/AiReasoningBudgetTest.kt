package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class AiReasoningBudgetTest {
    @Test fun existingThinkingPreferenceGetsFiniteBalancedBudgetByDefault() {
        val options=AiModelOptions()
        assertTrue(options.thinking)
        assertEquals(256,options.thinkingBudget())
        assertEquals(64,options.thinkingBudget(followup=true))
        assertEquals(8192,options.tokens) // Context size is NOT the reasoning allowance.
    }
    @Test fun deeperAnalysisIsStillBoundedAndInvalidPreferenceFallsBack() {
        assertEquals(AiReasoningProfile.BALANCED,AiReasoningProfile.from(null))
        assertEquals(AiReasoningProfile.BALANCED,AiReasoningProfile.from("unlimited"))
        val deep=AiModelOptions(reasoningProfile=AiReasoningProfile.DEEP)
        assertEquals(768,deep.thinkingBudget())
        assertEquals(192,deep.thinkingBudget(true))
    }
    @Test fun disablingThinkingWinsOverDepthSelection() {
        val options=AiModelOptions(thinking=false,reasoningProfile=AiReasoningProfile.DEEP)
        assertEquals(0,options.thinkingBudget())
        assertEquals(0,options.thinkingBudget(true))
    }
}
