package com.netoptimizer.app

import com.netoptimizer.app.util.normaliseHttpsUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UrlValidationTest {
    @Test
    fun acceptsValidHttpsUrlsAndTrimsWhitespace() {
        assertEquals("https://example.com", normaliseHttpsUrl("  https://example.com  "))
        assertEquals(
            "https://connectivitycheck.gstatic.com/generate_204",
            normaliseHttpsUrl("https://connectivitycheck.gstatic.com/generate_204"),
        )
        assertEquals("https://example.com:8443/health", normaliseHttpsUrl("https://example.com:8443/health"))
    }

    @Test
    fun rejectsNonHttpsSchemes() {
        assertNull(normaliseHttpsUrl("http://example.com"))
        assertNull(normaliseHttpsUrl("ftp://example.com"))
        assertNull(normaliseHttpsUrl("example.com"))
        assertNull(normaliseHttpsUrl(""))
    }

    @Test
    fun rejectsMissingHostOrTooShortUrls() {
        assertNull(normaliseHttpsUrl("https://"))
        assertNull(normaliseHttpsUrl("https:// "))
        assertNull(normaliseHttpsUrl("https:///path"))
        assertNull(normaliseHttpsUrl("https://?query=1"))
    }

    @Test
    fun rejectsMalformedUrls() {
        assertNull(normaliseHttpsUrl("https://exa mple.com"))
        assertNull(normaliseHttpsUrl("https://example.com:notaport"))
    }
}
