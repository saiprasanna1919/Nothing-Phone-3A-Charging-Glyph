package com.example.glyphproject

import android.content.Context
import android.content.Intent
import android.preference.PreferenceManager

object GlyphCharging {
    const val ACTION_STATE_CHANGED = "com.example.glyphproject.STATE_CHANGED"

    fun isEnabled(context: Context): Boolean =
        PreferenceManager.getDefaultSharedPreferences(context).getBoolean("glyph_enabled", false)

    fun setEnabled(context: Context, enabled: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putBoolean("glyph_enabled", enabled).apply()
        if (enabled) {
            try { GlyphChargingService.start(context) } catch (_: Exception) {}
        } else {
            GlyphChargingService.stop(context)
        }
        context.sendBroadcast(Intent(ACTION_STATE_CHANGED))
    }

    fun toggle(context: Context) = setEnabled(context, !isEnabled(context))

    fun ensureRunning(context: Context) {
        if (isEnabled(context)) {
            try { GlyphChargingService.start(context) } catch (_: Exception) {}
        }
    }
}
