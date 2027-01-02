package com.netoptimizer.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsBackupV2Test {
    private fun fullSettings() =
        BackupSettings(
            intervalSeconds = 30,
            targetUrl = "https://example.com/health",
            guardianMode = "RADIO_WARM",
            multiTarget = false,
            alertEnabled = false,
            alertSound = true,
            startOnBoot = true,
            language = "ta",
            customTargets = "https://one.example/a\nhttps://two.example/b",
            pureBlack = true,
            recoveryAlert = false,
            wifiOnly = true,
            pauseMetered = true,
            pauseBatterySaver = true,
            probeTimeoutMs = 5000,
            logRetention = 1000,
            adBlockEnabled = true,
            adBlockFilter = "strict",
            adBlockUpstream = "quad9",
            adBlockAllowlist = "safe.example.com",
            adBlockCustomBlocklist = "ads.example.org\ntracker.example.net",
            scheduleEnabled = true,
            scheduleStartMinutes = 22 * 60,
            scheduleEndMinutes = 6 * 60,
            themeMode = "light",
            dynamicColor = true,
            probeMode = "tcp",
        )

    @Test
    fun encodeBundle_roundTripsAllFieldsHistoryAndLogs() {
        val history = SessionHistory.add("", SessionSummary(1000L, 60L, 5, 5, 0, 30, 100, 1, 20L, "wifi"))
        val logs = "01-02 10:00:00  [CONNECTED]  HEAD https://example.com · 30 ms"
        val bundle = BackupBundle(settings = fullSettings(), history = history, logs = logs)
        val encoded = SettingsBackup.encodeBundle(bundle)
        assertTrue(encoded.startsWith(SettingsBackup.HEADER_V2))
        assertTrue(encoded.contains("history_b64="))
        assertTrue(encoded.contains("logs_b64="))
        val decoded = SettingsBackup.decodeBundle(encoded)
        assertNotNull(decoded)
        assertEquals(bundle.settings, decoded!!.settings)
        assertEquals(history, decoded.history)
        assertEquals(logs, decoded.logs)
    }

    @Test
    fun encodeWithoutData_omitsHistoryAndLogs() {
        val decoded = SettingsBackup.decodeBundle(SettingsBackup.encode(fullSettings()))
        assertNotNull(decoded)
        assertNull(decoded!!.history)
        assertNull(decoded.logs)
        assertEquals(fullSettings(), decoded.settings)
    }

    @Test
    fun decodeV1Backup_appliesDefaultsForNewFields() {
        val raw =
            listOf(
                SettingsBackup.HEADER,
                "interval_seconds=15",
                "target_url=https://example.com",
                "guardian_mode=ADAPTIVE",
                "multi_target=true",
                "alert_enabled=true",
                "alert_sound=true",
                "start_on_boot=false",
                "app_language=system",
                "pure_black=false",
            ).joinToString("\n")
        val decoded = SettingsBackup.decodeBundle(raw)
        assertNotNull(decoded)
        val settings = decoded!!.settings
        assertEquals(15, settings.intervalSeconds)
        assertTrue(settings.recoveryAlert)
        assertFalse(settings.wifiOnly)
        assertFalse(settings.adBlockEnabled)
        assertEquals("standard", settings.adBlockFilter)
        assertEquals("cloudflare", settings.adBlockUpstream)
        assertEquals(3500, settings.probeTimeoutMs)
        assertEquals(300, settings.logRetention)
        assertEquals("dark", settings.themeMode)
        assertEquals("https", settings.probeMode)
        assertFalse(settings.scheduleEnabled)
        assertNull(decoded.history)
        assertNull(decoded.logs)
    }

    @Test
    fun decodeV2_sanitisesInvalidEnumsListsAndBase64() {
        val raw =
            listOf(
                SettingsBackup.HEADER_V2,
                "interval_seconds=10",
                "target_url=https://example.com/health",
                "guardian_mode=ADAPTIVE",
                "ad_block_enabled=true",
                "ad_block_filter=extreme",
                "ad_block_upstream=isp",
                "ad_block_allowlist=safe.example.com,bad value,SAFE.example.com",
                "ad_block_blocklist=0.0.0.0 ads.example.com",
                "theme_mode=neon",
                "probe_mode=udp",
                "log_retention=7",
                "probe_timeout_ms=99999",
                "schedule_start_minutes=-5",
                "schedule_end_minutes=5000",
                "history_b64=not-base64!!",
                "logs_b64=$$$",
            ).joinToString("\n")
        val decoded = SettingsBackup.decodeBundle(raw)
        assertNotNull(decoded)
        val settings = decoded!!.settings
        assertEquals("standard", settings.adBlockFilter)
        assertEquals("cloudflare", settings.adBlockUpstream)
        assertEquals("safe.example.com", settings.adBlockAllowlist)
        assertEquals("ads.example.com", settings.adBlockCustomBlocklist)
        assertEquals("dark", settings.themeMode)
        assertEquals("https", settings.probeMode)
        assertEquals(300, settings.logRetention)
        assertEquals(10_000, settings.probeTimeoutMs)
        assertEquals(0, settings.scheduleStartMinutes)
        assertEquals(1439, settings.scheduleEndMinutes)
        assertNull(decoded.history)
        assertNull(decoded.logs)
    }
}
