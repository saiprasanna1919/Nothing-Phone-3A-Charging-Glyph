package com.example.glyphproject

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.widget.RemoteViews

class GlyphWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_TOGGLE = "com.example.glyphproject.WIDGET_TOGGLE"
    }

    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { updateWidget(context, mgr, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TOGGLE) {
            GlyphCharging.toggle(context)
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, GlyphWidgetProvider::class.java))
            ids.forEach { updateWidget(context, mgr, it) }
        }
        if (intent.action == GlyphCharging.ACTION_STATE_CHANGED) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, GlyphWidgetProvider::class.java))
            ids.forEach { updateWidget(context, mgr, it) }
        }
    }

    private fun updateWidget(context: Context, mgr: AppWidgetManager, id: Int) {
        val enabled = GlyphCharging.isEnabled(context)
        val views = RemoteViews(context.packageName, R.layout.widget_glyph)
        views.setTextViewText(R.id.widgetBtn, if (enabled) "Glyph ✦ ON" else "Glyph ✧ OFF")
        views.setInt(R.id.widgetBtn, "setBackgroundColor",
            if (enabled) 0xFF4CAF50.toInt() else 0xFF424242.toInt())

        val intent = Intent(context, GlyphWidgetProvider::class.java).setAction(ACTION_TOGGLE)
        val pi = PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        views.setOnClickPendingIntent(R.id.widgetBtn, pi)

        mgr.updateAppWidget(id, views)
    }
}
