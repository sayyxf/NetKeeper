package com.netoptimizer.app.data

import kotlin.math.ceil
import kotlin.math.roundToInt

data class HealthBucket(
    val hourStart: Long,
    val probes: Int = 0,
    val success: Int = 0,
    val latencySumMs: Long = 0L,
    val latencyCount: Int = 0,
    val outageMs: Long = 0L,
    val outages: Int = 0,
    val latencyHistogram: List<Int> = List(HealthStats.LATENCY_BUCKETS) { 0 },
)

data class HealthWindow(
    val probeCount: Int,
    val uptimePercent: Int?,
    val p50LatencyMs: Int?,
    val p95LatencyMs: Int?,
    val outageCount: Int,
    val outageSeconds: Long,
)

/**
 * Hourly, privacy-friendly aggregates for the 24-hour and 7-day Health dashboard.
 * Only counts, summed latency and a small latency histogram are stored; no target or
 * browsing data is kept.
 */
object HealthStats {
    const val HOUR_MS = 3_600_000L
    const val RETENTION_HOURS = 7 * 24
    const val DAY_MS = 24 * HOUR_MS
    const val WEEK_MS = 7 * DAY_MS
    const val LATENCY_BUCKETS = 6

    private val LATENCY_UPPER_BOUNDS = longArrayOf(50L, 100L, 200L, 500L, 1000L, Long.MAX_VALUE)
    private val LATENCY_REPRESENTATIVE_MS = intArrayOf(40, 75, 150, 350, 750, 1500)

    fun hourStart(epochMs: Long): Long = Math.floorDiv(epochMs, HOUR_MS) * HOUR_MS

    private fun latencyBucket(latencyMs: Long): Int =
        LATENCY_UPPER_BOUNDS.indexOfFirst { latencyMs < it }.let { if (it < 0) LATENCY_BUCKETS - 1 else it }

    fun encode(entries: List<HealthBucket>): String =
        entries.joinToString("\n") { entry ->
            (
                listOf(
                    entry.hourStart,
                    entry.probes,
                    entry.success,
                    entry.latencySumMs,
                    entry.latencyCount,
                    entry.outageMs,
                    entry.outages,
                ) + entry.latencyHistogram.take(LATENCY_BUCKETS)
            ).joinToString("|")
        }

    fun decode(raw: String): List<HealthBucket> =
        raw.lines().mapNotNull { line ->
            val parts = line.split("|")
            if (parts.size < 7) return@mapNotNull null
            val numbers = parts.map { it.trim().toLongOrNull() ?: return@mapNotNull null }
            val histogram =
                List(LATENCY_BUCKETS) { index ->
                    numbers.getOrNull(7 + index)?.toInt()?.coerceAtLeast(0) ?: 0
                }
            HealthBucket(
                hourStart = numbers[0],
                probes = numbers[1].toInt(),
                success = numbers[2].toInt(),
                latencySumMs = numbers[3],
                latencyCount = numbers[4].toInt(),
                outageMs = numbers[5],
                outages = numbers[6].toInt(),
                latencyHistogram = histogram,
            )
        }

    private fun prune(
        entries: List<HealthBucket>,
        now: Long,
    ): List<HealthBucket> {
        val cutoff = hourStart(now) - (RETENTION_HOURS - 1) * HOUR_MS
        return entries.filter { it.hourStart >= cutoff }.sortedBy { it.hourStart }
    }

    fun recordProbe(
        existing: String,
        at: Long,
        ok: Boolean,
        latencyMs: Long?,
    ): String {
        val hour = hourStart(at)
        val buckets = prune(decode(existing), at).toMutableList()
        val index = buckets.indexOfLast { it.hourStart == hour }
        val current = if (index >= 0) buckets[index] else HealthBucket(hourStart = hour)
        val latency = latencyMs?.takeIf { it >= 0L }
        val updated =
            current.copy(
                probes = current.probes + 1,
                success = current.success + if (ok) 1 else 0,
                latencySumMs = current.latencySumMs + (latency ?: 0L),
                latencyCount = current.latencyCount + if (latency != null) 1 else 0,
                latencyHistogram =
                    if (latency != null) {
                        current.latencyHistogram.mapIndexed { bucket, count ->
                            if (bucket == latencyBucket(latency)) count + 1 else count
                        }
                    } else {
                        current.latencyHistogram
                    },
            )
        if (index >= 0) buckets[index] = updated else buckets += updated
        return encode(prune(buckets, at))
    }

    fun recordOutage(
        existing: String,
        at: Long,
        durationMs: Long,
    ): String {
        if (durationMs <= 0L) return existing
        val hour = hourStart(at)
        val buckets = prune(decode(existing), at).toMutableList()
        val index = buckets.indexOfLast { it.hourStart == hour }
        val current = if (index >= 0) buckets[index] else HealthBucket(hourStart = hour)
        val updated =
            current.copy(
                outageMs = current.outageMs + durationMs,
                outages = current.outages + 1,
            )
        if (index >= 0) buckets[index] = updated else buckets += updated
        return encode(prune(buckets, at))
    }

    private fun percentileLatency(
        buckets: List<HealthBucket>,
        percentile: Int,
    ): Int? {
        val histogram = IntArray(LATENCY_BUCKETS)
        var total = 0
        buckets.forEach { bucket ->
            bucket.latencyHistogram.forEachIndexed { index, count ->
                if (index in histogram.indices) histogram[index] += count
            }
            total += bucket.latencyCount
        }
        if (total <= 0) return null
        val target = ceil(total * percentile / 100.0).toInt().coerceAtLeast(1)
        var cumulative = 0
        histogram.forEachIndexed { index, count ->
            cumulative += count
            if (cumulative >= target) return LATENCY_REPRESENTATIVE_MS[index]
        }
        return LATENCY_REPRESENTATIVE_MS.last()
    }

    /** Aggregates the trailing [durationMs] window from stored hourly buckets. */
    fun summarize(
        entries: List<HealthBucket>,
        now: Long,
        durationMs: Long,
    ): HealthWindow {
        val cutoff = hourStart(now) - durationMs + HOUR_MS
        val buckets = entries.filter { it.hourStart >= cutoff && it.hourStart <= hourStart(now) }
        val probes = buckets.sumOf { it.probes }
        val success = buckets.sumOf { it.success }
        val outageCount = buckets.sumOf { it.outages }
        val outageMs = buckets.sumOf { it.outageMs }
        return HealthWindow(
            probeCount = probes,
            uptimePercent = if (probes > 0) (success * 100.0 / probes).roundToInt() else null,
            p50LatencyMs = percentileLatency(buckets, 50),
            p95LatencyMs = percentileLatency(buckets, 95),
            outageCount = outageCount,
            outageSeconds = outageMs / 1000L,
        )
    }

    /** Latest [hours] hourly buckets in chronological order, filling missing hours with null. */
    fun hourlySeries(
        entries: List<HealthBucket>,
        now: Long,
        hours: Int = 24,
    ): List<HealthBucket?> {
        val end = hourStart(now)
        val byHour = entries.associateBy { it.hourStart }
        return (hours - 1 downTo 0).map { offset -> byHour[end - offset * HOUR_MS] }
    }
}
