package com.ledgerai.personal

import android.os.PowerManager
import org.junit.Assert.*
import org.junit.Test

class AiThermalPolicyTest {
    @Test fun warmExplicitTaskIsAllowedButAutomaticWorkDefersAndOverheatingStopsBoth() {
        assertTrue(AiThermalPolicy.allowsUserTask(PowerManager.THERMAL_STATUS_MODERATE))
        assertFalse(AiThermalPolicy.allowsAutomaticTask(PowerManager.THERMAL_STATUS_MODERATE))
        for(status in PowerManager.THERMAL_STATUS_SEVERE..PowerManager.THERMAL_STATUS_SHUTDOWN) {
            assertFalse(AiThermalPolicy.allowsUserTask(status));assertFalse(AiThermalPolicy.allowsAutomaticTask(status))
        }
        assertTrue(AiThermalPolicy.allowsAutomaticTask(PowerManager.THERMAL_STATUS_LIGHT))
        assertFalse(AiThermalPolicy.allowsUserTask(-1))
    }
}
