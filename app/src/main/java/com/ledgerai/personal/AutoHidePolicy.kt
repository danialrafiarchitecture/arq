package com.ledgerai.personal

object AutoHidePolicy {
    const val GRACE_MS = 10_000L

    fun shouldHideOnStart(currentlyHidden: Boolean, backgroundAtMs: Long, nowMs: Long): Boolean {
        if (currentlyHidden) return true
        if (backgroundAtMs <= 0L) return true
        return (nowMs - backgroundAtMs) >= GRACE_MS
    }
}
