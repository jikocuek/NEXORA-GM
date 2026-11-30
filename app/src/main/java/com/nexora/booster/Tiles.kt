package com.nexora.booster

import android.content.Intent
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Tile Quick Settings: nyalakan/matikan overlay FPS. */
class OverlayTile : TileService() {
    override fun onStartListening() = refresh(OverlayService.running.value)

    override fun onClick() {
        if (OverlayService.running.value) {
            stopService(Intent(this, OverlayService::class.java))
            refresh(false)
        } else if (Settings.canDrawOverlays(this)) {
            startForegroundService(Intent(this, OverlayService::class.java))
            refresh(true)
        } else {
            Toast.makeText(this, "Aktifkan izin overlay di NEXORA dulu", Toast.LENGTH_SHORT).show()
        }
    }

    private fun refresh(on: Boolean) {
        qsTile?.apply {
            state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            updateTile()
        }
    }
}

/** Tile Quick Settings: Boost memori satu ketukan. */
class BoostTile : TileService() {
    override fun onStartListening() {
        qsTile?.apply { state = Tile.STATE_INACTIVE; updateTile() }
    }

    override fun onClick() {
        val ctx = applicationContext
        qsTile?.apply { state = Tile.STATE_ACTIVE; label = "Boosting…"; updateTile() }
        CoroutineScope(Dispatchers.IO).launch {
            val r = runCatching { Optimizer.cleanMemory(ctx, Prefs(ctx).whitelist) }.getOrNull()
            runCatching { Optimizer.trimCaches() }
            qsTile?.apply {
                state = Tile.STATE_INACTIVE
                label = if (r != null) "${r.freedMb} MB bebas" else "Boost"
                updateTile()
            }
        }
    }
}
