package com.netoptimizer.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {
    @Test
    fun formatBytes_scalesUnits() {
        assertEquals("0 B", formatBytes(0))
        assertEquals("1023 B", formatBytes(1023))
        assertEquals("1 KB", formatBytes(1024))
        assertEquals("5 KB", formatBytes(5 * 1024))
        assertEquals("2 MB", formatBytes(2 * 1024 * 1024))
    }

    @Test
    fun formatDuration_formatsSecondsMinutesHours() {
        assertEquals("0s", formatDuration(0))
        assertEquals("59s", formatDuration(59))
        assertEquals("1m 0s", formatDuration(60))
        assertEquals("2m 5s", formatDuration(125))
        assertEquals("1h 0m", formatDuration(3600))
        assertEquals("2h 3m", formatDuration(7380))
        assertEquals("0s", formatDuration(-5))
    }

    @Test
    fun hostOf_extractsHost() {
        assertEquals("example.com", hostOf("https://example.com/health"))
        assertEquals("localhost", hostOf("https://localhost:8443/generate_204"))
        assertEquals("fallback.example", hostOf("not a url //fallback.example/path"))
    }

    @Test
    fun intOrDash_hidesNegativeValues() {
        assertEquals("—", intOrDash(-1))
        assertEquals("0", intOrDash(0))
        assertEquals("42", intOrDash(42))
    }
}
