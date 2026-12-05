package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class AutoHidePolicyTest {
    @Test fun coldStartAndTenSecondGraceTimerWorkCorrectly() {
        // Cold start (no prior background timestamp) hides immediately
        assertTrue(AutoHidePolicy.shouldHideOnStart(currentlyHidden = false, backgroundAtMs = 0L, nowMs = 50_000L))
        // Already hidden stays hidden
        assertTrue(AutoHidePolicy.shouldHideOnStart(currentlyHidden = true, backgroundAtMs = 49_000L, nowMs = 50_000L))
        // Returning within 10 seconds keeps nominals visible
        assertFalse(AutoHidePolicy.shouldHideOnStart(currentlyHidden = false, backgroundAtMs = 41_000L, nowMs = 50_000L))
        assertFalse(AutoHidePolicy.shouldHideOnStart(currentlyHidden = false, backgroundAtMs = 40_001L, nowMs = 50_000L))
        // Returning at or after 10 seconds auto-hides nominals
        assertTrue(AutoHidePolicy.shouldHideOnStart(currentlyHidden = false, backgroundAtMs = 40_000L, nowMs = 50_000L))
        assertTrue(AutoHidePolicy.shouldHideOnStart(currentlyHidden = false, backgroundAtMs = 20_000L, nowMs = 50_000L))
    }
}
