package com.ledgerai.personal

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone

data class CalendarEventPayload(
    val syncTag: String,
    val title: String,
    val description: String,
    val dueDate: LocalDate,
    val billId: String
)

data class CalendarSyncResult(
    val ok: Boolean,
    val syncedCount: Int = 0,
    val removedCount: Int = 0,
    val message: String = ""
)

object AndroidCalendarSync {
    const val PREF_ENABLED = "calendarSyncEnabled"
    const val PREF_SHOW_DETAILS = "calendarSyncDetails"
    const val PREF_LAST_SYNC = "calendarLastSyncAt"
    private const val ACCOUNT_NAME = "arq.local"
    private const val CALENDAR_NAME = "arq."
    private const val TAG_PREFIX = "[arq-bill:"

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences("settings", 0).getBoolean(PREF_ENABLED, false)

    fun showDetails(context: Context): Boolean =
        context.getSharedPreferences("settings", 0).getBoolean(PREF_SHOW_DETAILS, false)

    fun buildEventPayloads(
        bills: List<Bill>,
        showDetails: Boolean,
        language: String,
        horizonMonths: Long = 6L,
        today: LocalDate = LocalDate.now()
    ): List<CalendarEventPayload> {
        val english = language == "en"
        val end = today.plusMonths(horizonMonths)
        val payloads = mutableListOf<CalendarEventPayload>()
        bills.filter { it.status == "Active" }.forEach { bill ->
            val dates = Finance.occurrences(bill, end).filter { !it.isBefore(today.minusDays(7)) }
            dates.forEach { due ->
                val tag = "$TAG_PREFIX${bill.id}:$due]"
                val title = if (showDetails) {
                    "${bill.name} · ${DisplayMoney.format(bill.amount)}"
                } else {
                    if (english) "Bill due · arq." else "Tagihan jatuh tempo · arq."
                }
                val description = buildString {
                    if (showDetails) {
                        append(if (english) "Scheduled payment via arq." else "Jadwal pembayaran dari arq.")
                        append('\n')
                    } else {
                        append(if (english) "Open arq. to view bill details." else "Buka arq. untuk melihat detail tagihan.")
                        append('\n')
                    }
                    append(tag)
                }
                payloads += CalendarEventPayload(
                    syncTag = tag,
                    title = title,
                    description = description,
                    dueDate = due,
                    billId = bill.id
                )
            }
        }
        return payloads.distinctBy { it.syncTag }
    }

    suspend fun syncIfEnabled(context: Context, bills: List<Bill>) {
        if (!isEnabled(context) || !hasPermission(context)) return
        syncNow(context, bills, showDetails(context), UiCopy.language)
    }

