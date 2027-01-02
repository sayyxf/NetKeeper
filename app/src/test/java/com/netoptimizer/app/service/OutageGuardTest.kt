package com.netoptimizer.app.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OutageGuardTest {
    @Test
    fun deriveStatus_healthyAndDegraded() {
        assertEquals(PingerMath.STATUS_CONNECTED, PingerMath.deriveStatus(true, 0, 100, false))
        assertEquals(PingerMath.STATUS_CONNECTED, PingerMath.deriveStatus(true, 0, 60, false))
        assertEquals(PingerMath.STATUS_DEGRADED, PingerMath.deriveStatus(true, 0, 59, false))
        // A successful probe always wins over a stale network-lost flag.
        assertEquals(PingerMath.STATUS_CONNECTED, PingerMath.deriveStatus(true, 5, 80, true))
        assertEquals(PingerMath.STATUS_DEGRADED, PingerMath.deriveStatus(true, 0, 10, true))
    }

    @Test
    fun deriveStatus_outageFallbackWhenInterfaceLooksAlive() {
        assertEquals(PingerMath.STATUS_UNSTABLE, PingerMath.deriveStatus(false, 1, 0, false))
        assertEquals(PingerMath.STATUS_RECOVERING, PingerMath.deriveStatus(false, 2, 0, false))
        assertEquals(PingerMath.STATUS_OUTAGE, PingerMath.deriveStatus(false, 3, 0, false))
        assertEquals(PingerMath.STATUS_OUTAGE, PingerMath.deriveStatus(false, 9, 0, false))
    }

    @Test
    fun deriveStatus_networkLostIsImmediateOutage() {
        assertEquals(PingerMath.STATUS_OUTAGE, PingerMath.deriveStatus(false, 1, 0, true))
        assertEquals(PingerMath.STATUS_OUTAGE, PingerMath.deriveStatus(false, 0, 0, true))
    }

    @Test
    fun outageBackoff_gentleThenCapped() {
        assertEquals(5_000L, PingerMath.outageBackoffMs(1))
        assertEquals(5_000L, PingerMath.outageBackoffMs(3))
        assertEquals(10_000L, PingerMath.outageBackoffMs(4))
        assertEquals(20_000L, PingerMath.outageBackoffMs(5))
        assertEquals(30_000L, PingerMath.outageBackoffMs(6))
        assertEquals(30_000L, PingerMath.outageBackoffMs(40))
    }

    @Test
    fun outageHoldRemaining_countsDownAndExpires() {
        val started = 1_000_000L
        assertEquals(0L, PingerMath.outageHoldRemainingMs(0L, started))
        assertEquals(PingerMath.OUTAGE_HOLD_MS, PingerMath.outageHoldRemainingMs(started, started))
        assertEquals(
            60_000L,
            PingerMath.outageHoldRemainingMs(started, started + PingerMath.OUTAGE_HOLD_MS - 60_000L),
        )
        assertEquals(0L, PingerMath.outageHoldRemainingMs(started, started + PingerMath.OUTAGE_HOLD_MS + 5_000L))
    }

    @Test
    fun maxExtraTargets_reservesFallbackSlots() {
        assertEquals(3, PingerMath.maxExtraTargets(multiTarget = true))
        assertEquals(5, PingerMath.maxExtraTargets(multiTarget = false))
        val extras = (1..8).map { "https://extra$it.example/a" }
        assertEquals(
            4,
            PingerMath.buildTargetList("https://p.example", listOf("https://e.example"), true).size,
        )
        assertEquals(6, PingerMath.buildTargetList("https://p.example", extras, true).size)
        assertEquals(6, PingerMath.buildTargetList("https://p.example", extras, false).size)
    }

    @Test
    fun canResumeSession_onlyForStickyRestartOfActiveSession() {
        assertTrue(PingerMath.canResumeSession(true, true, 1000L, 5))
        assertFalse(PingerMath.canResumeSession(false, true, 1000L, 5))
        assertFalse(PingerMath.canResumeSession(true, false, 1000L, 5))
        assertFalse(PingerMath.canResumeSession(true, true, 0L, 5))
        assertFalse(PingerMath.canResumeSession(true, true, 1000L, 0))
    }
}
