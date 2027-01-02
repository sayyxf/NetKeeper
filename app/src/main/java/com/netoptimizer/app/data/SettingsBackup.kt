package com.netoptimizer.app.data

import com.netoptimizer.app.service.NetworkGuardianService
import com.netoptimizer.app.service.PingerMath
import com.netoptimizer.app.util.normaliseHttpsUrl
import java.nio.charset.StandardCharsets
import java.util.Base64

data class BackupSettings(
    val intervalSeconds: Int,
    val targetUrl: String,
    val guardianMode: String,
    val multiTarget: Boolean,
    val alertEnabled: Boolean,
    val alertSound: Boolean,
    val startOnBoot: Boolean,
    val language: String,
    val customTargets: String,
    val pureBlack: Boolean,
    val recoveryAlert: Boolean = true,
    val wifiOnly: Boolean = false,
    val pauseMetered: Boolean = false,
    val pauseBatterySaver: Boolean = false,
    val probeTimeoutMs: Int = 3500,
    val logRetention: Int = 300,
    val adBlockEnabled: Boolean = false,
    val adBlockFilter: String = "standard",
    val adBlockUpstream: String = "cloudflare",
    val adBlockAllowlist: String = "",
    val adBlockCustomBlocklist: String = "",
    val scheduleEnabled: Boolean = false,
    val scheduleStartMinutes: Int = 8 * 60,
    val scheduleEndMinutes: Int = 23 * 60,
    val themeMode: String = "dark",
    val dynamicColor: Boolean = false,
    val probeMode: String = "https",
)

/** Settings plus optional raw history/logs data included in a full backup. */
data class BackupBundle(
    val settings: BackupSettings,
    val history: String? = null,
    val logs: String? = null,
)

object SettingsBackup {
    const val HEADER = "NETKEEPER_SETTINGS_V1"
    const val HEADER_V2 = "NETKEEPER_SETTINGS_V2"
    val LANGUAGES = setOf("system", "en", "ta", "si", "hi")
    val FILTERS = setOf("standard", "strict")
    val UPSTREAMS = setOf("cloudflare", "google", "quad9")
    val THEME_MODES = setOf("system", "dark", "light")
    val PROBE_MODES = setOf("https", "tcp")
    val LOG_RETENTIONS = setOf(100, 300, 1000)

    private val MODES =
        setOf(
            NetworkGuardianService.MODE_ADAPTIVE,
            NetworkGuardianService.MODE_RADIO_WARM,
            NetworkGuardianService.MODE_GAMING,
            NetworkGuardianService.MODE_POWER,
        )

    fun encode(settings: BackupSettings): String = encodeBundle(BackupBundle(settings))

    /** Encodes settings in V2 format, optionally embedding history and logs as Base64. */
    fun encodeBundle(bundle: BackupBundle): String {
        val settings = bundle.settings
        return buildString {
            appendLine(HEADER_V2)
            appendLine("interval_seconds=${settings.intervalSeconds}")
            appendLine("target_url=${settings.targetUrl}")
            appendLine("guardian_mode=${settings.guardianMode}")
            appendLine("multi_target=${settings.multiTarget}")
            appendLine("alert_enabled=${settings.alertEnabled}")
            appendLine("alert_sound=${settings.alertSound}")
            appendLine("start_on_boot=${settings.startOnBoot}")
            appendLine("app_language=${settings.language}")
            appendLine("pure_black=${settings.pureBlack}")
            appendLine("custom_targets=${settings.customTargets.replace("\n", ",")}")
            appendLine("recovery_alert=${settings.recoveryAlert}")
            appendLine("wifi_only=${settings.wifiOnly}")
            appendLine("pause_metered=${settings.pauseMetered}")
            appendLine("pause_battery_saver=${settings.pauseBatterySaver}")
            appendLine("probe_timeout_ms=${settings.probeTimeoutMs}")
            appendLine("log_retention=${settings.logRetention}")
            appendLine("ad_block_enabled=${settings.adBlockEnabled}")
            appendLine("ad_block_filter=${settings.adBlockFilter}")
            appendLine("ad_block_upstream=${settings.adBlockUpstream}")
            appendLine("ad_block_allowlist=${normaliseDomainLines(settings.adBlockAllowlist).replace("\n", ",")}")
            appendLine("ad_block_blocklist=${normaliseDomainLines(settings.adBlockCustomBlocklist).replace("\n", ",")}")
            appendLine("schedule_enabled=${settings.scheduleEnabled}")
            appendLine("schedule_start_minutes=${settings.scheduleStartMinutes}")
            appendLine("schedule_end_minutes=${settings.scheduleEndMinutes}")
            appendLine("theme_mode=${settings.themeMode}")
            appendLine("dynamic_color=${settings.dynamicColor}")
            appendLine("probe_mode=${settings.probeMode}")
            bundle.history?.let { appendLine("history_b64=${encodeUtf8(it)}") }
            bundle.logs?.let { appendLine("logs_b64=${encodeUtf8(it)}") }
        }
    }

