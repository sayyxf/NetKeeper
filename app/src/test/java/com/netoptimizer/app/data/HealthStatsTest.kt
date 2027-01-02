package com.netoptimizer.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthStatsTest {
    private val base = 1_700_000_000_000L - (1_700_000_000_000L % HealthStats.HOUR_MS)

    @Test
    fun summarize_emptyWindowHasNoLatencyOrUptime() {
        val window = HealthStats.summarize(emptyList(), base, HealthStats.DAY_MS)
        assertEquals(0, window.probeCount)
        assertNull(window.uptimePercent)
        assertNull(window.p50LatencyMs)
        assertNull(window.p95LatencyMs)
        assertEquals(0, window.outageCount)
        assertEquals(0L, window.outageSeconds)
    }

    @Test
    fun recordProbeAndOutage_aggregateInHourlyBuckets() {
        var raw = ""
        raw = HealthStats.recordProbe(raw, base + 1_000L, ok = true, latencyMs = 40L)
        raw = HealthStats.recordProbe(raw, base + 2_000L, ok = true, latencyMs = 75L)
        raw = HealthStats.recordProbe(raw, base + 3_000L, ok = false, latencyMs = null)
        raw = HealthStats.recordProbe(raw, base + 4_000L, ok = true, latencyMs = 150L)
        raw = HealthStats.recordOutage(raw, base + 5_000L, 90_000L)

        val entries = HealthStats.decode(raw)
        assertEquals(1, entries.size)
        val bucket = entries.first()
        assertEquals(base, bucket.hourStart)
        assertEquals(4, bucket.probes)
        assertEquals(3, bucket.success)
        assertEquals(3, bucket.latencyCount)
        assertEquals(265L, bucket.latencySumMs)
        assertEquals(1, bucket.outages)
        assertEquals(90_000L, bucket.outageMs)

        val window = HealthStats.summarize(entries, base + 10_000L, HealthStats.DAY_MS)
        assertEquals(4, window.probeCount)
        assertEquals(75, window.uptimePercent)
        assertEquals(75, window.p50LatencyMs)
        assertEquals(150, window.p95LatencyMs)
        assertEquals(1, window.outageCount)
        assertEquals(90L, window.outageSeconds)
    }

    @Test
    fun recordProbe_prunesEntriesOlderThanSevenDays() {
        val oldHour = base - 8L * HealthStats.DAY_MS
        var raw = HealthStats.encode(listOf(HealthBucket(hourStart = oldHour, probes = 5, success = 5)))
        raw = HealthStats.recordProbe(raw, base + 1_000L, ok = true, latencyMs = 60L)
        val entries = HealthStats.decode(raw)
        assertEquals(1, entries.size)
        assertEquals(base, entries.first().hourStart)
    }

    @Test
    fun summarize_onlyCountsTrailingWindow() {
        val raw =
            HealthStats.encode(
                listOf(
                    HealthBucket(hourStart = base - 25L * HealthStats.HOUR_MS, probes = 100, success = 0),
                    HealthBucket(hourStart = base - 2L * HealthStats.HOUR_MS, probes = 2, success = 2),
                    HealthBucket(hourStart = base, probes = 2, success = 1),
                ),
            )
        val day = HealthStats.summarize(HealthStats.decode(raw), base, HealthStats.DAY_MS)
        assertEquals(4, day.probeCount)
        assertEquals(75, day.uptimePercent)
        val week = HealthStats.summarize(HealthStats.decode(raw), base, HealthStats.WEEK_MS)
        assertEquals(104, week.probeCount)
    }

    @Test
    fun hourlySeries_returnsChronologicalBucketsWithNullGaps() {
        val raw =
            HealthStats.encode(
                listOf(
                    HealthBucket(hourStart = base - 2L * HealthStats.HOUR_MS, probes = 2),
                    HealthBucket(hourStart = base, probes = 5),
                ),
            )
        val series = HealthStats.hourlySeries(HealthStats.decode(raw), base + 10_000L, hours = 24)
        assertEquals(24, series.size)
        assertEquals(base - 2L * HealthStats.HOUR_MS, series[21]?.hourStart)
        assertNull(series[22])
        assertEquals(base, series[23]?.hourStart)
    }

    @Test
    fun decode_ignoresMalformedLinesAndHistogramDefaults() {
        val raw = "garbage\n$base|2|1|100|1|0|0\n${base + 1}|bad|1"
        val entries = HealthStats.decode(raw)
        assertEquals(1, entries.size)
        assertEquals(HealthStats.LATENCY_BUCKETS, entries.first().latencyHistogram.size)
        assertTrue(entries.first().latencyHistogram.all { it == 0 })
        assertTrue(HealthStats.decode("").isEmpty())
    }
}
