package com.nexora.booster

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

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
