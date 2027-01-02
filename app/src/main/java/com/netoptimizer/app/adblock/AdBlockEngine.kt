package com.netoptimizer.app.adblock

import android.content.SharedPreferences
import com.netoptimizer.app.service.PingerMath

/** Loaded offline filter plus the user's allowlist and custom blocklist. */
class AdBlockEngine(
    private val blocklist: Set<String>,
    private val allowlist: Set<String>,
    private val customBlocklist: Set<String>,
) {
    val filterSize: Int get() = blocklist.size + customBlocklist.size

    fun shouldBlock(domain: String): Boolean = AdBlockRules.isBlocked(domain, blocklist, allowlist, customBlocklist)

    companion object {
        const val ASSET_STANDARD = "adblock_standard.txt"
        const val ASSET_STRICT = "adblock_strict.txt"
        const val FILTER_STANDARD = "standard"
        const val FILTER_STRICT = "strict"

        fun assetForFilter(filter: String): String = if (filter == FILTER_STRICT) ASSET_STRICT else ASSET_STANDARD

        fun fromLists(
            blocklist: Set<String>,
            allowlist: Set<String> = emptySet(),
            customBlocklist: Set<String> = emptySet(),
        ): AdBlockEngine = AdBlockEngine(blocklist, allowlist, customBlocklist)

        /** Loads the bundled filter and user lists from preferences. Blocking work; call off main thread. */
        fun load(
            context: android.content.Context,
            prefs: SharedPreferences,
        ): AdBlockEngine {
            val filter = normaliseFilter(prefs.getString(AdBlockController.KEY_FILTER, FILTER_STANDARD) ?: FILTER_STANDARD)
            val allow = AdBlockRules.parseDomainList(prefs.getString(AdBlockController.KEY_ALLOWLIST, "") ?: "")
            val custom = AdBlockRules.parseDomainList(prefs.getString(AdBlockController.KEY_CUSTOM_BLOCKLIST, "") ?: "")
            val blocked = HashSet<String>(if (filter == FILTER_STRICT) 250_000 else 100_000)
            context.assets.open(assetForFilter(filter)).bufferedReader().useLines { lines ->
                lines.forEach { line ->
                    if (line.isNotEmpty() && !line.startsWith("#")) {
                        AdBlockRules.normaliseDomain(line)?.let(blocked::add)
                    }
                }
            }
            return AdBlockEngine(blocked, allow, custom)
        }

        fun normaliseFilter(raw: String): String = if (raw == FILTER_STRICT) FILTER_STRICT else FILTER_STANDARD

        fun normaliseUpstream(raw: String): String =
            when (raw) {
                AdBlockController.UPSTREAM_GOOGLE, AdBlockController.UPSTREAM_QUAD9 -> raw
                else -> AdBlockController.UPSTREAM_CLOUDFLARE
            }

        fun upstreamAddress(raw: String): String =
            when (normaliseUpstream(raw)) {
                AdBlockController.UPSTREAM_GOOGLE -> "8.8.8.8"
                AdBlockController.UPSTREAM_QUAD9 -> "9.9.9.9"
                else -> "1.1.1.1"
            }

        fun isRunning(
            prefs: SharedPreferences,
            now: Long = System.currentTimeMillis(),
        ): Boolean {
            if (!prefs.getBoolean(AdBlockController.KEY_RUNNING, false)) return false
            val heartbeat = prefs.getLong(AdBlockController.KEY_HEARTBEAT, 0L)
            return heartbeat > 0L && now - heartbeat <= AdBlockController.HEARTBEAT_STALE_MS
        }

        /** Formats a blocked-domain preview line for the Shield screen. */
        fun decodeRecent(raw: String): List<String> = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }

        fun encodeRecent(domains: List<String>): String = domains.take(AdBlockController.RECENT_LIMIT).joinToString("\n")

        fun bumpCounter(
            prefs: SharedPreferences,
            key: String,
            blocked: Boolean,
            now: Long = System.currentTimeMillis(),
        ) {
            val editor =
                prefs
                    .edit()
                    .putLong(key, prefs.getLong(key, 0L) + 1L)
                    .putLong(AdBlockController.KEY_TOTAL, prefs.getLong(AdBlockController.KEY_TOTAL, 0L) + 1L)
                    .putLong(AdBlockController.KEY_HEARTBEAT, now)
            if (blocked) {
                val recent =
                    (
                        listOf(AdBlockController.formatRecentEntry(now)) +
                            decodeRecent(prefs.getString(AdBlockController.KEY_RECENT, "") ?: "")
                    ).take(AdBlockController.RECENT_LIMIT)
                editor.putString(AdBlockController.KEY_RECENT, encodeRecent(recent))
            }
            editor.apply()
        }

        /** Keeps the fallback log retention aligned with [PingerMath.normaliseLogRetention]. */
        fun retentionSecondsFor(logRetention: Int): Int = PingerMath.normaliseLogRetention(logRetention)
    }
}
