package com.example.glyphproject

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat

class MainActivity : AppCompatActivity() {
    private val stateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            updateUI()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val toggle = findViewById<SwitchCompat>(R.id.toggleCharging)
        toggle.isChecked = GlyphCharging.isEnabled(this)

        toggle.setOnCheckedChangeListener { _, enabled ->
            GlyphCharging.setEnabled(this, enabled)
            updateUI()
        }

        registerReceiver(stateReceiver, IntentFilter(GlyphCharging.ACTION_STATE_CHANGED),
            Context.RECEIVER_NOT_EXPORTED)

        GlyphCharging.ensureRunning(this)
    }

    private fun updateUI() {
        val toggle = findViewById<SwitchCompat>(R.id.toggleCharging)
        val status = findViewById<TextView>(R.id.tvStatus)
        val enabled = GlyphCharging.isEnabled(this)
        toggle.isChecked = enabled
        status.text = if (enabled) "Monitoring..." else ""
    }

    override fun onDestroy() {
        try { unregisterReceiver(stateReceiver) } catch (_: Exception) {}
        super.onDestroy()
    }
}
