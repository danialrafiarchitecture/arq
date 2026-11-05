package com.ledgerai.personal

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/** A few inexact wakeups per day, with WorkManager as a fallback. No resident service. */
object ReminderScheduler {
    private const val ACTION_CHECK="com.ledgerai.personal.CHECK_REMINDERS"
    private const val PERIODIC="reminders-periodic-v2"
    fun sync(context:Context) {
        val work=WorkManager.getInstance(context)
        work.cancelUniqueWork("bill-reminders") // Retire the old 15-minute poll.
        if(context.getSharedPreferences("settings",0).getBoolean("reminders",false)) {
            work.enqueueUniquePeriodicWork(PERIODIC,ExistingPeriodicWorkPolicy.KEEP,PeriodicWorkRequestBuilder<BillReminderWorker>(6,TimeUnit.HOURS).build())
            scheduleNext(context)
        } else {
            work.cancelUniqueWork(PERIODIC)
            alarm(context).cancel(pending(context))
        }
    }
    fun checkNow(context:Context) {
        WorkManager.getInstance(context).enqueueUniqueWork("reminders-check-now",ExistingWorkPolicy.REPLACE,OneTimeWorkRequestBuilder<BillReminderWorker>().build())
    }
    fun scheduleNext(context:Context,now:LocalDateTime=LocalDateTime.now()) {
        val today=now.toLocalDate()
        val next=listOf(6,12,18).map {today.atTime(it,0)}.firstOrNull {it.isAfter(now.plusMinutes(1))}?:today.plusDays(1).atTime(6,0)
        alarm(context).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),pending(context))
    }
    private fun alarm(context:Context)=context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private fun pending(context:Context)=PendingIntent.getBroadcast(context,941,Intent(context,ReminderReceiver::class.java).setAction(ACTION_CHECK),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    fun isCheck(action:String?)=action==ACTION_CHECK
}

class ReminderReceiver:BroadcastReceiver() {
    override fun onReceive(context:Context,intent:Intent) {
        if(ReminderScheduler.isCheck(intent.action)) {
            if(context.getSharedPreferences("settings",0).getBoolean("reminders",false)) {
                ReminderScheduler.scheduleNext(context)
                ReminderScheduler.checkNow(context)
            }
        } else if(intent.action in listOf(Intent.ACTION_BOOT_COMPLETED,Intent.ACTION_TIME_CHANGED,Intent.ACTION_TIMEZONE_CHANGED)) {
            ReminderScheduler.sync(context)
        }
    }
}
