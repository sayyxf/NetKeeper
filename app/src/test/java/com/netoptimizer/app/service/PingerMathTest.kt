package com.netoptimizer.app.service

import org.junit.Assert.assertEquals
import org.junit.Test

class PingerMathTest {

    @Test
    fun qualityScore_failedProbeAlwaysScoresZero() {
        assertEquals(0, PingerMath.qualityScore(false, 10L, 0, 0))
        assertEquals(0, PingerMath.qualityScore(false, 900L, 90, 0))
    }

    @Test
    fun qualityScore_perfectProbeScoresOneHundred() {
        assertEquals(100, PingerMath.qualityScore(true, 59L, 9, 0))
    }

    @Test
    fun qualityScore_bucketBoundaries() {
        // latency 60 => 30, jitter 10 => 22, loss 30+ => 0
        assertEquals(52, PingerMath.qualityScore(true, 60L, 10, 30))
        // latency 120 => 18, jitter 30 => 12, loss 10 => 20
        assertEquals(50, PingerMath.qualityScore(true, 120L, 30, 10))
        // latency 250 => 8, jitter 70 => 4, loss 100 clamps to 30 => 0
        assertEquals(12, PingerMath.qualityScore(true, 250L, 70, 100))
    }

    @Test
    fun qualityScore_lossIsClampedBetweenZeroAndThirty() {
        assertEquals(100, PingerMath.qualityScore(true, 50L, 0, 0))
        assertEquals(70, PingerMath.qualityScore(true, 50L, 0, 30))
        assertEquals(70, PingerMath.qualityScore(true, 50L, 0, 80))
    }

    @Test
    fun nextDelayMs_adaptiveMode() {
        // unhealthy / low score always recovers fast
        assertEquals(5_000L, PingerMath.nextDelayMs("ADAPTIVE", false, 100, 15))
        assertEquals(5_000L, PingerMath.nextDelayMs("ADAPTIVE", true, 54, 15))
        // healthy adaptive backs off
        assertEquals(30_000L, PingerMath.nextDelayMs("ADAPTIVE", true, 90, 15))
        assertEquals(30_000L, PingerMath.nextDelayMs("ADAPTIVE", true, 100, 5))
        // steady adaptive uses the selected interval
        assertEquals(15_000L, PingerMath.nextDelayMs("ADAPTIVE", true, 89, 15))
        assertEquals(5_000L, PingerMath.nextDelayMs("ADAPTIVE", true, 80, 1))
        assertEquals(60_000L, PingerMath.nextDelayMs("ADAPTIVE", true, 80, 120))
    }

    @Test
    fun nextDelayMs_fixedModes() {
        assertEquals(30_000L, PingerMath.nextDelayMs("POWER", true, 80, 5))
        assertEquals(8_000L, PingerMath.nextDelayMs("RADIO_WARM", true, 80, 15))
        assertEquals(10_000L, PingerMath.nextDelayMs("GAMING", true, 80, 15))
        // failure overrides every mode
        assertEquals(5_000L, PingerMath.nextDelayMs("POWER", false, 80, 15))
        assertEquals(5_000L, PingerMath.nextDelayMs("GAMING", true, 54, 15))
        assertEquals(10_000L, PingerMath.nextDelayMs("GAMING", true, 55, 15))
    }

    @Test
    fun jitterMs_averageAbsoluteDifference() {
        assertEquals(0, PingerMath.jitterMs(emptyList()))
        assertEquals(0, PingerMath.jitterMs(listOf(42L)))
        assertEquals(0, PingerMath.jitterMs(listOf(40L, 40L, 40L)))
        assertEquals(7, PingerMath.jitterMs(listOf(40L, 50L, 45L))) // (10 + 5) / 2 = 7
        assertEquals(15, PingerMath.jitterMs(listOf(10L, 30L, 20L))) // (20 + 10) / 2 = 15
    }

    @Test
    fun rollingLossPercent_countsFailures() {
        assertEquals(0, PingerMath.rollingLossPercent(emptyList()))
        assertEquals(0, PingerMath.rollingLossPercent(listOf(true, true, true)))
        assertEquals(25, PingerMath.rollingLossPercent(listOf(true, false, true, true)))
        assertEquals(33, PingerMath.rollingLossPercent(listOf(true, true, false)))
        assertEquals(100, PingerMath.rollingLossPercent(listOf(false, false)))
    }

    @Test
    fun sessionLossPercent_roundsToNearest() {
        assertEquals(0, PingerMath.sessionLossPercent(0, 0))
        assertEquals(0, PingerMath.sessionLossPercent(4, 4))
        assertEquals(33, PingerMath.sessionLossPercent(3, 2))
        assertEquals(67, PingerMath.sessionLossPercent(3, 1))
        assertEquals(100, PingerMath.sessionLossPercent(5, 0))
    }
}
