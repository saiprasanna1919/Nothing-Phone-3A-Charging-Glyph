package com.example.glyphproject

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.preference.PreferenceManager
import android.util.Log
import com.nothing.ketchum.Common
import com.nothing.ketchum.Glyph
import com.nothing.ketchum.GlyphManager
import kotlin.math.abs

class GlyphChargingService : Service(), SensorEventListener {
    companion object {
        private const val TAG = "GlyphChargingService"
        private const val CHANNEL_ID = "glyph_charging"
        private const val NOTIF_ID = 1
        private const val DISPLAY_DURATION = 10_000L
        private const val NUDGE_THRESHOLD = 0.8f
        private const val NUDGE_COOLDOWN = 1_000L

        fun start(context: Context) = context.startForegroundService(
            Intent(context, GlyphChargingService::class.java))
        fun stop(context: Context) = context.stopService(
            Intent(context, GlyphChargingService::class.java))
    }

    private var glyphManager: GlyphManager? = null
    private var sessionOpen = false
    private var glyphsOn = false
    private var lastNudgeTime = 0L
    private var lastBatteryPct = 0
    private val handler = Handler(Looper.getMainLooper())
    private val turnOffRunnable = Runnable { hideGlyph() }

    private var sensorManager: SensorManager? = null
    private var batteryReceiver: BroadcastReceiver? = null
    private var prevX = 0f; private var prevY = 0f
    private var sensorReady = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIF_ID, buildNotification())
        initGlyph()
        startBatteryMonitor()
        startMotionDetection()
    }

    override fun onDestroy() {
        stopMotionDetection()
        stopBatteryMonitor()
        hideGlyph()
        glyphManager?.unInit()
        glyphManager = null
        super.onDestroy()
    }

    private fun createChannel() {
        val ch = NotificationChannel(CHANNEL_ID, "Glyph Charging", NotificationManager.IMPORTANCE_LOW)
        ch.setShowBadge(false)
        getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    private fun buildNotification(): Notification =
        Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setContentTitle("Glyph charging monitor")
            .setContentText("Nudge phone to see battery")
            .setOngoing(true)
            .build()

    private fun initGlyph() {
        val gm = GlyphManager.getInstance(applicationContext)
        glyphManager = gm
        gm.init(object : GlyphManager.Callback {
            override fun onServiceConnected(name: ComponentName?) {
                Log.d(TAG, "onServiceConnected")
                val device = when {
                    Common.is20111() -> Glyph.DEVICE_20111
                    Common.is22111() -> Glyph.DEVICE_22111
                    Common.is23111() -> Glyph.DEVICE_23111
                    Common.is23113() -> Glyph.DEVICE_23113
                    Common.is24111() -> Glyph.DEVICE_24111
                    else -> Glyph.DEVICE_23111
                }
                gm.register(device)
                gm.openSession()
                sessionOpen = true
            }
            override fun onServiceDisconnected(name: ComponentName?) {
                sessionOpen = false
            }
        })
    }

    private fun startBatteryMonitor() {
        batteryReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
                lastBatteryPct = if (level >= 0 && scale > 0) (level * 100 / scale) else 0
                if (plugged == 0 && glyphsOn) hideGlyph()
            }
        }
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }

    private fun stopBatteryMonitor() {
        batteryReceiver?.let {
            try { unregisterReceiver(it) } catch (_: Exception) {}
        }
        batteryReceiver = null
    }

    private fun startMotionDetection() {
        sensorManager = getSystemService(SensorManager::class.java)
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_FASTEST)
        }
    }

    private fun stopMotionDetection() {
        sensorManager?.unregisterListener(this)
        sensorManager = null
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]

        // Face-down: z is strongly negative (gravity pointing up through screen)
        val isFaceDown = z < -7f

        if (!sensorReady) {
            prevX = x; prevY = y; sensorReady = true; return
        }

        val dx = abs(x - prevX)
        val dy = abs(y - prevY)
        prevX = x; prevY = y

        val now = System.currentTimeMillis()
        val isNudge = (dx > NUDGE_THRESHOLD || dy > NUDGE_THRESHOLD)

        if (isFaceDown && isNudge && !glyphsOn && (now - lastNudgeTime > NUDGE_COOLDOWN)) {
            lastNudgeTime = now
            showGlyph()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun showGlyph() {
        if (!sessionOpen) return
        val gm = glyphManager ?: return
        val pct = lastBatteryPct
        val size = when {
            Common.is24111() -> 36
            Common.is22111() -> 33
            Common.is23111() || Common.is23113() -> 26
            Common.is20111() -> 15
            else -> 36
        }
        // B→A→C fill order
        val order = (31..35) + (20..30) + (0..19)
        val brightness = (800 + pct * (1024 - 800) / 100).coerceIn(800, 1024)
        val colors = IntArray(size)
        val ledsToLight = (pct * order.size / 100).coerceIn(0, order.size)
        for (i in 0 until ledsToLight) colors[order[i]] = brightness

        Log.d(TAG, "showGlyph: $pct%, $ledsToLight LEDs for ${DISPLAY_DURATION/1000}s")
        gm.setFrameColors(colors)
        glyphsOn = true

        handler.removeCallbacks(turnOffRunnable)
        handler.postDelayed(turnOffRunnable, DISPLAY_DURATION)
    }

    private fun hideGlyph() {
        if (glyphsOn) {
            glyphManager?.turnOff()
            glyphsOn = false
            handler.removeCallbacks(turnOffRunnable)
            Log.d(TAG, "hideGlyph")
        }
    }
}
