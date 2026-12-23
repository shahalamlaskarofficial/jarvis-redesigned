package com.jarvis.redesigned.core.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.jarvis.redesigned.MainActivity
import com.jarvis.redesigned.R
import com.jarvis.redesigned.core.overlay.JarvisOverlayService

class JarvisWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_jarvis)
            views.setOnClickPendingIntent(R.id.widget_open_core, buildMainPendingIntent(context, 100, null))
            views.setOnClickPendingIntent(R.id.widget_btn_briefing, buildMainPendingIntent(context, 101, "daily briefing"))
            views.setOnClickPendingIntent(R.id.widget_btn_torch, buildMainPendingIntent(context, 102, "flashlight"))
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    private fun buildMainPendingIntent(context: Context, reqCode: Int, quickCmd: String?): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (!quickCmd.isNullOrBlank()) putExtra(JarvisOverlayService.EXTRA_QUICK_COMMAND, quickCmd)
        }
        return PendingIntent.getActivity(context, reqCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}
