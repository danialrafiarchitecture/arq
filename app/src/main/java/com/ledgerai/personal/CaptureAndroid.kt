package com.ledgerai.personal

import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.*
import java.io.File
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

object CaptureSources {
    // IDs verified against publisher Google Play listings; notification formats remain experimental.
    val known = linkedMapOf(
        "com.gojek.gopay" to "GoPay",
        "com.gojek.app" to "Gojek",
        "com.jago.digitalBanking" to "Bank Jago",
        "com.bca" to "BCA mobile",
        "com.bca.mybca.omni.android" to "myBCA",
        "id.bmri.livin" to "Livin’ by Mandiri",
        "id.bni.wondr" to "wondr by BNI",
        "id.dana" to "DANA",
        "com.shopeepay.id" to "ShopeePay",
        "id.co.bri.brimo" to "BRImo",
        "ovo.id" to "OVO",
        "id.co.bankbkemobile.digitalbank" to "SeaBank",
        "com.bcadigital.blu" to "blu by BCA",
        "com.btpn.dc" to "Jenius"
    )

    fun label(source: String) = known[source] ?: source

    fun installed(context: Context): Map<String, String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        val apps = context.packageManager.queryIntentActivities(intent, 0)
        val observed = apps
            .map { it.activityInfo.packageName to it.loadLabel(context.packageManager).toString() }
            .filter { it.first != context.packageName && (it.first in known || Regex("(?i)brimo|\\bovo\\b|mybca|seabank|\\bblu\\b|jenius").containsMatchIn(it.second)) }
            .toMap()
        return observed.toSortedMap(compareBy { observed[it] })
    }

    fun granted(context: Context) = context.getSystemService(NotificationManager::class.java)
        .isNotificationListenerAccessGranted(ComponentName(context, AutoCaptureService::class.java))

    fun enabled(context: Context) = context.getSharedPreferences("settings", 0).getBoolean("autoCapture", false)

    fun selected(context: Context, source: String) =
        source != context.packageName &&
            enabled(context) &&
            source in context.getSharedPreferences("settings", 0).getStringSet("captureSources", emptySet()).orEmpty()

    fun requestAccess(context: Context) {
        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

object CaptureRoutes {
    const val EXTRA = "arq.notice.id"
    fun target(intent: Intent?): String? =
        intent?.getStringExtra(EXTRA)?.takeIf { it.length <= 180 && Regex("[A-Za-z0-9:_-]+").matches(it) }

    fun intent(context: Context, id: String) =
        Intent(context, MainActivity::class.java)
            .setAction("com.ledgerai.personal.REVIEW_NOTICE")
            .setData(android.net.Uri.Builder().scheme("arq-internal").authority("notice").appendPath(id).build())
            .putExtra(EXTRA, id)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
}

object CaptureNotifications {
    const val CHANNEL = "auto-capture-v1"
    fun cancel(context: Context, id: String) {
        context.getSystemService(NotificationManager::class.java).cancel("capture:$id", 0)
    }

    suspend fun concealed(context: Context, source: String) {
        val dao = (context.applicationContext as LedgerApplication).db.capture()
        val id = "capture-blocked:${CaptureHash.of(source)}"
        val now = System.currentTimeMillis()
        val old = dao.notice(id)
        if (old != null && now - old.updatedAt < 24 * 60 * 60 * 1000L) return
        val n = AppNotice(
            id,
            "CAPTURE_BLOCKED",
            source,
            title = "Notification content hidden",
            message = "Android concealed notification content. Check the source app and record manually; no transaction was created.",
            state = "BLOCKED",
            createdAt = old?.createdAt ?: now,
            updatedAt = now
        )
        dao.put(n)
        publishConcealed(context, n)
    }

    suspend fun publishConcealed(context: Context, n: AppNotice) {
        if (n.completedAt > 0 || n.systemPostedState == "BLOCKED") return
        val prefs = context.getSharedPreferences("settings", 0)
        if (!prefs.getBoolean("captureSystemNotifications", true)) return
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "arq. Auto Capture", NotificationManager.IMPORTANCE_DEFAULT))
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled() || manager.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE) return
        val pending = PendingIntent.getActivity(context, 0, CaptureRoutes.intent(context, n.id), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        manager.notify(
            n.id,
            0,
            NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_arq_notification)
                .setContentTitle("arq.")
                .setContentText(context.arqText(R.string.capture_content_hidden))
                .setContentIntent(pending)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .build()
        )
        (context.applicationContext as LedgerApplication).db.capture().delivered(n.id, "BLOCKED", n.state)
    }

    suspend fun publish(context: Context, id: String) {
        val db = (context.applicationContext as LedgerApplication).db
        val repo = CaptureRepository(db)
        val c = repo.resolve(id) ?: return
        val notice = repo.dao.notice("capture:${c.id}") ?: return
        if ((notice.completedAt > 0 && (c.state != "SAVED" || System.currentTimeMillis() - notice.completedAt >= NOTICE_RETENTION_MS)) || c.state in listOf("REJECTED", "AI_FILTERED_PROMO")) {
            cancel(context, c.id)
            return
        }
        val prefs = context.getSharedPreferences("settings", 0)
        if (!prefs.getBoolean("captureSystemNotifications", true)) return
        if (c.state == "SAVED" && !prefs.getBoolean("captureSavedNotifications", true)) {
            cancel(context, c.id)
            return
        }
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "arq. Auto Capture", NotificationManager.IMPORTANCE_DEFAULT))
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled() || manager.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE) return
        val pending = PendingIntent.getActivity(context, 0, CaptureRoutes.intent(context, notice.id), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val generic = context.arqText(if (c.state == "SAVED") R.string.capture_saved else R.string.capture_detected)
        val row = if (c.entryId.isNotBlank()) db.ledger().entry(c.entryId)?.takeUnless { it.deleted } ?: return else repo.entry(c)
        val privacy = if (prefs.getBoolean("lock", true)) "Generic" else prefs.getString("capturePrivacy", "Generic")
        val body = when (privacy) {
            "Full" -> "${DisplayMoney.format(row.amount)} · ${row.merchant}\n${repo.dao.evidenceFor(c.id).map { CaptureSources.label(it.source) }.distinct().joinToString(" · ")}"
            "Amount & merchant" -> "${DisplayMoney.format(row.amount)} · ${row.merchant}"
            else -> context.arqText(R.string.capture_open_review)
        }
        val public = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_arq_notification)
            .setContentTitle("arq.")
            .setContentText(context.arqText(R.string.capture_private_notice))
            .build()
        val delivery = "${c.state}:${c.version}"
        val alreadyDelivered = notice.systemPostedState.substringBefore(':') == c.state
        if (alreadyDelivered && manager.activeNotifications.none { it.tag == "capture:${c.id}" }) return
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_arq_notification)
            .setContentTitle(generic)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pending)
            .addAction(0, context.arqText(if (c.state == "SAVED") R.string.capture_view else R.string.capture_review), pending)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .apply {
                if (notice.completedAt > 0) {
                    setTimeoutAfter((NOTICE_RETENTION_MS - (System.currentTimeMillis() - notice.completedAt)).coerceAtLeast(1))
                }
            }
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(public)
            .build()
        manager.notify("capture:${c.id}", 0, n)
        repo.dao.delivered(notice.id, delivery, notice.state)
    }
}

