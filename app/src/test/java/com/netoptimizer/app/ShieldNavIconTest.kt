package com.netoptimizer.app

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.netoptimizer.app.ui.theme.SayyxfTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en")
class ShieldNavIconTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun longPressPlaysAnimationOnlyWhileTapStillNavigates() {
        var clicks = 0
        composeRule.setContent {
            SayyxfTheme {
                ShieldNavIcon(onClick = { clicks++ })
            }
        }
        val icon = composeRule.onNodeWithTag(SHIELD_NAV_ICON_TEST_TAG)

        icon.performTouchInput { longClick() }
        composeRule.waitForIdle()
        assertEquals(0, clicks)

        icon.performClick()
        composeRule.waitForIdle()
        assertEquals(1, clicks)
    }
}
