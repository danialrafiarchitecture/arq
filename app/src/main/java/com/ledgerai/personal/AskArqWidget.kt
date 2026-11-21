package com.ledgerai.personal

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.widget.RemoteViews

/** Shared passive 2x1 pill geometry for Ask arq., Voice arq., and Scan arq. */
internal fun buildArqPillWidgetViews(
    context: Context,
    id: Int,
    heightDp: Int,
    fullLayout: Int,
    compactLayout: Int,
    contentDescription: String,
    launchIntent: Intent,
    requestCodeOffset: Int
): RemoteViews = RemoteViews(context.packageName, if (heightDp < 64) compactLayout else fullLayout).apply {
    val height = (heightDp - 8).coerceIn(36, 100).toFloat()
    val badgeSize = if (Build.VERSION.SDK_INT >= 31) {
        (height * .67f + 8f).coerceAtMost(height)
    } else if (heightDp < 64) {
        32f
    } else {
        56f
    }
    if (Build.VERSION.SDK_INT >= 31) {
        setViewLayoutWidth(R.id.widgetAskBadge, badgeSize, TypedValue.COMPLEX_UNIT_DIP)
        setViewLayoutHeight(R.id.widgetAskBadge, badgeSize, TypedValue.COMPLEX_UNIT_DIP)
        setViewLayoutWidth(R.id.widgetAskLogo, height * .30f, TypedValue.COMPLEX_UNIT_DIP)
        setViewLayoutHeight(R.id.widgetAskLogo, height * .30f, TypedValue.COMPLEX_UNIT_DIP)
    }
    setImageViewBitmap(R.id.widgetAskGlow, WidgetBadgeArtwork.draw(context, badgeSize))
    setContentDescription(R.id.widgetAskRoot, contentDescription)
    setOnClickPendingIntent(
        R.id.widgetAskRoot,
        PendingIntent.getActivity(
            context,
            id + requestCodeOffset,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    )
}

/** Passive 2x1 launcher entry. No timers, inference, ledger access or background work. */
class AskArqWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        update(context, manager, id)
    }

    companion object {
        internal fun launchIntent(context: Context) = Intent(context, QuickAskActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        internal fun views(context: Context, id: Int, heightDp: Int = 80): RemoteViews =
            buildArqPillWidgetViews(
                context = context,
                id = id,
                heightDp = heightDp,
                fullLayout = R.layout.widget_ask_arq,
                compactLayout = R.layout.widget_ask_arq_compact,
                contentDescription = context.arqText(R.string.widget_ask_open),
                launchIntent = launchIntent(context),
                requestCodeOffset = 0
            )

        private fun update(context: Context, manager: AppWidgetManager, id: Int) {
            manager.updateAppWidget(
                id,
                views(context, id, manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 80))
            )
        }
    }
}

/** Passive 2x1 launcher entry that immediately opens minimal offline voice capture into Ask arq. */
class VoiceArqWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        update(context, manager, id)
    }

    companion object {
        internal fun launchIntent(context: Context) = Intent(context, QuickVoiceActivity::class.java).apply {
            action = "com.ledgerai.personal.WIDGET_VOICE"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        internal fun views(context: Context, id: Int, heightDp: Int = 80): RemoteViews =
            buildArqPillWidgetViews(
                context = context,
                id = id,
                heightDp = heightDp,
                fullLayout = R.layout.widget_voice_arq,
                compactLayout = R.layout.widget_voice_arq_compact,
                contentDescription = context.arqText(R.string.widget_voice_open),
                launchIntent = launchIntent(context),
                requestCodeOffset = 100_000
            )

        private fun update(context: Context, manager: AppWidgetManager, id: Int) {
            manager.updateAppWidget(
                id,
                views(context, id, manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 80))
            )
        }
    }
}

/** Passive 2x1 launcher entry that immediately opens CameraX receipt capture into Ask arq. */
class ScanArqWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        update(context, manager, id)
    }

    companion object {
        internal fun launchIntent(context: Context) = QuickAskActivity.scanIntent(context)

        internal fun views(context: Context, id: Int, heightDp: Int = 80): RemoteViews =
            buildArqPillWidgetViews(
                context = context,
                id = id,
                heightDp = heightDp,
                fullLayout = R.layout.widget_scan_arq,
                compactLayout = R.layout.widget_scan_arq_compact,
                contentDescription = context.arqText(R.string.widget_scan_open),
                launchIntent = launchIntent(context),
                requestCodeOffset = 200_000
            )

        private fun update(context: Context, manager: AppWidgetManager, id: Int) {
            manager.updateAppWidget(
                id,
                views(context, id, manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 80))
            )
        }
    }
}