internal object CaptureExtractor {
    fun extract(sbn: StatusBarNotification): CapturedEvent {
        val extras = sbn.notification.extras
        fun clean(cs: CharSequence?) = cs?.toString()?.trim().orEmpty()
        val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.map { clean(it) }
            ?.filter { it.isNotBlank() }
            .orEmpty()

        val (title, body) = extractText(
            titleBig = clean(extras.getCharSequence(Notification.EXTRA_TITLE_BIG)),
            title = clean(extras.getCharSequence(Notification.EXTRA_TITLE)),
            subText = clean(extras.getCharSequence(Notification.EXTRA_SUB_TEXT)),
            bigText = clean(extras.getCharSequence(Notification.EXTRA_BIG_TEXT)),
            text = clean(extras.getCharSequence(Notification.EXTRA_TEXT)),
            infoText = clean(extras.getCharSequence(Notification.EXTRA_INFO_TEXT)),
            lines = lines
        )
        return CapturedEvent(sbn.packageName, CaptureHash.of(sbn.key), sbn.postTime, title, body)
    }

    internal fun extractText(
        titleBig: String,
        title: String,
        subText: String,
        bigText: String,
        text: String,
        infoText: String,
        lines: List<String>
    ): Pair<String, String> {
        fun cleanEllipsis(s: String) = s.trim().removeSuffix("…").removeSuffix("...").trim()
        fun containsFolded(container: String, candidate: String): Boolean {
            val probe = cleanEllipsis(candidate)
            if (probe.isBlank()) return true
            return container.contains(probe, ignoreCase = true)
        }

        val titleParts = buildList {
            if (titleBig.isNotBlank()) add(titleBig)
            if (title.isNotBlank() && none { containsFolded(it, title) }) add(title)
            if (subText.isNotBlank() && none { containsFolded(it, subText) }) add(subText)
        }
        val finalTitle = titleParts.joinToString(" · ").take(512)

        val candidates = buildList {
            if (bigText.isNotBlank()) {
                add(bigText)
                if (text.isNotBlank() && !containsFolded(bigText, text)) add(text)
            } else if (text.isNotBlank()) {
                add(text)
            }
            if (infoText.isNotBlank()) add(infoText)
            val joinedLines = lines.map { it.trim() }.filter { it.isNotBlank() }.distinct().joinToString(" ; ")
            if (joinedLines.isNotBlank()) add(joinedLines)
        }

        val body = buildList {
            for (part in candidates) {
                if (none { containsFolded(it, part) }) add(part)
            }
        }.joinToString(" · ").take(3584)

        return finalTitle to body
    }
}

