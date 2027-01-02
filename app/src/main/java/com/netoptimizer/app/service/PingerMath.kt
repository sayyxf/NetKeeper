package com.netoptimizer.app.service

import java.net.URI
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure scoring / scheduling helpers used by [NetworkGuardianService].
 * Kept free of Android dependencies so they can be covered by JVM unit tests.
 */
object PingerMath {
    const val MIN_QUALITY_SCORE = 60
    const val DECISION_SCORE_THRESHOLD = 55
    const val ADAPTIVE_SLOW_SCORE = 90
    const val RECOVERY_DELAY_MS = 5_000L
    const val ADAPTIVE_SLOW_DELAY_MS = 30_000L
    const val ROLLING_WINDOW = 20
    const val JITTER_WINDOW = 30
    const val MAX_TARGETS = 6
    const val MAX_INTERVAL_SECONDS = 120
    const val OUTAGE_HOLD_MS = 5 * 60_000L
    const val OUTAGE_AFTER_FAILURES = 3
    const val STATUS_OUTAGE = "OUTAGE"
    const val STATUS_RECOVERING = "RECOVERING"
    const val STATUS_UNSTABLE = "UNSTABLE"
    const val STATUS_DEGRADED = "DEGRADED"
    const val STATUS_CONNECTED = "CONNECTED"
    private val OUTAGE_BACKOFF_MS = longArrayOf(5_000L, 10_000L, 20_000L, 30_000L)

    /** Builds the ordered, de-duplicated probe list for the current settings. */
    fun buildTargetList(
        primary: String,
        extras: List<String>,
        multiTarget: Boolean,
    ): List<String> {
        val targets = mutableListOf<String>()
        if (primary.isNotBlank()) targets += primary
        // Reserve room for the two fallback targets so extra URLs can never silently drop them.
        val extraLimit = maxExtraTargets(multiTarget)
        var addedExtras = 0
        for (extra in extras) {
            if (addedExtras >= extraLimit) break
            if (extra.isNotBlank() && extra !in targets) {
                targets += extra
                addedExtras++
            }
        }
        if (multiTarget) {
            for (fallback in listOf(NetworkGuardianService.DEFAULT_TARGET, NetworkGuardianService.CLOUDFLARE_TARGET)) {
                if (fallback !in targets) targets += fallback
            }
        }
        return targets.take(MAX_TARGETS)
    }

    /**
     * True when a probe ended on another scheme/host than the target, which usually means a
     * captive portal (hotel/Wi-Fi sign-in page) intercepted the request. Leading "www." is ignored.
     */
    fun isCaptivePortal(
        targetUrl: String,
        finalUrl: String?,
    ): Boolean {
        if (finalUrl.isNullOrBlank()) return false
        val target = runCatching { URI(targetUrl) }.getOrNull() ?: return false
        val final = runCatching { URI(finalUrl) }.getOrNull() ?: return false
        if (final.scheme != "https") return true
        return stripWww(final.host) != stripWww(target.host)
    }

    private fun stripWww(host: String?): String = host?.lowercase()?.removePrefix("www.") ?: ""

    /** Connection quality score from 0 to 100. A failed probe always scores 0. */
    fun qualityScore(
        ok: Boolean,
        latencyMs: Long,
        jitterMs: Int,
        lossPercent: Int,
    ): Int {
        if (!ok) return 0
        val latencyScore =
            when {
                latencyMs < 60 -> 40
                latencyMs < 120 -> 30
                latencyMs < 250 -> 18
                else -> 8
            }
        val jitterScore =
            when {
                jitterMs < 10 -> 30
                jitterMs < 30 -> 22
                jitterMs < 70 -> 12
                else -> 4
            }
        return (latencyScore + jitterScore + (30 - lossPercent.coerceIn(0, 30))).coerceIn(0, 100)
    }

    /**
     * Extra targets that can be added without silently exceeding [MAX_TARGETS]. Multi-target
     * fallback reserves two slots for [NetworkGuardianService.DEFAULT_TARGET] and
     * [NetworkGuardianService.CLOUDFLARE_TARGET], plus one slot for the primary target.
     */
    fun maxExtraTargets(multiTarget: Boolean): Int = MAX_TARGETS - 1 - if (multiTarget) 2 else 0

    /**
     * Cleans the saved additional-target list: removes blanks, the primary target, duplicates
     * and entries beyond the usable slots for the current multi-target setting.
     */
    fun reconcileExtraTargets(
        primary: String,
        extras: List<String>,
        multiTarget: Boolean,
    ): List<String> {
        val result = mutableListOf<String>()
        val limit = maxExtraTargets(multiTarget)
        for (extra in extras) {
            if (result.size >= limit) break
            if (extra.isBlank() || extra == primary || extra in result) continue
            result += extra
        }
        return result
    }

    /**
     * True when the current local time is inside the optional monitoring window.
     * Windows that cross midnight (for example 22:00 to 06:00) are supported, and
     * equal start/end values mean the whole day is allowed.
     */
    fun isWithinSchedule(
        nowMinutes: Int,
        startMinutes: Int,
        endMinutes: Int,
        enabled: Boolean,
    ): Boolean {
        if (!enabled) return true
        val now = nowMinutes.coerceIn(0, MINUTES_PER_DAY - 1)
        val start = startMinutes.coerceIn(0, MINUTES_PER_DAY - 1)
        val end = endMinutes.coerceIn(0, MINUTES_PER_DAY - 1)
        if (start == end) return true
        return if (start < end) {
            now in start until end
        } else {
            now >= start || now < end
        }
    }

