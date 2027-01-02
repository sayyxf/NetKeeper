package com.netoptimizer.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.netoptimizer.app.data.SessionHistory
import com.netoptimizer.app.data.SessionSummary
import com.netoptimizer.app.data.TargetResult
import com.netoptimizer.app.data.TargetResults
import com.netoptimizer.app.data.readHomeSnapshot
import com.netoptimizer.app.service.NetworkGuardianService
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en")
class RobolectricAndroidTest {
    @After
    fun resetLocale() {
        Locale.setDefault(Locale.ENGLISH)
    }

    private fun prefs(context: Context) = context.getSharedPreferences(NetworkGuardianService.PREFS, Context.MODE_PRIVATE)

    @Test
    fun defaultLocaleUsesEnglishStrings() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Home", context.getString(R.string.nav_home))
        assertEquals("Settings", context.getString(R.string.nav_settings))
    }

    @Test
    @Config(qualifiers = "ta")
    fun tamilLocaleUsesTamilStrings() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("முகப்பு", context.getString(R.string.nav_home))
        assertEquals("அமைப்புகள்", context.getString(R.string.nav_settings))
        assertEquals("கீப்-அலைவ் செயலில்", context.getString(R.string.keepalive_active))
    }

    @Test
    fun localeHelperAppliesInAppOverride() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        prefs(context)
            .edit()
            .putString(NetworkGuardianService.KEY_LANGUAGE, LocaleHelper.TAMIL)
            .commit()
        try {
            val wrapped = LocaleHelper.wrap(context)
            assertEquals("முகப்பு", wrapped.getString(R.string.nav_home))
        } finally {
            prefs(context).edit().remove(NetworkGuardianService.KEY_LANGUAGE).commit()
        }
    }

    @Test
    fun homeSnapshotReadsAllFieldsFromPreferences() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = prefs(context)
        val results =
            listOf(
                TargetResult("https://a.example/204", true, 31L, "HEAD"),
                TargetResult("https://b.example/x", false, null, "ERROR"),
            )
        val summary = SessionSummary(1000L, 60L, 5, 5, 0, 20, 100)
        prefs
            .edit()
            .clear()
            .putString(NetworkGuardianService.KEY_LAST_STATUS, "CONNECTED")
            .putString(NetworkGuardianService.KEY_LAST_LATENCY, "42")
            .putInt(NetworkGuardianService.KEY_TOTAL, 4)
            .putInt(NetworkGuardianService.KEY_SCORE, 95)
            .putBoolean(NetworkGuardianService.KEY_CAPTIVE_PORTAL, true)
            .putString(NetworkGuardianService.KEY_LATENCY_SAMPLES, "10,20,30")
            .putString(NetworkGuardianService.KEY_TARGET_RESULTS, TargetResults.encode(results))
            .putLong(NetworkGuardianService.KEY_OUTAGE_STARTED_AT, 1_000L)
            .putLong(NetworkGuardianService.KEY_LAST_OUTAGE_MS, 180_000L)
            .putInt(NetworkGuardianService.KEY_OUTAGE_COUNT, 2)
            .putString(
                NetworkGuardianService.KEY_SESSION_HISTORY,
                SessionHistory.add("", summary),
            ).commit()

        val snapshot = readHomeSnapshot(prefs)
        assertEquals("CONNECTED", snapshot.status)
        assertEquals("42", snapshot.latency)
        assertEquals(4, snapshot.total)
        assertEquals(95, snapshot.score)
        assertEquals(true, snapshot.captivePortal)
        assertEquals(listOf(10L, 20L, 30L), snapshot.latencySamples)
        assertEquals(results, snapshot.targetResults)
        assertEquals(listOf(summary), snapshot.recentSessions)
        assertEquals(1_000L, snapshot.outageStartedAt)
        assertEquals(180_000L, snapshot.lastOutageMs)
        assertEquals(2, snapshot.outageCount)
    }

    @Test
    fun parseLatencySamples_ignoresGarbageAndKeepsLastThirty() {
        val raw = (1..35).joinToString(",") + ",bad" + ","
        val samples =
            com.netoptimizer.app.data
                .parseLatencySamples(raw)
        assertEquals(30, samples.size)
        assertEquals(6L, samples.first())
        assertEquals(35L, samples.last())
    }
}
