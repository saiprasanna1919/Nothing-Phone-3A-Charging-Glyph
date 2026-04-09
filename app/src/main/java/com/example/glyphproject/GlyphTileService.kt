package com.example.glyphproject

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class GlyphTileService : TileService() {

    override fun onStartListening() {
        updateTile()
    }

    override fun onClick() {
        GlyphCharging.toggle(this)
        updateTile()
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        val enabled = GlyphCharging.isEnabled(this)
        tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "Glyph Charge"
        tile.subtitle = if (enabled) "On" else "Off"
        tile.updateTile()
    }
}
