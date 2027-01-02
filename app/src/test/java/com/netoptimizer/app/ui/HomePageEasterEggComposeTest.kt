package com.netoptimizer.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
class HomePageEasterEggComposeTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun snapshot() =
        HomeSnapshot(
            status = "CONNECTED",
            latency = "42",
            total = 12,
            loss = 0,
            jitter = 3,
            score = 96,
            networkState = "Validated",
            networkKind = "Wi-Fi",
            primaryStatus = "REACHABLE",
            sessionLoss = 0,
            responseBytes = 1024L,
            method = "HEAD",
            targetUrl = "https://connectivitycheck.gstatic.com/generate_204",
            latencySamples = listOf(40L, 42L),
            captivePortal = false,
            sessionStartedAt = 1_000_000L - 60_000L,
            nextProbeAt = 1_000_000L + 15_000L,
            lastProbeAt = 1_000_000L,
            dnsMs = 4,
            tcpMs = 12,
            tlsMs = 18,
            ttfbMs = 30,
            targetResults = emptyList(),
            recentSessions = emptyList(),
            outageStartedAt = 0L,
            lastOutageMs = 0L,
            outageCount = 0,
        )

    @Test
    fun mascotTapsShowThreeReactionsThenEasterEgg() {
        composeRule.setContent {
            SayyxfTheme {
                HomePage(
                    enabled = true,
                    snapshot = snapshot(),
                    now = 1_000_000L,
                    onToggle = {},
                    openSettings = {},
                )
            }
        }
        val mascot = composeRule.onNodeWithTag(NETWORK_MASCOT_TEST_TAG)

        mascot.performClick()
        composeRule.onNodeWithText("Hehe, that tickles!").assertIsDisplayed()

        mascot.performClick()
        composeRule.onNodeWithText("Wink wink! Signal is strong.").assertIsDisplayed()

        mascot.performClick()
        composeRule.onNodeWithText("Sparkle mode: activated!").assertIsDisplayed()

        mascot.performClick()
        composeRule.onNodeWithText("Founder Mode unlocked").assertIsDisplayed()
        composeRule
            .onNodeWithText("Built with ❤️ by Sayyaf", substring = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText("Nice!").performClick()
        composeRule.onNodeWithText("Founder Mode unlocked").assertDoesNotExist()

        // After dismissing the easter egg, the next tap starts the cute reactions again.
        mascot.performScrollTo()
        mascot.performClick()
        composeRule.onNodeWithText("Hehe, that tickles!").assertIsDisplayed()
    }
}
