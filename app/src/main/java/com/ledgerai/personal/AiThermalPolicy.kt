package com.ledgerai.personal

import android.os.PowerManager

/** Explicit short tasks may run warm; speculative automatic work stays more conservative. */
object AiThermalPolicy {
    fun allowsUserTask(status:Int)=status in PowerManager.THERMAL_STATUS_NONE until PowerManager.THERMAL_STATUS_SEVERE
    fun allowsAutomaticTask(status:Int)=status in PowerManager.THERMAL_STATUS_NONE until PowerManager.THERMAL_STATUS_MODERATE
}
