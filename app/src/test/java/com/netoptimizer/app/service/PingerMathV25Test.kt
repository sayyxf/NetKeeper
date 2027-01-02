package com.netoptimizer.app.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PingerMathV25Test {
    @Test
    fun reconcileExtraTargets_dropsPrimaryDuplicatesBlanksAndExcess() {
        val primary = "https://primary.example/204"
        val extras =
            listOf(
                "",
                primary,
                "https://a.example/x",
                "https://a.example/x",
                "https://b.example/x",
                "https://c.example/x",
                "https://d.example/x",
                "https://e.example/x",
            )
        assertEquals(
            listOf("https://a.example/x", "https://b.example/x", "https://c.example/x"),
            PingerMath.reconcileExtraTargets(primary, extras, multiTarget = true),
        )
        assertEquals(
            listOf(
                "https://a.example/x",
                "https://b.example/x",
                "https://c.example/x",
                "https://d.example/x",
                "https://e.example/x",
            ),
            PingerMath.reconcileExtraTargets(primary, extras, multiTarget = false),
        )
    }

    @Test
    fun scheduleWindow_sameDayWrapMidnightAndDisabled() {
        assertTrue(PingerMath.isWithinSchedule(9 * 60, 8 * 60, 23 * 60, enabled = true))
        assertFalse(PingerMath.isWithinSchedule(7 * 60, 8 * 60, 23 * 60, enabled = true))
        assertFalse(PingerMath.isWithinSchedule(23 * 60, 8 * 60, 23 * 60, enabled = true))
        // Window crossing midnight: 22:00 to 06:00.
        assertTrue(PingerMath.isWithinSchedule(23 * 60, 22 * 60, 6 * 60, enabled = true))
        assertTrue(PingerMath.isWithinSchedule(5 * 60 + 59, 22 * 60, 6 * 60, enabled = true))
        assertFalse(PingerMath.isWithinSchedule(12 * 60, 22 * 60, 6 * 60, enabled = true))
        assertFalse(PingerMath.isWithinSchedule(6 * 60, 22 * 60, 6 * 60, enabled = true))
        // Equal times mean the whole day is open.
        assertTrue(PingerMath.isWithinSchedule(12 * 60, 600, 600, enabled = true))
        // Disabled schedule never pauses.
        assertTrue(PingerMath.isWithinSchedule(12 * 60, 1, 2, enabled = false))
    }

    @Test
    fun timeOfDay_parseAndFormat() {
        assertEquals(0, PingerMath.parseTimeOfDay("00:00"))
        assertEquals(22 * 60 + 30, PingerMath.parseTimeOfDay(" 22:30 "))
        assertEquals(23 * 60 + 59, PingerMath.parseTimeOfDay("23:59"))
        assertNull(PingerMath.parseTimeOfDay("24:00"))
        assertNull(PingerMath.parseTimeOfDay("12:60"))
        assertNull(PingerMath.parseTimeOfDay("12"))
        assertNull(PingerMath.parseTimeOfDay("ab:cd"))
        assertEquals("22:30", PingerMath.formatTimeOfDay(22 * 60 + 30))
        assertEquals("00:00", PingerMath.formatTimeOfDay(-10))
        assertEquals("23:59", PingerMath.formatTimeOfDay(99999))
    }

    @Test
    fun logRetentionAndNetworkKindCodes() {
        assertEquals(100, PingerMath.normaliseLogRetention(100))
        assertEquals(300, PingerMath.normaliseLogRetention(300))
        assertEquals(1000, PingerMath.normaliseLogRetention(1000))
        assertEquals(300, PingerMath.normaliseLogRetention(42))
        assertEquals(300, PingerMath.normaliseLogRetention(-1))
        assertEquals("wifi", PingerMath.networkKindCode("Wi-Fi"))
        assertEquals("mobile", PingerMath.networkKindCode("Mobile data"))
        assertEquals("ethernet", PingerMath.networkKindCode("Ethernet"))
        assertEquals("vpn", PingerMath.networkKindCode("VPN"))
        assertEquals("other", PingerMath.networkKindCode("Other"))
        assertEquals("unknown", PingerMath.networkKindCode("Unknown"))
        assertEquals("unknown", PingerMath.networkKindCode(""))
    }

    @Test
    fun nextDelayMs_clampsConfiguredIntervalToValidRange() {
        assertEquals(120_000L, PingerMath.nextDelayMs("ADAPTIVE", true, 75, 600))
        assertEquals(120_000L, PingerMath.nextDelayMs("ADAPTIVE", true, 75, 120))
        assertEquals(5_000L, PingerMath.nextDelayMs("ADAPTIVE", true, 75, 1))
    }
}
