package com.ledgerai.personal

import android.app.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.*

object AiActiveNotifier {
    const val CHANNEL_ID = "ai-active-popup"
    const val NOTIFICATION_ID = 7305
    const val ACTION_STOP = "com.ledgerai.personal.ACTION_AI_STOP"

    @Volatile
    private var stopCallback: (() -> Unit)? = null

    internal fun resolveDetail(detail: String, fallback: String): String =
        detail.trim().ifBlank { fallback }

    internal fun resolveProgress(progress: Pair<Int, Int>?): Triple<Int, Int, Boolean> {
        if (progress == null || progress.second <= 0) return Triple(0, 0, true)
        val total = progress.second
        val done = progress.first.coerceIn(0, total)
        return Triple(total, done, false)
    }

    fun ensureChannel(context: Context) {
        runCatching {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return@runCatching
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.arqText(R.string.aiux_task_channel),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun buildNotification(
        context: Context,
        title: String,
        detail: String,
        quickAsk: Boolean,
        progress: Pair<Int, Int>? = null
    ): Notification {
        val openIntent = if (quickAsk) {
            Intent(context, QuickAskActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        } else {
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val open = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = Intent(context, AiActiveStopReceiver::class.java).setAction(ACTION_STOP)
        val stop = PendingIntent.getBroadcast(
            context,
            NOTIFICATION_ID,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val (total, done, indeterminate) = resolveProgress(progress)
        val resolvedTitle = title.trim().ifBlank { context.arqText(R.string.aiux_task_title) }
        val resolvedDetail = resolveDetail(detail, context.arqText(R.string.aiux_task_body))
        return Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_arq_notification)
            .setContentTitle(resolvedTitle)
            .setContentText(resolvedDetail)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setProgress(total, done, indeterminate)
            .addAction(Notification.Action.Builder(null, context.arqText(R.string.aiux_task_stop), stop).build())
            .build()
    }

    fun show(
        context: Context,
        title: String,
        detail: String,
        quickAsk: Boolean = false,
        progress: Pair<Int, Int>? = null,
        onStop: (() -> Unit)? = null
    ) {
        runCatching {
            if (onStop != null) stopCallback = onStop
            ensureChannel(context)
            val manager = context.getSystemService(NotificationManager::class.java) ?: return@runCatching
            manager.notify(NOTIFICATION_ID, buildNotification(context, title, detail, quickAsk, progress))
        }
    }

    fun dismiss(context: Context) {
        runCatching {
            if (!AiTaskService.active()) {
                stopCallback = null
                context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
            }
        }
    }

    fun triggerStop(context: Context) {
        val cb = stopCallback
        stopCallback = null
        runCatching { cb?.invoke() }
        runCatching { AiTaskService.stopActive(context) }
        runCatching { context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID) }
    }
}

class AiActiveStopReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == AiActiveNotifier.ACTION_STOP) {
            AiActiveNotifier.triggerStop(context)
        }
    }
}

/** Only protects a user-started request. Never restarts work or runs at boot. */
class AiTaskService : Service() {
    companion object {
        const val LIMIT_MS = 120_000L
        private const val ID = AiActiveNotifier.NOTIFICATION_ID
        private var callback: (() -> Unit)? = null
        private var token = 0L
        @Volatile private var quickEntryPoint = false
        @Volatile private var taskLabel = ""
        @Volatile private var serviceRunning = false

        internal fun running() = serviceRunning

        @Synchronized
        private fun current(id: Long) = callback != null && id == token

        @Synchronized
        fun begin(
            context: Context,
            quickAsk: Boolean = false,
            label: String = "",
            cancel: () -> Unit
        ): Long {
            check(callback == null) { "Tunggu proses AI yang sedang berjalan" }
            token++
            callback = cancel
            quickEntryPoint = quickAsk
            taskLabel = label
            try {
                val intent = Intent(context, AiTaskService::class.java).putExtra("lease", token)
                context.startForegroundService(intent)
            } catch (e: Exception) {
                callback = null
                taskLabel = ""
                throw e
            }
            return token
        }

        @Synchronized
        fun finish(context: Context, id: Long) {
            if (id == token) {
                callback = null
                taskLabel = ""
                context.stopService(Intent(context, AiTaskService::class.java))
            }
        }

        @Synchronized
        fun stopActive(context: Context) {
            val cb = callback
            callback = null
            taskLabel = ""
            runCatching { cb?.invoke() }
            runCatching { context.stopService(Intent(context, AiTaskService::class.java)) }
        }

        @Synchronized
        fun active() = callback != null

        @Synchronized
        private fun cancelActive(id: Long) {
            if (id == token) {
                callback?.invoke()
                callback = null
                taskLabel = ""
            }
        }
    }

    private var ownedToken = token
    private val handler = Handler(Looper.getMainLooper())
    private var wake: PowerManager.WakeLock? = null
    private val expire = Runnable {
        cancelActive(ownedToken)
        stopSelf()
    }

    override fun onCreate() {
        super.onCreate()
        serviceRunning = true
        AiActiveNotifier.ensureChannel(this)
        val notification = taskNotification()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE)
        } else {
            startForeground(ID, notification)
        }
        // Android can deliver a queued start after its request has already been cancelled.
        if (!active()) {
            stopSelf()
            return
        }
        wake = (getSystemService(POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "arq:active-ai-request")
            .apply {
                setReferenceCounted(false)
                acquire(LIMIT_MS + 2000)
            }
        handler.postDelayed(expire, LIMIT_MS)
    }

    private fun taskNotification(): Notification = AiActiveNotifier.buildNotification(
        context = this,
        title = taskLabel.ifBlank { arqText(R.string.aiux_task_title) },
        detail = arqText(R.string.aiux_task_body),
        quickAsk = quickEntryPoint
    )

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP" || intent?.action == AiActiveNotifier.ACTION_STOP) {
            cancelActive(ownedToken)
            stopSelf()
        } else if (intent != null) {
            val lease = intent.getLongExtra("lease", ownedToken)
            if (!current(lease)) {
                stopSelf(startId)
                return START_NOT_STICKY
            }
            ownedToken = lease
            getSystemService(NotificationManager::class.java)?.notify(ID, taskNotification())
            handler.removeCallbacks(expire)
            handler.postDelayed(expire, LIMIT_MS)
            wake?.let {
                if (it.isHeld) it.release()
                it.acquire(LIMIT_MS + 2000)
            }
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int) {
        cancelActive(ownedToken)
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacks(expire)
        wake?.let { if (it.isHeld) it.release() }
        wake = null
        cancelActive(ownedToken)
        stopForeground(STOP_FOREGROUND_REMOVE)
        serviceRunning = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?) = null
}
