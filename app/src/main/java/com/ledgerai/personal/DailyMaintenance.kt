package com.ledgerai.personal

import android.content.Context
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

object DailyMaintenance {
    private val lock=Mutex()
    suspend fun run(context:Context,db:LedgerDatabase,today:LocalDate=LocalDate.now())=lock.withLock {
        val prefs=context.getSharedPreferences("settings",0)
        if(prefs.getString("lastMaintenanceDate",null)==today.toString())return@withLock
        ScheduledFinance.postDue(db,today)
        prefs.edit().putString("lastMaintenanceDate",today.toString()).apply()
    }
}