    const val MINUTES_PER_DAY = 24 * 60
    const val DEFAULT_LOG_RETENTION = 300
    val LOG_RETENTIONS = setOf(100, 300, 1000)

    fun normaliseLogRetention(value: Int): Int = if (value in LOG_RETENTIONS) value else DEFAULT_LOG_RETENTION

    /** Parses "HH:mm" into minutes since midnight, or null when invalid. */
    fun parseTimeOfDay(raw: String): Int? {
        val parts = raw.trim().split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }

    /** Formats minutes since midnight as "HH:mm". */
    fun formatTimeOfDay(minutes: Int): String {
        val clamped = minutes.coerceIn(0, MINUTES_PER_DAY - 1)
        return "%02d:%02d".format(clamped / 60, clamped % 60)
    }

    /** Formats the protected network kind as a stable lowercase code stored in history. */
    fun networkKindCode(raw: String): String =
        when (raw.lowercase()) {
            "wi-fi", "wifi" -> "wifi"
            "mobile data", "mobile", "cellular" -> "mobile"
            "ethernet" -> "ethernet"
            "vpn" -> "vpn"
            "other" -> "other"
            else -> "unknown"
        }

    const val NETWORK_KIND_WIFI = "Wi-Fi"
    const val NETWORK_KIND_MOBILE = "Mobile data"
    const val NETWORK_KIND_ETHERNET = "Ethernet"
    const val NETWORK_KIND_VPN = "VPN"
    const val NETWORK_KIND_OTHER = "Other"
    const val NETWORK_KIND_UNKNOWN = "Unknown"

    /**
     * Status shown for a probe result. A failed probe while the default network is gone, or after
     * [OUTAGE_AFTER_FAILURES] consecutive failures on a stale interface, is an OUTAGE (protected
     * session). Other repeated failures are RECOVERING and single failures are UNSTABLE.
     */
    fun deriveStatus(
        ok: Boolean,
        consecutiveFailures: Int,
        score: Int,
        networkLost: Boolean,
    ): String =
        when {
            ok -> if (score < MIN_QUALITY_SCORE) STATUS_DEGRADED else STATUS_CONNECTED
            networkLost || consecutiveFailures >= OUTAGE_AFTER_FAILURES -> STATUS_OUTAGE
            consecutiveFailures >= 2 -> STATUS_RECOVERING
            else -> STATUS_UNSTABLE
        }

    /** Gentle probe backoff while the network is down: 5s for first retries, then 10s, 20s, 30s. */
    fun outageBackoffMs(consecutiveFailures: Int): Long =
        OUTAGE_BACKOFF_MS[
            (consecutiveFailures - OUTAGE_AFTER_FAILURES).coerceIn(0, OUTAGE_BACKOFF_MS.lastIndex),
        ]

    /**
     * True when a START_STICKY null-intent restart should continue the persisted session instead
     * of starting a fresh one. A user-initiated start never resumes old counters.
     */
    fun canResumeSession(
        resumeRequested: Boolean,
        enabled: Boolean,
        sessionStartedAt: Long,
        totalProbes: Int,
    ): Boolean = resumeRequested && enabled && sessionStartedAt > 0L && totalProbes > 0

    /** Milliseconds left in the outage protection window, or 0 when not protected. */
    fun outageHoldRemainingMs(
        outageStartedAt: Long,
        now: Long,
    ): Long {
        if (outageStartedAt <= 0L) return 0L
        return (outageStartedAt + OUTAGE_HOLD_MS - now).coerceAtLeast(0L)
    }

    /** Delay before the next probe for the selected guardian mode. */
    fun nextDelayMs(
        mode: String,
        ok: Boolean,
        score: Int,
        baseSeconds: Int,
    ): Long {
        val normal =
            when (mode) {
                NetworkGuardianService.MODE_POWER -> 30_000L
                NetworkGuardianService.MODE_RADIO_WARM -> 8_000L
                NetworkGuardianService.MODE_GAMING -> 10_000L
                else -> baseSeconds.coerceIn(5, MAX_INTERVAL_SECONDS) * 1000L
            }
        if (!ok || score < DECISION_SCORE_THRESHOLD) return RECOVERY_DELAY_MS
        if (mode != NetworkGuardianService.MODE_ADAPTIVE || score < ADAPTIVE_SLOW_SCORE) return normal
        return ADAPTIVE_SLOW_DELAY_MS
    }

    /** Average absolute difference between consecutive latency samples (ms). */
    fun jitterMs(samples: List<Long>): Int {
        if (samples.size < 2) return 0
        var sum = 0L
        for (index in 1 until samples.size) {
            sum += abs(samples[index] - samples[index - 1])
        }
        return (sum / (samples.size - 1)).toInt()
    }

    /** Percentage of failed probes inside the rolling window. */
    fun rollingLossPercent(results: Collection<Boolean>): Int {
        if (results.isEmpty()) return 0
        return results.count { !it } * 100 / results.size
    }

    /** Rounded percentage of failed probes since the session started. */
    fun sessionLossPercent(
        total: Int,
        success: Int,
    ): Int {
        if (total <= 0) return 0
        return ((total - success).toDouble() / total * 100).roundToInt()
    }
}
