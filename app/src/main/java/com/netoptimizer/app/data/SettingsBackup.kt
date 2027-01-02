package com.netoptimizer.app.data

import com.netoptimizer.app.service.NetworkGuardianService
import com.netoptimizer.app.util.normaliseHttpsUrl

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
)

object SettingsBackup {
    const val HEADER = "NETKEEPER_SETTINGS_V1"
    val LANGUAGES = setOf("system", "en", "ta")

    fun encode(settings: BackupSettings): String =
        buildString {
            appendLine(HEADER)
            appendLine("interval_seconds=${settings.intervalSeconds}")
            appendLine("target_url=${settings.targetUrl}")
            appendLine("guardian_mode=${settings.guardianMode}")
            appendLine("multi_target=${settings.multiTarget}")
            appendLine("alert_enabled=${settings.alertEnabled}")
            appendLine("alert_sound=${settings.alertSound}")
            appendLine("start_on_boot=${settings.startOnBoot}")
            appendLine("app_language=${settings.language}")
            appendLine("pure_black=${settings.pureBlack}")
            append("custom_targets=")
            append(settings.customTargets.replace("\n", ","))
            append("\n")
        }

    /** Parses a backup file. Returns null when the file is not a valid NetKeeper settings export. */
    fun decode(raw: String): BackupSettings? {
        val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.firstOrNull() != HEADER) return null
        val map = mutableMapOf<String, String>()
        lines.drop(1).forEach { line ->
            val index = line.indexOf('=')
            if (index <= 0) return null
            map[line.substring(0, index).trim()] = line.substring(index + 1).trim()
        }
        val interval = map["interval_seconds"]?.toIntOrNull()?.coerceIn(5, 60) ?: return null
        val target = map["target_url"]?.let(::normaliseHttpsUrl) ?: return null
        val mode =
            map["guardian_mode"]?.takeIf {
                it in
                    setOf(
                        NetworkGuardianService.MODE_ADAPTIVE,
                        NetworkGuardianService.MODE_RADIO_WARM,
                        NetworkGuardianService.MODE_GAMING,
                        NetworkGuardianService.MODE_POWER,
                    )
            } ?: return null
        val language = map["app_language"]?.takeIf { it in LANGUAGES } ?: "system"
        val customTargets =
            (map["custom_targets"] ?: "")
                .split(',')
                .mapNotNull { normaliseHttpsUrl(it) }
                .distinct()
                .joinToString("\n")
        return BackupSettings(
            intervalSeconds = interval,
            targetUrl = target,
            guardianMode = mode,
            multiTarget = map["multi_target"]?.toBooleanStrictOrNull() ?: true,
            alertEnabled = map["alert_enabled"]?.toBooleanStrictOrNull() ?: true,
            alertSound = map["alert_sound"]?.toBooleanStrictOrNull() ?: true,
            startOnBoot = map["start_on_boot"]?.toBooleanStrictOrNull() ?: false,
            language = language,
            customTargets = customTargets,
            pureBlack = map["pure_black"]?.toBooleanStrictOrNull() ?: false,
        )
    }
}