/**
 * Durable encrypted local notification event spool using SQLCipher Vault key + AES-256-GCM.
 * Survives process interruption without requiring a Room schema bump; rejects OTP/PIN content before write.
 */
internal object CaptureSpool {
    private val json = Gson()
    private val type = object : TypeToken<List<CapturedEvent>>() {}.type
    private val fileLock = Any()
    private val sensitive = Regex("(?i)\\b(otp|one.time.password|verification code|kode (?:verifikasi|otp|keamanan)|security code|password|kata sandi|pin|cvv|cvc)\\b")
    private var cachedKey: SecretKeySpec? = null

    private fun spoolFile(context: Context) = File(context.noBackupFilesDir, "capture-spool.enc")

    private fun keySpecLocked(context: Context): SecretKeySpec =
        cachedKey ?: SecretKeySpec(Vault.key(context), "AES").also { cachedKey = it }

    fun enqueue(context: Context, event: CapturedEvent) {
        val merged = "${event.title} ${event.text}"
        if (merged.isBlank() || sensitive.containsMatchIn(merged) || merged.contains("content hidden", true)) return
        synchronized(fileLock) {
            val current = readLocked(context).toMutableList()
            val idKey = "${event.source}|${event.key}|${event.posted}"
            if (current.none { "${it.source}|${it.key}|${it.posted}" == idKey }) {
                current.add(event)
                while (current.size > 128) current.removeAt(0)
                writeLocked(context, current)
            }
        }
    }

    fun drain(context: Context): List<CapturedEvent> = synchronized(fileLock) {
        readLocked(context)
    }

    fun ack(context: Context, event: CapturedEvent) {
        synchronized(fileLock) {
            val remaining = readLocked(context).filterNot {
                it.source == event.source && it.key == event.key && it.posted == event.posted
            }
            writeLocked(context, remaining)
        }
    }

    private fun readLocked(context: Context): List<CapturedEvent> = runCatching {
        val file = spoolFile(context)
        if (!file.isFile) return@runCatching emptyList()
        val raw = file.readBytes()
        if (raw.size < 13) return@runCatching emptyList()
        val iv = raw.copyOfRange(0, 12)
        val ciphertext = raw.copyOfRange(12, raw.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, keySpecLocked(context), GCMParameterSpec(128, iv))
        val plaintext = String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        json.fromJson<List<CapturedEvent>>(plaintext, type).orEmpty()
    }.getOrDefault(emptyList())

