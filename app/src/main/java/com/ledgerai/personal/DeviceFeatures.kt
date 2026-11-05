package com.ledgerai.personal

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import java.time.*

object ReminderPolicy {
    fun trackingDue(now:LocalDateTime,lastActivity:Long,lastNotice:Long,enabledAt:Long,zone:ZoneId=ZoneId.systemDefault()):Boolean {
        if(now.hour !in 6..21)return false
        val baseline=maxOf(lastActivity,lastNotice,enabledAt)
        return baseline>0 && now.atZone(zone).toInstant().toEpochMilli()-baseline>=6*60*60*1000L
    }
}
class BillReminderWorker(context:Context,params:WorkerParameters):CoroutineWorker(context,params) {
    override suspend fun doWork():Result {return try {
        val prefs=applicationContext.getSharedPreferences("settings",0)
        if(!prefs.getBoolean("reminders",false))return Result.success()
        val db=(applicationContext as LedgerApplication).db
        DailyMaintenance.run(applicationContext,db)
        if(Build.VERSION.SDK_INT>=33 && ContextCompat.checkSelfPermission(applicationContext,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return Result.success()
        val now=LocalDateTime.now();val today=now.toLocalDate();val dao=db.ledger()
        val manager=applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("bills-v2","Bill due dates",NotificationManager.IMPORTANCE_DEFAULT))
        manager.createNotificationChannel(NotificationChannel("tracking","Transaction check-ins",NotificationManager.IMPORTANCE_DEFAULT))
        fun notify(id:Int,channel:String,title:String,body:String,page:String) {
            val intent=Intent(applicationContext,MainActivity::class.java).putExtra("page",page)
            val pending=PendingIntent.getActivity(applicationContext,id,intent,PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val public=NotificationCompat.Builder(applicationContext,channel).setSmallIcon(R.drawable.ic_arq_foreground).setContentTitle("arq. reminder").setContentText("Unlock to review your ledger").build()
            manager.notify(id,NotificationCompat.Builder(applicationContext,channel).setSmallIcon(R.drawable.ic_arq_foreground).setContentTitle(title).setContentText(body).setStyle(NotificationCompat.BigTextStyle().bigText(body)).setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setPublicVersion(public).setContentIntent(pending).setAutoCancel(true).build())
        }
        val validIds=mutableSetOf<Int>()
        dao.activeBills().forEach {bill->
            Finance.occurrences(bill,today.plusDays(1)).filter {it>=today}.forEach {due->
                val key="bill-notice-${bill.id}-$due-$today";val id="${bill.id}-$due".hashCode();validIds.add(id)
                if(now.hour in 6..21 && !prefs.getBoolean(key,false)) {
                    notify(id,"bills-v2",if(due==today)"Due today: ${bill.name}" else "Due tomorrow: ${bill.name}","${bill.plan.takeIf {it.isNotBlank()}?.plus(" · ").orEmpty()}${Money.format(bill.amount)} · $due","Bills")
                    prefs.edit().putBoolean(key,true).apply()
                }
            }
        }
        manager.activeNotifications.filter {it.notification.channelId=="bills-v2" && it.id !in validIds}.forEach {manager.cancel(it.id)}
        val last=dao.currentEntries().filter {it.method!="monthly_account"}.maxOfOrNull {it.created}?:0L
        val enabledAt=prefs.getLong("remindersEnabledAt",0).let {if(it==0L){val started=System.currentTimeMillis();prefs.edit().putLong("remindersEnabledAt",started).apply();started}else it}
        if(ReminderPolicy.trackingDue(now,last,prefs.getLong("lastTrackingReminder",0),enabledAt)) {
            notify(102,"tracking","A quick money check-in","No new transaction recorded in the last six hours. Anything to add?","Transactions")
            prefs.edit().putLong("lastTrackingReminder",System.currentTimeMillis()).apply()
        }
        Result.success()
    } catch(e:Exception){Result.retry()}}
}
