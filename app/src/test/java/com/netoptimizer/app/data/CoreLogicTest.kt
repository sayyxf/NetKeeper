package com.netoptimizer.app.data

import com.netoptimizer.app.service.NetworkGuardianService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreLogicTest {
    @Test
    fun logParser_parsesTypesAndFilters() {
        val logs =
            listOf(
                "01-02 14:05:31  [CONNECTED]  HEAD https://example.com · 42 ms · score 100",
                "01-02 14:05:18  [NETWORK]  Wi-Fi available",
                "01-02 14:04:59  [RECOVERY]  Manual network revalidation started",
                "01-02 14:04:50  [PORTAL]  Redirect detected",
                "01-02 14:04:40  [STATS]  Session counters reset",
            ).joinToString("\n")
        val parsed = LogParser.parse("01-02 14:05:31  [CONNECTED]  HEAD https://example.com")
        assertEquals("01-02 14:05:31", parsed.timestamp)
        assertEquals("CONNECTED", parsed.type)
        assertEquals(LogCategory.PROBES, parsed.category)
        assertEquals(LogCategory.NETWORK, LogParser.parse("01-02 14:05:18  [NETWORK]  Wi-Fi available").category)
        assertEquals(LogCategory.EVENTS, LogParser.parse("01-02 14:04:50  [PORTAL]  x").category)

        assertEquals(5, LogParser.filter(logs, "", LogCategory.ALL).size)
        assertEquals(1, LogParser.filter(logs, "", LogCategory.NETWORK).size)
        assertEquals(3, LogParser.filter(logs, "", LogCategory.EVENTS).size)
        assertEquals(1, LogParser.filter(logs, "", LogCategory.PROBES).size)
        assertEquals(1, LogParser.filter(logs, "example.com", LogCategory.ALL).size)
        assertEquals(0, LogParser.filter(logs, "example.com", LogCategory.EVENTS).size)
        assertEquals(1, LogParser.filter(logs, "RECOVER", LogCategory.ALL).size)
        assertEquals(1, LogParser.filter(logs, "WI-FI", LogCategory.NETWORK).size)
    }

    @Test
    fun logParser_outageAndResumeEventsAreEvents() {
        assertEquals(LogCategory.EVENTS, LogParser.parse("01-02 14:05:31  [OUTAGE]  Network lost").category)
        assertEquals(LogCategory.EVENTS, LogParser.parse("01-02 14:05:31  [RECOVERED]  Network restored").category)
        assertEquals(LogCategory.EVENTS, LogParser.parse("01-02 14:05:31  [RESUME]  Service restarted").category)
        assertTrue(
            LogParser
                .filter(
                    "01-02 14:05:31  [OUTAGE]  Network lost\n01-02 14:05:32  [RECOVERED]  back\n",
                    "",
                    LogCategory.EVENTS,
                ).size == 2,
        )
    }

    @Test
    fun sessionHistory_roundTripAndLimit() {
        val first = SessionSummary(1000L, 60L, 10, 9, 10, 42, 88)
        val second = SessionSummary(2000L, 120L, 20, 20, 0, 31, 100)
        val encoded = SessionHistory.add(SessionHistory.add("", first), second)
        val decoded = SessionHistory.decode(encoded)
        assertEquals(listOf(second, first), decoded)
        // Adding a new summary when full keeps only the newest [max] entries.
        assertEquals(listOf(first), SessionHistory.decode(SessionHistory.add(encoded, first, max = 1)))
        assertEquals(2, SessionHistory.decode(SessionHistory.add(encoded, first, max = 2)).size)
        assertTrue(SessionHistory.decode("garbage\n1|2|3").isEmpty())
        assertTrue(SessionHistory.decode("").isEmpty())

        val csv = SessionHistory.toCsv(listOf(first, second))
        val rows = csv.lines()
        assertEquals(3, rows.size)
        assertEquals(
            "started_at_utc,duration_seconds,total_probes,successful_probes,loss_percent,average_latency_ms,score",
            rows[0],
        )
        assertEquals("1970-01-01T00:00:01Z,60,10,9,10,42,88", rows[1])
        assertEquals("1970-01-01T00:00:02Z,120,20,20,0,31,100", rows[2])
    }

    @Test
    fun targetResults_roundTrip() {
        val results =
            listOf(
                TargetResult("https://a.example/204", true, 42L, "HEAD"),
                TargetResult("https://b.example/x", false, null, "ERROR"),
            )
        val decoded = TargetResults.decode(TargetResults.encode(results))
        assertEquals(results, decoded)
        assertTrue(TargetResults.decode("bad").isEmpty())
    }

    @Test
    fun settingsBackup_roundTripAndValidation() {
        val settings =
            BackupSettings(
                intervalSeconds = 10,
                targetUrl = "https://example.com/health",
                guardianMode = NetworkGuardianService.MODE_GAMING,
                multiTarget = false,
                alertEnabled = false,
                alertSound = false,
                startOnBoot = true,
                language = "ta",
                customTargets = "https://one.example/a\nhttps://two.example/b",
                pureBlack = true,
            )
        val decoded = SettingsBackup.decode(SettingsBackup.encode(settings))
        assertEquals(settings.copy(customTargets = "https://one.example/a\nhttps://two.example/b"), decoded)

        assertNull(SettingsBackup.decode("random text"))
        val tampered =
            SettingsBackup
                .encode(settings)
                .replace("target_url=https://example.com/health", "target_url=http://insecure.example")
        assertNull(SettingsBackup.decode(tampered))
        val badMode =
            SettingsBackup
                .encode(settings)
                .replace("guardian_mode=GAMING", "guardian_mode=WHATEVER")
        assertNull(SettingsBackup.decode(badMode))
    }

    @Test
    fun settingsBackup_clampsIntervalAndDropsInvalidCustomTargets() {
        val raw =
            listOf(
                SettingsBackup.HEADER,
                "interval_seconds=999",
                "target_url=https://example.com",
                "guardian_mode=ADAPTIVE",
                "custom_targets=http://bad.example,https://ok.example/x",
            ).joinToString("\n")
        val decoded = SettingsBackup.decode(raw)
        assertNotNull(decoded)
        assertEquals(60, decoded!!.intervalSeconds)
        assertEquals("https://ok.example/x", decoded.customTargets)
        assertEquals("system", decoded.language)
        assertTrue(decoded.multiTarget)
        assertTrue(decoded.alertEnabled)
        assertTrue(decoded.alertSound)
        assertFalse(decoded.startOnBoot)
        assertFalse(decoded.pureBlack)
    }
}