    private fun writeLocked(context: Context, rows: List<CapturedEvent>) = runCatching {
        val file = spoolFile(context)
        if (rows.isEmpty()) {
            file.delete()
            return@runCatching
        }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, keySpecLocked(context), GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(json.toJson(rows).toByteArray(Charsets.UTF_8))
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeBytes(iv + encrypted)
        if (!tmp.renameTo(file)) {
            file.writeBytes(iv + encrypted)
            tmp.delete()
        }
    }
}

class AutoCaptureService : NotificationListenerService() {
    companion object {
        @Volatile var connected = false
            private set
    }

    override fun onListenerConnected() {
        connected = true
        getSharedPreferences("settings", 0).edit().putLong("captureConnectedAt", System.currentTimeMillis()).apply()
        if (CaptureSources.enabled(this) && CaptureSources.granted(this)) {
            CaptureRecovery.enqueue(this)
            runCatching {
                activeNotifications?.sortedBy { it.postTime }?.forEach { onNotificationPosted(it) }
            }
        }
    }

    override fun onListenerDisconnected() {
        connected = false
        getSharedPreferences("settings", 0).edit().putLong("captureDisconnectedAt", System.currentTimeMillis()).apply()
        CaptureRecovery.rebind(this)
    }

    override fun onDestroy() {
        connected = false
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null || !CaptureSources.selected(this, sbn.packageName) || sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        CaptureDispatch.submit(applicationContext, CaptureExtractor.extract(sbn))
    }
}

/** A captured callback is independent of the listener instance. Process death can still
 * interrupt a pre-commit event; encrypted CaptureSpool and activeNotifications replay recover eligible events. */
private object CaptureDispatch {
    private val lane = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val queue = kotlinx.coroutines.channels.Channel<CapturedEventContext>(capacity = 64)

    private data class CapturedEventContext(val context: Context, val event: CapturedEvent)

    init {
        lane.launch {
            for ((context, event) in queue) {
                CaptureSpool.enqueue(context, event)
                process(context, event)
            }
        }
    }

    fun submit(context: Context, event: CapturedEvent) {
        val prefs = context.getSharedPreferences("settings", 0)
        prefs.edit()
            .putLong("captureLastCallbackAt", System.currentTimeMillis())
            .putString("captureLastSource", CaptureSources.label(event.source))
            .apply()
        if (queue.trySend(CapturedEventContext(context, event)).isFailure) {
            lane.launch { CaptureSpool.enqueue(context, event) }
            prefs.edit().putString("captureOutcome", "Queue full").putString("captureError", "Processing needs attention").apply()
            CaptureRecovery.enqueue(context)
        }
    }

    suspend fun process(context: Context, event: CapturedEvent) {
        val prefs = context.getSharedPreferences("settings", 0)
        try {
            if (!CaptureSources.selected(context, event.source) || !CaptureSources.granted(context)) {
                CaptureSpool.ack(context, event)
                return
            }
            val body = event.text
            if (body.contains("sensitive", true) && body.contains("hidden", true) ||
                body.contains("sensitif", true) && body.contains("disembunyikan", true)
            ) {
                prefs.edit().putLong("captureContentHiddenAt", System.currentTimeMillis()).putString("captureOutcome", "Android concealed content").apply()
                CaptureNotifications.concealed(context, event.source)
                CaptureSpool.ack(context, event)
                return
            }
            val repo = CaptureRepository((context.applicationContext as LedgerApplication).db)
            val result = repo.ingestWithOutcome(event, allowUnmappedSelected = true)
            prefs.edit().putString("captureOutcome", result.outcome).apply()
            CaptureSpool.ack(context, event)
            val candidate = result.candidate ?: return
            CaptureAiMetaStore.recordRawText(context, candidate.id, event)
            if (result.outcome.startsWith("Duplicate")) {
                CaptureNotifications.publish(context, candidate.id)
                return
            }
            prefs.edit().putLong("captureLastEventAt", System.currentTimeMillis()).remove("captureError").apply()
            if (prefs.getString("captureMode", "Manual Review") == "Smart Auto") {
                val work = OneTimeWorkRequestBuilder<CaptureSettleWorker>()
                    .setInputData(workDataOf("id" to candidate.id))
                    .setInitialDelay(12, TimeUnit.SECONDS)
                    .build()
                WorkManager.getInstance(context).enqueueUniqueWork("capture-${candidate.id}", ExistingWorkPolicy.REPLACE, work)
            }
            CaptureNotifications.publish(context, candidate.id)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            prefs.edit().putString("captureOutcome", "Processing failed").putString("captureError", "Processing needs attention").apply()
        }
    }
}

class CaptureSettleWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (!CaptureSources.enabled(applicationContext) || !CaptureSources.granted(applicationContext)) return Result.success()
        val prefs = applicationContext.getSharedPreferences("settings", 0)
        if (prefs.getString("captureMode", "Manual Review") != "Smart Auto") return Result.success()
        return try {
            val db = (applicationContext as LedgerApplication).db
            val id = inputData.getString("id") ?: return Result.success()
            val saved = CaptureTransactionWriter.commitAutomatic(db, id) {
                CaptureSources.enabled(applicationContext) &&
                    CaptureSources.granted(applicationContext) &&
                    prefs.getString("captureMode", "Manual Review") == "Smart Auto"
            }
            if (saved) CaptureNotifications.publish(applicationContext, id)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success() // Keep the durable review item; never retry a debit blindly.
        }
    }
}

object CaptureRecovery {
    fun enqueue(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            "capture-outbox",
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<CaptureRecoveryWorker>().build()
        )
    }

    /** Lifecycle events only: no timer, polling loop, battery exemption or resident foreground service. */
    @Synchronized
    fun rebind(context: Context, explicit: Boolean = false) {
        if (!CaptureSources.enabled(context) || !CaptureSources.granted(context) || AutoCaptureService.connected) return
        val prefs = context.getSharedPreferences("settings", 0)
        val now = System.currentTimeMillis()
        val last = prefs.getLong("captureRebindAt", 0)
        if (!explicit && now >= last && now - last < 60_000) return
        prefs.edit().putLong("captureRebindAt", now).apply()
        runCatching { NotificationListenerService.requestRebind(ComponentName(context, AutoCaptureService::class.java)) }
    }
}

class CaptureLifecycleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in listOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED)) return
        if (CaptureSources.enabled(context)) {
            CaptureRecovery.rebind(context)
            CaptureRecovery.enqueue(context)
        }
    }
}

class CaptureRecoveryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        val appDb = (applicationContext as LedgerApplication).db
        val repo = CaptureRepository(appDb)
        if (CaptureSources.enabled(applicationContext) && CaptureSources.granted(applicationContext)) {
            CaptureSpool.drain(applicationContext).forEach { event ->
                if (CaptureSources.selected(applicationContext, event.source)) {
                    val result = repo.ingestWithOutcome(event, allowUnmappedSelected = true)
                    CaptureSpool.ack(applicationContext, event)
                    result.candidate?.let {
                        CaptureAiMetaStore.recordRawText(applicationContext, it.id, event)
                        CaptureNotifications.publish(applicationContext, it.id)
                    }
                } else {
                    CaptureSpool.ack(applicationContext, event)
                }
            }
        }
        val now = System.currentTimeMillis()
        repo.dao.completeResolvedBills(now)
        var offset = 0
        do {
            val rows = repo.dao.deliveryPage(100, offset, now - NOTICE_RETENTION_MS)
            rows.forEach {
                if (it.category == "AUTO_CAPTURE") CaptureNotifications.publish(applicationContext, it.target)
                else if (it.category == "CAPTURE_BLOCKED") CaptureNotifications.publishConcealed(applicationContext, it)
            }
            offset += rows.size
        } while (rows.size == 100 && offset < 10000)
        Result.success()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        Result.retry()
    }
}
