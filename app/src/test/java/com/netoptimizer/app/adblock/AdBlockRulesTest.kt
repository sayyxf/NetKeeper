package com.netoptimizer.app.adblock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdBlockRulesTest {
    private fun query(
        domain: String,
        id: Int = 0x1234,
    ): ByteArray {
        val bytes = ArrayList<Byte>()
        bytes.add(((id shr 8) and 0xFF).toByte())
        bytes.add((id and 0xFF).toByte())
        // Standard query with RD set.
        bytes.add(0x01)
        bytes.add(0x00)
        bytes.add(0x00)
        bytes.add(0x01)
        repeat(6) { bytes.add(0x00) }
        domain.split('.').forEach { label ->
            bytes.add(label.length.toByte())
            label.forEach { bytes.add(it.code.toByte()) }
        }
        bytes.add(0x00)
        bytes.add(0x00)
        bytes.add(0x01) // QTYPE A
        bytes.add(0x00)
        bytes.add(0x01) // QCLASS IN
        return bytes.toByteArray()
    }

    @Test
    fun normaliseDomain_handlesHostsAndAdblockSyntax() {
        assertEquals("ads.example.com", AdBlockRules.normaliseDomain("0.0.0.0 Ads.Example.COM"))
        assertEquals("tracker.example.com", AdBlockRules.normaliseDomain("||tracker.example.com^"))
        assertEquals("cdn.example.com", AdBlockRules.normaliseDomain("*.cdn.example.com"))
        assertEquals("example.com", AdBlockRules.normaliseDomain("  example.com.  "))
        assertNull(AdBlockRules.normaliseDomain(""))
        assertNull(AdBlockRules.normaliseDomain("# comment"))
        assertNull(AdBlockRules.normaliseDomain("! adblock comment"))
        assertNull(AdBlockRules.normaliseDomain("127.0.0.1 localhost"))
        assertNull(AdBlockRules.normaliseDomain("0.0.0.0 localhost"))
        assertNull(AdBlockRules.normaliseDomain("http://bad.example"))
        assertNull(AdBlockRules.normaliseDomain("1.2.3.4"))
        assertNull(AdBlockRules.normaliseDomain("notadomain"))
    }

    @Test
    fun parseDomainList_deduplicatesAndNormalises() {
        val parsed =
            AdBlockRules.parseDomainList(
                """
                0.0.0.0 ads.example.com
                # comment
                ADS.example.com
                ||tracker.example.net^
                localhost
                """.trimIndent(),
            )
        assertEquals(listOf("ads.example.com", "tracker.example.net"), parsed.toList())
    }

    @Test
    fun isBlocked_matchesSubdomainsAndAllowlistWins() {
        val blocklist = setOf("ads.example.com", "doubleclick.net")
        val allowlist = setOf("safe.doubleclick.net")
        val custom = setOf("custom.test.example")
        assertTrue(AdBlockRules.isBlocked("ads.example.com", blocklist, allowlist, custom))
        assertTrue(AdBlockRules.isBlocked("banner.ads.example.com", blocklist, allowlist, custom))
        assertTrue(AdBlockRules.isBlocked("doubleclick.net", blocklist, allowlist, custom))
        assertFalse(AdBlockRules.isBlocked("safe.doubleclick.net", blocklist, allowlist, custom))
        assertFalse(AdBlockRules.isBlocked("sub.safe.doubleclick.net", blocklist, allowlist, custom))
        assertTrue(AdBlockRules.isBlocked("x.custom.test.example", blocklist, allowlist, custom))
        assertFalse(AdBlockRules.isBlocked("example.org", blocklist, allowlist, custom))
        assertFalse(AdBlockRules.isBlocked("ads.example.com", blocklist, setOf("example.com"), custom))
        assertTrue(AdBlockRules.isBlocked("ads.example.com", blocklist, emptySet()))
    }

    @Test
    fun domainMatches_isExactOrSubdomainOnly() {
        assertTrue(AdBlockRules.domainMatches("ads.example.com", "ads.example.com"))
        assertTrue(AdBlockRules.domainMatches("a.ads.example.com", "ads.example.com"))
        assertFalse(AdBlockRules.domainMatches("badads.example.com", "ads.example.com"))
        assertFalse(AdBlockRules.domainMatches("example.com", "ads.example.com"))
    }

    @Test
    fun parseQuery_readsQuestionAndEndOffset() {
        val packet = query("Ads.Example.COM")
        val parsed = AdBlockRules.parseQuery(packet)
        assertNotNull(parsed)
        assertEquals(0x1234, parsed!!.transactionId)
        assertEquals("ads.example.com", parsed.domain)
        assertEquals(1, parsed.qType)
        assertEquals(1, parsed.qClass)
        assertEquals(packet.size, parsed.questionEnd)
    }

    @Test
    fun parseQuery_rejectsResponsesAndMalformedPackets() {
        val packet = query("example.com")
        val response = packet.copyOf()
        response[2] = (response[2].toInt() or 0x80).toByte()
        assertNull(AdBlockRules.parseQuery(response))
        assertNull(AdBlockRules.parseQuery(ByteArray(4)))
        assertNull(AdBlockRules.parseQuery(ByteArray(12)))
        val truncated = query("example.com").copyOf(15)
        assertNull(AdBlockRules.parseQuery(truncated))
    }

    @Test
    fun buildErrorResponse_setsNxdomainAndEchoesQuestion() {
        val packet = query("tracker.example.com", id = 0xABCD)
        val parsed = AdBlockRules.parseQuery(packet)!!
        val response = AdBlockRules.buildErrorResponse(packet, parsed.questionEnd, AdBlockRules.RCODE_NXDOMAIN)
        assertEquals(packet.size, response.size)
        assertEquals(0xABCD, AdBlockRules.u16(response, 0))
        assertEquals(0x8183, AdBlockRules.u16(response, 2))
        assertEquals(1, AdBlockRules.u16(response, 4))
        assertEquals(0, AdBlockRules.u16(response, 6))
        assertEquals(0, AdBlockRules.u16(response, 8))
        assertEquals(0, AdBlockRules.u16(response, 10))
        assertEquals("tracker.example.com", AdBlockRules.parseQuery(packet)!!.domain)
        assertNull(AdBlockRules.parseQuery(response))
    }

    @Test
    fun engine_filtersAndExposesUpstream() {
        val engine =
            AdBlockEngine.fromLists(
                blocklist = setOf("ads.example.com"),
                allowlist = emptySet(),
                customBlocklist = setOf("custom.example.org"),
            )
        assertTrue(engine.shouldBlock("img.ads.example.com"))
        assertTrue(engine.shouldBlock("custom.example.org"))
        assertFalse(engine.shouldBlock("example.com"))
        assertEquals(2, engine.filterSize)
        assertEquals(AdBlockEngine.FILTER_STRICT, AdBlockEngine.normaliseFilter("strict"))
        assertEquals(AdBlockEngine.FILTER_STANDARD, AdBlockEngine.normaliseFilter("unknown"))
        assertEquals(AdBlockEngine.ASSET_STRICT, AdBlockEngine.assetForFilter("strict"))
        assertEquals(AdBlockEngine.ASSET_STANDARD, AdBlockEngine.assetForFilter("standard"))
        assertEquals("1.1.1.1", AdBlockEngine.upstreamAddress("cloudflare"))
        assertEquals("8.8.8.8", AdBlockEngine.upstreamAddress("google"))
        assertEquals("9.9.9.9", AdBlockEngine.upstreamAddress("quad9"))
        assertEquals("1.1.1.1", AdBlockEngine.upstreamAddress("garbage"))
    }
}
