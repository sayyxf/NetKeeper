package com.netoptimizer.app.ui

import com.netoptimizer.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MascotTest {
    @Test
    fun mascotMood_mapsEveryStatus() {
        assertEquals(MascotMood.PROTECTED, mascotMood("OUTAGE", 100, 12))
        assertEquals(MascotMood.DETERMINED, mascotMood("RECOVERING", 0, 12))
        assertEquals(MascotMood.WORRIED, mascotMood("UNSTABLE", 50, 12))
        assertEquals(MascotMood.TIRED, mascotMood("DEGRADED", 55, 12))
        assertEquals(MascotMood.READY, mascotMood("READY", 100, 0))
        assertEquals(MascotMood.HAPPY, mascotMood("CONNECTED", 85, 10))
        assertEquals(MascotMood.CALM, mascotMood("CONNECTED", 84, 10))
        assertEquals(MascotMood.READY, mascotMood("CONNECTED", 100, 0))
    }

    @Test
    fun mascotHeadline_coversOutageAndQualityBands() {
        assertEquals(R.string.mascot_headline_outage, mascotHeadlineRes("OUTAGE", 0))
        assertEquals(R.string.mascot_headline_recovering, mascotHeadlineRes("RECOVERING", 100))
        assertEquals(R.string.mascot_headline_unstable, mascotHeadlineRes("UNSTABLE", 100))
        assertEquals(R.string.mascot_headline_degraded, mascotHeadlineRes("DEGRADED", 100))
        assertEquals(R.string.mascot_headline_great, mascotHeadlineRes("CONNECTED", 85))
        assertEquals(R.string.mascot_headline_steady, mascotHeadlineRes("CONNECTED", 70))
        assertEquals(R.string.mascot_headline_ready, mascotHeadlineRes("READY", 0))
    }

    @Test
    fun mascotSubtitle_coversOutageAndDegraded() {
        assertEquals(R.string.mascot_subtitle_outage, mascotSubtitleRes("OUTAGE", 0))
        assertEquals(R.string.mascot_subtitle_recovering, mascotSubtitleRes("RECOVERING", 0))
        assertEquals(R.string.mascot_subtitle_unstable, mascotSubtitleRes("UNSTABLE", 0))
        assertEquals(R.string.mascot_subtitle_degraded, mascotSubtitleRes("DEGRADED", 0))
        assertEquals(R.string.mascot_subtitle_great, mascotSubtitleRes("CONNECTED", 90))
        assertEquals(R.string.mascot_subtitle_watching, mascotSubtitleRes("CONNECTED", 70))
    }

    @Test
    fun statusLabel_knownAndUnknown() {
        assertEquals(R.string.status_outage, statusLabelRes("OUTAGE"))
        assertEquals(R.string.status_connected, statusLabelRes("CONNECTED"))
        assertNull(statusLabelRes("SOMETHING_ELSE"))
    }

    @Test
    fun mascotTap_givesThreeReactionsThenEasterEgg() {
        val first = mascotTap(0)
        assertEquals(1, first.nextTapCount)
        assertEquals(MascotReaction.GIGGLE, first.reaction)
        assertFalse(first.easterEgg)

        val second = mascotTap(1)
        assertEquals(2, second.nextTapCount)
        assertEquals(MascotReaction.WINK, second.reaction)
        assertFalse(second.easterEgg)

        val third = mascotTap(2)
        assertEquals(3, third.nextTapCount)
        assertEquals(MascotReaction.SPARKLE, third.reaction)
        assertFalse(third.easterEgg)

        val fourth = mascotTap(3)
        assertEquals(0, fourth.nextTapCount)
        assertEquals(MascotReaction.FOUNDER, fourth.reaction)
        assertTrue(fourth.easterEgg)

        // The sequence starts over after the easter egg.
        assertEquals(MascotReaction.GIGGLE, mascotTap(fourth.nextTapCount).reaction)
    }

    @Test
    fun mascotReactionMessages_coverCuteReactionsOnly() {
        assertEquals(R.string.mascot_tap_1, mascotReactionMessageRes(MascotReaction.GIGGLE))
        assertEquals(R.string.mascot_tap_2, mascotReactionMessageRes(MascotReaction.WINK))
        assertEquals(R.string.mascot_tap_3, mascotReactionMessageRes(MascotReaction.SPARKLE))
        assertNull(mascotReactionMessageRes(MascotReaction.FOUNDER))
        assertNull(mascotReactionMessageRes(MascotReaction.NONE))
    }
}
