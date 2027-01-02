package com.netoptimizer.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.netoptimizer.app.adblock.AdBlockController
import com.netoptimizer.app.adblock.AdBlockVpnService

/** Optionally restarts monitoring and ad blocking after reboot when the user opted in. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val prefs = context.getSharedPreferences(NetworkGuardianService.PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(NetworkGuardianService.KEY_START_ON_BOOT, false)) return
        if (!prefs.getBoolean(NetworkGuardianService.KEY_ENABLED, false)) return
        runCatching {
            ContextCompat.startForegroundService(
                context,
                Intent(context, NetworkGuardianService::class.java)
                    .setAction(NetworkGuardianService.ACTION_START_KEEP_ALIVE),
            )
        }
        if (AdBlockController.isEnabled(prefs)) {
            runCatching {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, AdBlockVpnService::class.java)
                        .setAction(AdBlockVpnService.ACTION_START),
                )
            }
        }
    }
}
