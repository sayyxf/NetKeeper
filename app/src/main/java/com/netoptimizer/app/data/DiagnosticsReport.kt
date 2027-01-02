package com.netoptimizer.app.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import com.netoptimizer.app.adblock.AdBlockController
import com.netoptimizer.app.adblock.AdBlockEngine
import com.netoptimizer.app.service.NetworkGuardianService
import com.netoptimizer.app.service.PingerMath
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Builds a shareable plain-text diagnostics report without any private user data. */
object DiagnosticsReport {
    fun build(
        context: Context,
        prefs: SharedPreferences,
        now: Long = System.currentTimeMillis(),
    ): String {
        val versionName =
            runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName
            }.getOrNull() ?: "unknown"
        val healthRaw = prefs.getString(NetworkGuardianService.KEY_HEALTH_STATS, "") ?: ""
        val healthEntries = HealthStats.decode(healthRaw)
        val day = HealthStats.summarize(healthEntries, now, HealthStats.DAY_MS)
        val week = HealthStats.summarize(healthEntries, now, HealthStats.WEEK_MS)
        val sessions =
            SessionHistory.decode(prefs.getString(NetworkGuardianService.KEY_SESSION_HISTORY, "") ?: "")
        val scheduleStart =
            prefs.getInt(NetworkGuardianService.KEY_SCHEDULE_START, NetworkGuardianService.DEFAULT_SCHEDULE_START)
        val scheduleEnd =
            prefs.getInt(NetworkGuardianService.KEY_SCHEDULE_END, NetworkGuardianService.DEFAULT_SCHEDULE_END)
        val schedule =
            PingerMath.formatTimeOfDay(scheduleStart) +
                "-" +
                PingerMath.formatTimeOfDay(scheduleEnd)
        val customTargets =
            (prefs.getString(NetworkGuardianService.KEY_CUSTOM_TARGETS, "") ?: "").replace("\n", ", ")
        return buildString {
            appendLine("NetKeeper diagnostics report")
            appendLine("Generated: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date(now))}")
            appendLine("App: $versionName")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine()
            appendLine("[Monitoring]")
            appendLine("enabled=${prefs.getBoolean(NetworkGuardianService.KEY_ENABLED, false)}")
            appendLine("last_status=${prefs.getString(NetworkGuardianService.KEY_LAST_STATUS, "")}")
            appendLine("last_failure=${prefs.getString(NetworkGuardianService.KEY_LAST_FAILURE_REASON, "")}")
            appendLine("network_state=${prefs.getString(NetworkGuardianService.KEY_NETWORK_STATE, "")}")
            appendLine("network_kind=${prefs.getString(NetworkGuardianService.KEY_NETWORK_KIND, "")}")
            appendLine("primary_status=${prefs.getString(NetworkGuardianService.KEY_PRIMARY_STATUS, "")}")
            appendLine("probe_mode=${prefs.getString(NetworkGuardianService.KEY_PROBE_MODE, "https")}")
            appendLine("probe_timeout_ms=${prefs.getInt(NetworkGuardianService.KEY_PROBE_TIMEOUT_MS, 3500)}")
            appendLine("interval_seconds=${prefs.getInt(NetworkGuardianService.KEY_INTERVAL, 15)}")
            appendLine("guardian_mode=${prefs.getString(NetworkGuardianService.KEY_MODE, "")}")
            appendLine("pause_reason=${prefs.getString(NetworkGuardianService.KEY_PAUSE_REASON, "")}")
            appendLine("session_probes=${prefs.getInt(NetworkGuardianService.KEY_TOTAL, 0)}")
            appendLine("session_success=${prefs.getInt(NetworkGuardianService.KEY_SUCCESS, 0)}")
            appendLine("outage_count=${prefs.getInt(NetworkGuardianService.KEY_OUTAGE_COUNT, 0)}")
            appendLine("outage_total_ms=${prefs.getLong(NetworkGuardianService.KEY_OUTAGE_TOTAL_MS, 0L)}")
            appendLine("captive_portal=${prefs.getBoolean(NetworkGuardianService.KEY_CAPTIVE_PORTAL, false)}")
            appendLine("target=${prefs.getString(NetworkGuardianService.KEY_TARGET, "")}")
            appendLine("custom_targets=$customTargets")
            appendLine("multi_target=${prefs.getBoolean(NetworkGuardianService.KEY_MULTI_TARGET, true)}")
            appendLine()
            appendLine("[Guards]")
            appendLine("wifi_only=${prefs.getBoolean(NetworkGuardianService.KEY_WIFI_ONLY, false)}")
            appendLine("pause_metered=${prefs.getBoolean(NetworkGuardianService.KEY_PAUSE_METERED, false)}")
            appendLine("pause_battery_saver=${prefs.getBoolean(NetworkGuardianService.KEY_PAUSE_BATTERY_SAVER, false)}")
            appendLine("schedule_enabled=${prefs.getBoolean(NetworkGuardianService.KEY_SCHEDULE_ENABLED, false)}")
            appendLine("schedule=$schedule")
            appendLine("recovery_alert=${prefs.getBoolean(NetworkGuardianService.KEY_RECOVERY_ALERT, true)}")
            appendLine()
            appendLine("[Ad block]")
            appendLine("enabled=${prefs.getBoolean(AdBlockController.KEY_ENABLED, false)}")
            appendLine("running=${AdBlockEngine.isRunning(prefs, now)}")
            appendLine("filter=${prefs.getString(AdBlockController.KEY_FILTER, "standard")}")
            appendLine("upstream=${prefs.getString(AdBlockController.KEY_UPSTREAM, "cloudflare")}")
            appendLine("blocked=${prefs.getLong(AdBlockController.KEY_BLOCKED, 0L)}")
            appendLine("allowed=${prefs.getLong(AdBlockController.KEY_ALLOWED, 0L)}")
            appendLine("total_queries=${prefs.getLong(AdBlockController.KEY_TOTAL, 0L)}")
            appendLine("last_error=${prefs.getString(AdBlockController.KEY_LAST_ERROR, "")}")
            appendLine()
            appendLine("[Health]")
            appendLine(
                "24h_probes=${day.probeCount} uptime=${day.uptimePercent}% " +
                    "p50=${day.p50LatencyMs} p95=${day.p95LatencyMs} " +
                    "outages=${day.outageCount} outage_s=${day.outageSeconds}",
            )
            appendLine(
                "7d_probes=${week.probeCount} uptime=${week.uptimePercent}% " +
                    "p50=${week.p50LatencyMs} p95=${week.p95LatencyMs} " +
                    "outages=${week.outageCount} outage_s=${week.outageSeconds}",
            )
            appendLine()
            appendLine("[History]")
            appendLine("stored_sessions=${sessions.size}")
            appendLine()
            appendLine("[Recent logs]")
            val logs = prefs.getString(NetworkGuardianService.KEY_LOGS, "") ?: ""
            logs
                .lines()
                .filter { it.isNotBlank() }
                .take(40)
                .forEach { appendLine(it) }
        }
    }
}
