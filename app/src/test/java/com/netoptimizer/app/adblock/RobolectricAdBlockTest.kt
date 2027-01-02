package com.netoptimizer.app.adblock

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.netoptimizer.app.R
import com.netoptimizer.app.data.DiagnosticsReport
import com.netoptimizer.app.service.NetworkGuardianService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en")
class RobolectricAdBlockTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun prefs() = context.getSharedPreferences(NetworkGuardianService.PREFS, Context.MODE_PRIVATE)

    @Test
    fun controller_savesNormalisedRulesAndResetsStats() {
        prefs().edit().clear().commit()
        AdBlockController.saveConfig(
            context = context,
            filter = "strict",
            upstream = "quad9",
            allowlist = "0.0.0.0 Safe.Example.com\n# note\nsafe.example.com",
            customBlocklist = "||ads.example.org^\nbad value",
        )
        val prefs = prefs()
        assertEquals("strict", prefs.getString(AdBlockController.KEY_FILTER, ""))
        assertEquals("quad9", prefs.getString(AdBlockController.KEY_UPSTREAM, ""))
        assertEquals("safe.example.com", prefs.getString(AdBlockController.KEY_ALLOWLIST, ""))
        assertEquals("ads.example.org", prefs.getString(AdBlockController.KEY_CUSTOM_BLOCKLIST, ""))
        assertEquals(300, AdBlockController.logRetention(prefs))
        prefs
            .edit()
            .putInt(NetworkGuardianService.KEY_LOG_RETENTION, 1000)
            .putLong(AdBlockController.KEY_BLOCKED, 7L)
            .putLong(AdBlockController.KEY_ALLOWED, 3L)
            .putLong(AdBlockController.KEY_TOTAL, 10L)
            .putString(AdBlockController.KEY_RECENT, "ads.example.org · 12:00")
            .apply()
        assertEquals(1000, AdBlockController.logRetention(prefs))
        AdBlockController.resetStats(context)
        assertEquals(0L, prefs.getLong(AdBlockController.KEY_BLOCKED, -1L))
        assertEquals(0L, prefs.getLong(AdBlockController.KEY_ALLOWED, -1L))
        assertEquals(0L, prefs.getLong(AdBlockController.KEY_TOTAL, -1L))
        assertFalse(prefs.contains(AdBlockController.KEY_RECENT))
    }

    @Test
    fun engine_loadsBundledFilterAndAppliesUserRules() {
        prefs()
            .edit()
            .clear()
            .putString(AdBlockController.KEY_FILTER, "standard")
            .putString(AdBlockController.KEY_ALLOWLIST, "allowed.example.com")
            .putString(AdBlockController.KEY_CUSTOM_BLOCKLIST, "ads.test.example")
            .commit()
        val engine = AdBlockEngine.load(context, prefs())
        assertTrue(engine.filterSize > 10_000)
        assertTrue(engine.shouldBlock("sub.ads.test.example"))
        assertFalse(engine.shouldBlock("allowed.example.com"))
        assertFalse(engine.shouldBlock("example.com"))
    }

    @Test
    fun engine_runningRequiresFreshHeartbeat() {
        val prefs = prefs()
        prefs
            .edit()
            .clear()
            .putBoolean(AdBlockController.KEY_RUNNING, true)
            .putLong(AdBlockController.KEY_HEARTBEAT, 1_000L)
            .commit()
        assertTrue(AdBlockEngine.isRunning(prefs, now = 1_000L + AdBlockController.HEARTBEAT_STALE_MS))
        assertFalse(AdBlockEngine.isRunning(prefs, now = 1_001L + AdBlockController.HEARTBEAT_STALE_MS))
        prefs.edit().putBoolean(AdBlockController.KEY_RUNNING, false).commit()
        assertFalse(AdBlockEngine.isRunning(prefs, now = 1_000L))
    }

    @Test
    fun diagnosticsReport_containsMonitoringAdBlockAndHealthSections() {
        val prefs = prefs()
        prefs
            .edit()
            .clear()
            .putBoolean(NetworkGuardianService.KEY_ENABLED, true)
            .putBoolean(AdBlockController.KEY_ENABLED, true)
            .putLong(AdBlockController.KEY_BLOCKED, 12L)
            .putString(NetworkGuardianService.KEY_LOGS, "01-02 10:00:00  [CONNECTED]  HEAD https://example.com")
            .commit()
        val report = DiagnosticsReport.build(context, prefs, now = 1_700_000_000_000L)
        assertTrue(report.contains("NetKeeper diagnostics report"))
        assertTrue(report.contains("[Monitoring]"))
        assertTrue(report.contains("[Ad block]"))
        assertTrue(report.contains("blocked=12"))
        assertTrue(report.contains("[Health]"))
        assertTrue(report.contains("HEAD https://example.com"))
    }

    @Test
    @Config(qualifiers = "ta")
    fun tamilLocaleHasAdBlockStrings() {
        assertEquals("கவசம்", context.getString(R.string.nav_shield))
        assertEquals("விளம்பர தடுப்பு", context.getString(R.string.adblock_title))
        assertTrue(context.getString(R.string.adblock_status_on, "ஸ்டாண்டர்ட்").contains("ஸ்டாண்டர்ட்"))
    }
}
