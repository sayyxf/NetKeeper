package com.netoptimizer.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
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
        composeRule.onNodeWithText("Export CSV").assertIsDisplayed()
    }

    @Test
    fun emptyHistoryShowsEmptyState() {
        composeRule.setContent {
            SayyxfTheme {
                HistoryPage(sessions = emptyList(), onClear = {})
            }
        }
        composeRule.onNodeWithText("Session history").assertIsDisplayed()
        composeRule
            .onNodeWithText(
                "No completed sessions yet. Start and stop monitoring to record a summary.",
            ).assertIsDisplayed()
    }
}
