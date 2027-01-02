package com.netoptimizer.app.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.netoptimizer.app.data.HealthStats
import com.netoptimizer.app.data.SessionSummary
import com.netoptimizer.app.ui.theme.SayyxfTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en")
class HistoryPageComposeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun rendersSessionSummaryAndExportButton() {
        val session =
            SessionSummary(
                startedAt = 0L,
                durationSeconds = 60L,
                totalProbes = 12,
                successProbes = 12,
                lossPercent = 0,
                averageLatencyMs = 40,
                score = 98,
            )
        composeRule.setContent {
            SayyxfTheme {
                HistoryPage(sessions = listOf(session), onClear = {})
            }
        }
        composeRule.onNodeWithText("Session history").assertIsDisplayed()
        composeRule.onNodeWithText("Export CSV").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Export JSON").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun emptyHistoryShowsEmptyState() {
        composeRule.setContent {
            SayyxfTheme {
                HistoryPage(sessions = emptyList(), onClear = {})
            }
        }
        composeRule.onNodeWithText("Session history").assertIsDisplayed()
        composeRule.onNodeWithText("HEALTH OVERVIEW").assertIsDisplayed()
        composeRule
            .onNodeWithText(
                "No completed sessions yet. Start and stop monitoring to record a summary.",
            ).performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun healthOverviewRendersAggregatesForRecentProbes() {
        val now = 1_700_000_000_000L
        var raw = ""
        repeat(4) { index ->
            raw = HealthStats.recordProbe(raw, now - index * 60_000L, ok = index != 3, latencyMs = 40L + index * 10)
        }
        raw = HealthStats.recordOutage(raw, now, 30_000L)
        val buckets = HealthStats.decode(raw)
        composeRule.setContent {
            SayyxfTheme {
                HistoryPage(
                    sessions = emptyList(),
                    onClear = {},
                    health = buckets,
                    now = now,
                )
            }
        }
        composeRule.onNodeWithText("HEALTH OVERVIEW").assertIsDisplayed()
        composeRule.onNodeWithText("Last 24 hours").assertIsDisplayed()
        composeRule.onAllNodesWithText("75% uptime").assertCountEquals(2)
        composeRule.onAllNodesWithText("1 outages · 30s total").assertCountEquals(2)
    }
}
