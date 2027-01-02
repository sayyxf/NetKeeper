package com.netoptimizer.app.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import com.netoptimizer.app.R

/** Quick Settings tile: tap to start or stop keep-alive monitoring. */
class KeepAliveTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        updateTile(isActive())
    }

    override fun onClick() {
        super.onClick()
        val active = isActive()
        val prefs = getSharedPreferences(NetworkGuardianService.PREFS, Context.MODE_PRIVATE)
        val intent = Intent(this, NetworkGuardianService::class.java)
        if (active) {
            prefs.edit().putBoolean(NetworkGuardianService.KEY_ENABLED, false).apply()
            startService(intent.setAction(NetworkGuardianService.ACTION_STOP_KEEP_ALIVE))
        } else {
            prefs
                .edit()
                .putBoolean(NetworkGuardianService.KEY_ENABLED, true)
                .putLong(NetworkGuardianService.KEY_HEARTBEAT, System.currentTimeMillis())
                .apply()
            ContextCompat.startForegroundService(
                this,
                intent.setAction(NetworkGuardianService.ACTION_START_KEEP_ALIVE),
            )
        }
        updateTile(!active)
    }

    private fun isActive(): Boolean {
        val prefs = getSharedPreferences(NetworkGuardianService.PREFS, Context.MODE_PRIVATE)
        val flag = prefs.getBoolean(NetworkGuardianService.KEY_ENABLED, false)
        val heartbeat = prefs.getLong(NetworkGuardianService.KEY_HEARTBEAT, 0L)
        return flag && (heartbeat == 0L || System.currentTimeMillis() - heartbeat <= NetworkGuardianService.HEARTBEAT_STALE_MS)
    }

    private fun updateTile(active: Boolean) {
        val tile = qsTile ?: return
        val prefs = getSharedPreferences(NetworkGuardianService.PREFS, Context.MODE_PRIVATE)
        val outage =
            active &&
                prefs.getString(NetworkGuardianService.KEY_LAST_STATUS, "") == PingerMath.STATUS_OUTAGE
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.tile_label)
        tile.contentDescription =
            getString(
                when {
                    outage -> R.string.tile_state_outage
                    active -> R.string.tile_state_on
                    else -> R.string.tile_state_off
                },
            )
        tile.icon = Icon.createWithResource(this, R.drawable.ic_s_monogram)
        tile.updateTile()
    }

    companion object {
        fun requestTileUpdate(context: Context) {
            runCatching {
                requestListeningState(
                    context,
                    ComponentName(context, KeepAliveTileService::class.java),
                )
            }
        }
    }
}