    /** Parses a V1 or V2 backup file. Returns null when the file is not a valid NetKeeper export. */
    fun decode(raw: String): BackupSettings? = decodeBundle(raw)?.settings

    fun decodeBundle(raw: String): BackupBundle? {
        val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val header = lines.firstOrNull()
        if (header != HEADER && header != HEADER_V2) return null
        val map = mutableMapOf<String, String>()
        lines.drop(1).forEach { line ->
            val index = line.indexOf('=')
            if (index <= 0) return null
            map[line.substring(0, index).trim()] = line.substring(index + 1).trim()
        }
        val interval = map["interval_seconds"]?.toIntOrNull()?.coerceIn(5, PingerMath.MAX_INTERVAL_SECONDS) ?: return null
        val target = map["target_url"]?.let(::normaliseHttpsUrl) ?: return null
        val mode = map["guardian_mode"]?.takeIf { it in MODES } ?: return null
        val multiTarget = map["multi_target"]?.toBooleanStrictOrNull() ?: true
        val language = map["app_language"]?.takeIf { it in LANGUAGES } ?: "system"
        val customTargets =
            (map["custom_targets"] ?: "")
                .split(',')
                .mapNotNull { normaliseHttpsUrl(it) }
                .distinct()
                .let { PingerMath.reconcileExtraTargets(target, it, multiTarget) }
                .joinToString("\n")
        val timeout = map["probe_timeout_ms"]?.toIntOrNull()?.coerceIn(1000, 10_000) ?: 3500
        val logRetention = map["log_retention"]?.toIntOrNull()?.takeIf { it in LOG_RETENTIONS } ?: 300
        val filter = map["ad_block_filter"]?.takeIf { it in FILTERS } ?: "standard"
        val upstream = map["ad_block_upstream"]?.takeIf { it in UPSTREAMS } ?: "cloudflare"
        val settings =
            BackupSettings(
                intervalSeconds = interval,
                targetUrl = target,
                guardianMode = mode,
                multiTarget = multiTarget,
                alertEnabled = map["alert_enabled"]?.toBooleanStrictOrNull() ?: true,
                alertSound = map["alert_sound"]?.toBooleanStrictOrNull() ?: true,
                startOnBoot = map["start_on_boot"]?.toBooleanStrictOrNull() ?: false,
                language = language,
                customTargets = customTargets,
                pureBlack = map["pure_black"]?.toBooleanStrictOrNull() ?: false,
                recoveryAlert = map["recovery_alert"]?.toBooleanStrictOrNull() ?: true,
                wifiOnly = map["wifi_only"]?.toBooleanStrictOrNull() ?: false,
                pauseMetered = map["pause_metered"]?.toBooleanStrictOrNull() ?: false,
                pauseBatterySaver = map["pause_battery_saver"]?.toBooleanStrictOrNull() ?: false,
                probeTimeoutMs = timeout,
                logRetention = logRetention,
                adBlockEnabled = map["ad_block_enabled"]?.toBooleanStrictOrNull() ?: false,
                adBlockFilter = filter,
                adBlockUpstream = upstream,
                adBlockAllowlist = normaliseDomainLines(map["ad_block_allowlist"]),
                adBlockCustomBlocklist = normaliseDomainLines(map["ad_block_blocklist"]),
                scheduleEnabled = map["schedule_enabled"]?.toBooleanStrictOrNull() ?: false,
                scheduleStartMinutes = (map["schedule_start_minutes"]?.toIntOrNull() ?: 8 * 60).coerceIn(0, 1439),
                scheduleEndMinutes = (map["schedule_end_minutes"]?.toIntOrNull() ?: 23 * 60).coerceIn(0, 1439),
                themeMode = map["theme_mode"]?.takeIf { it in THEME_MODES } ?: "dark",
                dynamicColor = map["dynamic_color"]?.toBooleanStrictOrNull() ?: false,
                probeMode = map["probe_mode"]?.takeIf { it in PROBE_MODES } ?: "https",
            )
        val history =
            map["history_b64"]?.let { decodeUtf8(it) }?.let { rawHistory ->
                val decoded = SessionHistory.decode(rawHistory)
                if (decoded.isEmpty()) null else SessionHistory.encode(decoded.take(SessionHistory.MAX_ENTRIES))
            }
        val logs =
            map["logs_b64"]?.let { decodeUtf8(it) }?.let { rawLogs ->
                rawLogs
                    .lines()
                    .map { it.replace("\r", "").take(300) }
                    .filter { it.isNotBlank() }
                    .take(1000)
                    .joinToString("\n")
                    .ifBlank { null }
            }
        return BackupBundle(settings = settings, history = history, logs = logs)
    }

    private fun normaliseDomainLines(raw: String?): String =
        (raw ?: "")
            .split(',', '\n')
            .mapNotNull {
                com.netoptimizer.app.adblock.AdBlockRules
                    .normaliseDomain(it)
            }.distinct()
            .joinToString("\n")

    private fun encodeUtf8(value: String): String = Base64.getEncoder().encodeToString(value.toByteArray(StandardCharsets.UTF_8))

    private fun decodeUtf8(value: String): String? =
        runCatching { String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8) }.getOrNull()
}