    suspend fun syncNow(
        context: Context,
        bills: List<Bill>,
        showDetails: Boolean = showDetails(context),
        language: String = UiCopy.language
    ): CalendarSyncResult = withContext(Dispatchers.IO) {
        if (!hasPermission(context)) {
            return@withContext CalendarSyncResult(
                ok = false,
                message = if (language == "en") "Calendar permission is required." else "Izin kalender diperlukan."
            )
        }
        runCatching {
            val calendarId = ensureArqCalendarId(context)
                ?: return@withContext CalendarSyncResult(
                    ok = false,
                    message = if (language == "en") "No writable local calendar available on this device." else "Kalender lokal perangkat tidak tersedia."
                )
            val payloads = buildEventPayloads(bills, showDetails, language)
            val existing = queryArqEvents(context, calendarId)
            val desiredTags = payloads.map { it.syncTag }.toSet()
            var removed = 0
            existing.forEach { (tag, eventId) ->
                if (tag !in desiredTags) {
                    val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
                    removed += context.contentResolver.delete(uri, null, null)
                }
            }
            var synced = 0
            val tz = TimeZone.getDefault().id
            payloads.forEach { item ->
                val startMillis = item.dueDate.atTime(9, 0)
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
                val endMillis = startMillis + 3_600_000L
                val values = ContentValues().apply {
                    put(CalendarContract.Events.CALENDAR_ID, calendarId)
                    put(CalendarContract.Events.TITLE, item.title)
                    put(CalendarContract.Events.DESCRIPTION, item.description)
                    put(CalendarContract.Events.DTSTART, startMillis)
                    put(CalendarContract.Events.DTEND, endMillis)
                    put(CalendarContract.Events.EVENT_TIMEZONE, tz)
                    put(CalendarContract.Events.HAS_ALARM, 1)
                }
                val existingId = existing[item.syncTag]
                if (existingId != null) {
                    val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, existingId)
                    context.contentResolver.update(uri, values, null, null)
                } else {
                    context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
                }
                synced++
            }
            context.getSharedPreferences("settings", 0).edit()
                .putLong(PREF_LAST_SYNC, System.currentTimeMillis())
                .apply()
            CalendarSyncResult(ok = true, syncedCount = synced, removedCount = removed)
        }.getOrElse { e ->
            CalendarSyncResult(ok = false, message = e.message.orEmpty())
        }
    }

    suspend fun clearSyncedEvents(context: Context): Int = withContext(Dispatchers.IO) {
        if (!hasPermission(context)) return@withContext 0
        runCatching {
            val calendarId = findArqCalendarId(context) ?: return@withContext 0
            val existing = queryArqEvents(context, calendarId)
            var removed = 0
            existing.values.forEach { eventId ->
                val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
                removed += context.contentResolver.delete(uri, null, null)
            }
            removed
        }.getOrDefault(0)
    }

    private fun findArqCalendarId(context: Context): Long? {
        val projection = arrayOf(CalendarContract.Calendars._ID)
        val selection = "${CalendarContract.Calendars.ACCOUNT_NAME} = ? AND ${CalendarContract.Calendars.ACCOUNT_TYPE} = ?"
        val args = arrayOf(ACCOUNT_NAME, CalendarContract.ACCOUNT_TYPE_LOCAL)
        context.contentResolver.query(CalendarContract.Calendars.CONTENT_URI, projection, selection, args, null)?.use { cursor ->
            if (cursor.moveToFirst()) return cursor.getLong(0)
        }
        return null
    }

    private fun ensureArqCalendarId(context: Context): Long? {
        findArqCalendarId(context)?.let { return it }
        val values = ContentValues().apply {
            put(CalendarContract.Calendars.ACCOUNT_NAME, ACCOUNT_NAME)
            put(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
            put(CalendarContract.Calendars.NAME, CALENDAR_NAME)
            put(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, CALENDAR_NAME)
            put(CalendarContract.Calendars.CALENDAR_COLOR, 0xFFFBD102.toInt())
            put(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL, CalendarContract.Calendars.CAL_ACCESS_OWNER)
            put(CalendarContract.Calendars.OWNER_ACCOUNT, ACCOUNT_NAME)
            put(CalendarContract.Calendars.VISIBLE, 1)
            put(CalendarContract.Calendars.SYNC_EVENTS, 1)
            put(CalendarContract.Calendars.CALENDAR_TIME_ZONE, TimeZone.getDefault().id)
        }
        val uri = CalendarContract.Calendars.CONTENT_URI.buildUpon()
            .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
            .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_NAME, ACCOUNT_NAME)
            .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
            .build()
        val inserted = context.contentResolver.insert(uri, values) ?: return null
        return ContentUris.parseId(inserted)
    }

    private fun queryArqEvents(context: Context, calendarId: Long): Map<String, Long> {
        val map = mutableMapOf<String, Long>()
        val projection = arrayOf(CalendarContract.Events._ID, CalendarContract.Events.DESCRIPTION)
        val selection = "${CalendarContract.Events.CALENDAR_ID} = ? AND ${CalendarContract.Events.DELETED} = 0"
        val args = arrayOf(calendarId.toString())
        context.contentResolver.query(CalendarContract.Events.CONTENT_URI, projection, selection, args, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getLong(0)
                val desc = cursor.getString(1).orEmpty()
                val start = desc.indexOf(TAG_PREFIX)
                if (start >= 0) {
                    val end = desc.indexOf(']', start)
                    if (end > start) {
                        map[desc.substring(start, end + 1)] = id
                    }
                }
            }
        }
        return map
    }
}
