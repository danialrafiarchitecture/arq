package com.ledgerai.personal

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.*

/** Only protects a user-started request. Never restarts work or runs at boot. */
class AiTaskService:Service() {
    companion object {
        const val LIMIT_MS=120_000L
        private const val ID=7305
        private var callback:(()->Unit)?=null
        private var token=0L
        @Volatile private var quickEntryPoint=false
        @Volatile private var serviceRunning=false
        internal fun running()=serviceRunning
        @Synchronized private fun current(id:Long)=callback!=null&&id==token
        @Synchronized fun begin(context:Context,quickAsk:Boolean=false,cancel:()->Unit):Long {
            check(callback==null){"Tunggu proses AI yang sedang berjalan"}
            token++;callback=cancel;quickEntryPoint=quickAsk
            try {val intent=Intent(context,AiTaskService::class.java).putExtra("lease",token);context.startForegroundService(intent)}
            catch(e:Exception){callback=null;throw e}
            return token
        }
        @Synchronized fun finish(context:Context,id:Long){if(id==token){callback=null;context.stopService(Intent(context,AiTaskService::class.java))}}
        @Synchronized fun active()=callback!=null
        @Synchronized private fun cancelActive(id:Long){if(id==token){callback?.invoke();callback=null}}
    }
    private var ownedToken=token
    private val handler=Handler(Looper.getMainLooper())
    private var wake:PowerManager.WakeLock?=null
    private val expire=Runnable {cancelActive(ownedToken);stopSelf()}
    override fun onCreate() {
        super.onCreate()
        serviceRunning=true
        val manager=getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("ai-task",arqText(R.string.aiux_task_channel),NotificationManager.IMPORTANCE_LOW).apply {setShowBadge(false);lockscreenVisibility=Notification.VISIBILITY_PRIVATE})
        val notification=taskNotification()
        if(Build.VERSION.SDK_INT>=34)startForeground(ID,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE)else startForeground(ID,notification)
        // Android can deliver a queued start after its request has already been cancelled.
        if(!active()){stopSelf();return}
        wake=(getSystemService(POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"arq:active-ai-request").apply {setReferenceCounted(false);acquire(LIMIT_MS+2000)}
        handler.postDelayed(expire,LIMIT_MS)
    }
    private fun taskNotification():Notification {
        val stop=PendingIntent.getService(this,0,Intent(this,AiTaskService::class.java).setAction("STOP"),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val intent=if(quickEntryPoint)Intent(this,QuickAskActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)else Intent(this,MainActivity::class.java)
        val open=PendingIntent.getActivity(this,ID,intent,PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return Notification.Builder(this,"ai-task").setSmallIcon(R.drawable.ic_arq_notification).setContentTitle(arqText(R.string.aiux_task_title))
            .setContentText(arqText(R.string.aiux_task_body)).setContentIntent(open).setOngoing(true).setVisibility(Notification.VISIBILITY_PRIVATE)
            .addAction(Notification.Action.Builder(null,arqText(R.string.aiux_task_stop),stop).build()).build()
    }
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        if(intent?.action=="STOP"){cancelActive(ownedToken);stopSelf()}
        else if(intent!=null){val lease=intent.getLongExtra("lease",ownedToken);if(!current(lease)){stopSelf(startId);return START_NOT_STICKY};ownedToken=lease;getSystemService(NotificationManager::class.java).notify(ID,taskNotification());handler.removeCallbacks(expire);handler.postDelayed(expire,LIMIT_MS);wake?.let {if(it.isHeld)it.release();it.acquire(LIMIT_MS+2000)}}
        return START_NOT_STICKY
    }
    override fun onTimeout(startId:Int){cancelActive(ownedToken);stopSelf()}
    override fun onDestroy(){handler.removeCallbacks(expire);wake?.let {if(it.isHeld)it.release()};wake=null;cancelActive(ownedToken);stopForeground(STOP_FOREGROUND_REMOVE);serviceRunning=false;super.onDestroy()}
    override fun onBind(intent:Intent?)=null
}
