package com.netoptimizer.app.adblock

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.netoptimizer.app.service.PingerMath
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Shared preference keys and lifecycle helpers for the local DNS ad blocker. */
object AdBlockController {
    const val KEY_ENABLED = "ad_block_enabled"
    const val KEY_FILTER = "ad_block_filter"
    const val KEY_UPSTREAM = "ad_block_upstream"
    const val KEY_ALLOWLIST = "ad_block_allowlist"
    const val KEY_CUSTOM_BLOCKLIST = "ad_block_blocklist"
    const val KEY_RUNNING = "ad_block_running"
    const val KEY_HEARTBEAT = "ad_block_heartbeat"
    const val KEY_BLOCKED = "ad_block_blocked_count"
    const val KEY_ALLOWED = "ad_block_allowed_count"
    const val KEY_TOTAL = "ad_block_total_count"
    const val KEY_RECENT = "ad_block_recent_domains"
    const val KEY_LAST_ERROR = "ad_block_last_error"

    const val UPSTREAM_CLOUDFLARE = "cloudflare"
    const val UPSTREAM_GOOGLE = "google"
    const val UPSTREAM_QUAD9 = "quad9"

    const val HEARTBEAT_STALE_MS = 30_000L
    const val RECENT_LIMIT = 20

    fun isEnabled(prefs: android.content.SharedPreferences): Boolean = prefs.getBoolean(KEY_ENABLED, false)

    fun isRunning(
        context: Context,
        now: Long = System.currentTimeMillis(),
    ): Boolean =
        AdBlockEngine.isRunning(
            context.getSharedPreferences(com.netoptimizer.app.service.NetworkGuardianService.PREFS, Context.MODE_PRIVATE),
            now,
        )

    fun enable(context: Context) {
        prefs(context)
            .edit()
            .putBoolean(KEY_ENABLED, true)
            .putString(KEY_LAST_ERROR, "")
            .apply()
        ContextCompat.startForegroundService(
            context,
            Intent(context, AdBlockVpnService::class.java).setAction(AdBlockVpnService.ACTION_START),
        )
    }

    fun disable(context: Context) {
        prefs(context)
            .edit()
            .putBoolean(KEY_ENABLED, false)
            .putBoolean(KEY_RUNNING, false)
            .apply()
        // Always deliver the stop action so a service that is still starting, or whose heartbeat
        // already went stale, tears its tunnel down instead of lingering.
        val service = Intent(context, AdBlockVpnService::class.java).setAction(AdBlockVpnService.ACTION_STOP)
        runCatching { context.startService(service) }
    }

    /** Restarts the tunnel only when it is already running; otherwise just persists the change. */
    fun reloadIfRunning(context: Context) {
        if (isRunning(context)) {
            runCatching {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, AdBlockVpnService::class.java).setAction(AdBlockVpnService.ACTION_RELOAD),
                )
            }
        }
    }

    fun saveConfig(
        context: Context,
        filter: String,
        upstream: String,
        allowlist: String,
        customBlocklist: String,
    ) {
        prefs(context)
            .edit()
            .putString(KEY_FILTER, AdBlockEngine.normaliseFilter(filter))
            .putString(KEY_UPSTREAM, AdBlockEngine.normaliseUpstream(upstream))
            .putString(
                KEY_ALLOWLIST,
                AdBlockRules.parseDomainList(allowlist).joinToString("\n"),
            ).putString(
                KEY_CUSTOM_BLOCKLIST,
                AdBlockRules.parseDomainList(customBlocklist).joinToString("\n"),
            ).apply()
        reloadIfRunning(context)
    }

    fun resetStats(context: Context) {
        prefs(context)
            .edit()
            .putLong(KEY_BLOCKED, 0L)
            .putLong(KEY_ALLOWED, 0L)
            .putLong(KEY_TOTAL, 0L)
            .remove(KEY_RECENT)
            .apply()
    }

    fun formatRecentEntry(timestamp: Long): String = SimpleDateFormat("HH:mm", Locale.US).format(Date(timestamp))

    fun logRetention(prefs: android.content.SharedPreferences): Int =
        PingerMath.normaliseLogRetention(prefs.getInt("log_retention", PingerMath.DEFAULT_LOG_RETENTION))

    private fun prefs(context: Context): android.content.SharedPreferences =
        context.getSharedPreferences(com.netoptimizer.app.service.NetworkGuardianService.PREFS, Context.MODE_PRIVATE)
}
