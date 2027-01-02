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

    /** Builds the ordered, de-duplicated probe list for the current settings. */
    fun buildTargetList(
        primary: String,
        extras: List<String>,
        multiTarget: Boolean,
    ): List<String> {
        val targets = mutableListOf<String>()
        targets += primary
        targets += extras
        if (multiTarget) {
            targets += NetworkGuardianService.DEFAULT_TARGET
            targets += NetworkGuardianService.CLOUDFLARE_TARGET
        }
        return targets.filter { it.isNotBlank() }.distinct().take(MAX_TARGETS)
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
                else -> baseSeconds.coerceIn(5, 60) * 1000L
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
