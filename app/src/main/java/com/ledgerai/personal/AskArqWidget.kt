package com.ledgerai.personal

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews

/** Passive 2x1 launcher entry. No timers, inference, ledger access or background work. */
class AskArqWidget:AppWidgetProvider() {
    override fun onUpdate(context:Context,manager:AppWidgetManager,ids:IntArray){ids.forEach {update(context,manager,it)}}
    override fun onAppWidgetOptionsChanged(context:Context,manager:AppWidgetManager,id:Int,options:Bundle){update(context,manager,id)}
    companion object {
        internal fun launchIntent(context:Context)=Intent(context,QuickAskActivity::class.java).apply {
            flags=Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        internal fun views(context:Context,id:Int,heightDp:Int=80):RemoteViews=RemoteViews(context.packageName,if(heightDp<64)R.layout.widget_ask_arq_compact else R.layout.widget_ask_arq).apply {
            val height=(heightDp-8).coerceIn(36,100).toFloat()
            val badgeSize=if(android.os.Build.VERSION.SDK_INT>=31)(height*.67f+8f).coerceAtMost(height)else if(heightDp<64)32f else 56f
            if(android.os.Build.VERSION.SDK_INT>=31){
                setViewLayoutWidth(R.id.widgetAskBadge,badgeSize,android.util.TypedValue.COMPLEX_UNIT_DIP)
                setViewLayoutHeight(R.id.widgetAskBadge,badgeSize,android.util.TypedValue.COMPLEX_UNIT_DIP)
                setViewLayoutWidth(R.id.widgetAskLogo,height*.30f,android.util.TypedValue.COMPLEX_UNIT_DIP)
                setViewLayoutHeight(R.id.widgetAskLogo,height*.30f,android.util.TypedValue.COMPLEX_UNIT_DIP)
            }
            setImageViewBitmap(R.id.widgetAskGlow,WidgetBadgeArtwork.draw(context,badgeSize))
            setContentDescription(R.id.widgetAskRoot,context.arqText(R.string.widget_ask_open))
            setOnClickPendingIntent(R.id.widgetAskRoot,PendingIntent.getActivity(context,id,launchIntent(context),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        }
        private fun update(context:Context,manager:AppWidgetManager,id:Int){manager.updateAppWidget(id,views(context,id,manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,80)))}
    }
}
