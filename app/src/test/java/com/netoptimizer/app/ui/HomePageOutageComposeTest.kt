package com.netoptimizer.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.netoptimizer.app.data.HomeSnapshot
import com.netoptimizer.app.ui.theme.SayyxfTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en")
class HomePageOutageComposeTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun snapshot(
        status: String,
        outageStartedAt: Long,
        lastOutageMs: Long,
    ) = HomeSnapshot(
        status = status,
        latency = "",
        total = 12,
        loss = 0,
        jitter = 0,
        score = 0,
        networkState = "Lost",
        networkKind = "Unknown",
        primaryStatus = "UNREACHABLE",
        sessionLoss = 0,
        responseBytes = 1024L,
        method = "ERROR",
        targetUrl = "https://connectivitycheck.gstatic.com/generate_204",
        latencySamples = emptyList(),
        captivePortal = false,
        sessionStartedAt = outageStartedAt - 60_000L,
        nextProbeAt = outageStartedAt + 5_000L,
        lastProbeAt = outageStartedAt,
        dnsMs = -1,
        tcpMs = -1,
        tlsMs = -1,
        ttfbMs = -1,
        targetResults = emptyList(),
        recentSessions = emptyList(),
        outageStartedAt = outageStartedAt,
        lastOutageMs = lastOutageMs,
        outageCount = 1,
    )

    @Test
    fun outageStateShowsProtectedCountdown() {
        val now = 1_000_000L
        composeRule.setContent {
            SayyxfTheme {
                HomePage(
                    enabled = true,
                    snapshot = snapshot("OUTAGE", outageStartedAt = now, lastOutageMs = 0L),
                    now = now,
                    onToggle = {},
                    openSettings = {},
                )
            }
        }
        composeRule.onNodeWithText("OUTAGE · PROTECTED").performScrollTo().assertIsDisplayed()
        composeRule
            .onNodeWithText("Outage guard active", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Network dropped — I am on it").performScrollTo().assertIsDisplayed()
        composeRule
            .onNodeWithText("Outage guard is protecting your session")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun connectedStateShowsLastRecoveredOutage() {
        val now = 1_000_000L
        composeRule.setContent {
            SayyxfTheme {
                HomePage(
                    enabled = true,
                    snapshot = snapshot("CONNECTED", outageStartedAt = 0L, lastOutageMs = 180_000L),
                    now = now,
                    onToggle = {},
                    openSettings = {},
                )
            }
        }
        composeRule.onNodeWithText("CONNECTED").performScrollTo().assertIsDisplayed()
        composeRule
            .onNodeWithText("Last outage recovered in 3m 0s", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }
}
