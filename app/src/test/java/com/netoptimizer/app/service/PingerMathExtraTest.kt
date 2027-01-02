package com.netoptimizer.app.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PingerMathExtraTest {
    @Test
    fun buildTargetList_ordersDeduplicatesAndCaps() {
        val primary = "https://primary.example/204"
        val extras = listOf("https://extra.example/a", "https://extra.example/b", primary)
        val withFallback = PingerMath.buildTargetList(primary, extras, multiTarget = true)
        assertEquals(
            listOf(
                primary,
                "https://extra.example/a",
                "https://extra.example/b",
                NetworkGuardianService.DEFAULT_TARGET,
                NetworkGuardianService.CLOUDFLARE_TARGET,
            ),
            withFallback,
        )
        val withoutFallback = PingerMath.buildTargetList(primary, extras, multiTarget = false)
        assertEquals(
            listOf(primary, "https://extra.example/a", "https://extra.example/b"),
            withoutFallback,
        )
        val capped =
            PingerMath.buildTargetList(
                primary,
                (1..10).map { "https://extra$it.example/a" },
                multiTarget = true,
            )
        assertEquals(PingerMath.MAX_TARGETS, capped.size)
        assertEquals(primary, capped.first())
        // Extras above the limit must never push the multi-target fallbacks out of the list.
        assertTrue(capped.contains(NetworkGuardianService.DEFAULT_TARGET))
        assertTrue(capped.contains(NetworkGuardianService.CLOUDFLARE_TARGET))
        assertEquals(
            listOf(
                primary,
                "https://extra1.example/a",
                "https://extra2.example/a",
                "https://extra3.example/a",
                NetworkGuardianService.DEFAULT_TARGET,
                NetworkGuardianService.CLOUDFLARE_TARGET,
            ),
            capped,
        )
    }

    @Test
    fun isCaptivePortal_detectsForeignRedirects() {
        assertFalse(PingerMath.isCaptivePortal("https://example.com/204", null))
        assertFalse(PingerMath.isCaptivePortal("https://example.com/204", "https://example.com/204"))
        assertFalse(PingerMath.isCaptivePortal("https://example.com/204", "https://www.example.com/204"))
        assertTrue(PingerMath.isCaptivePortal("https://example.com/204", "http://example.com/login"))
        assertTrue(PingerMath.isCaptivePortal("https://example.com/204", "https://wifi.portal.local/login"))
        assertFalse(PingerMath.isCaptivePortal("https://example.com/204", "not a url"))
    }
}
