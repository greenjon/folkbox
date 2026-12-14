/*
 * Folkbox - https://github.com/greenjon/folkbox
 * Copyright (C) 2026 greenjon and the Folkbox contributors
 *
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package llm.slop.folkbox.ui

import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The panel slot: which panel each screen shows ([choosePanel]) and the portrait split ([portraitSplit]). */
class PanelsTest {
    private val both = listOf(Panel.WHEEL, Panel.PLAYLIST)

    @Test fun nowPlayingShowsTheRememberedPanelWithDots() {
        val c = choosePanel(both, Panel.PLAYLIST, nowPlaying = true, talkBack = false, noSide = false)
        assertEquals(Panel.PLAYLIST, c.shown)
        assertTrue(c.strip && c.dots)
    }

    @Test fun menusShowTheWheelAndKeepTheStripWithoutDots() {
        val c = choosePanel(both, Panel.PLAYLIST, nowPlaying = false, talkBack = false, noSide = false)
        assertEquals(Panel.WHEEL, c.shown)
        assertTrue(c.strip)
        assertFalse(c.dots)
    }

    @Test fun neverAPlaylistUnderMenus() {
        assertNull(choosePanel(listOf(Panel.PLAYLIST), null, nowPlaying = false, talkBack = false, noSide = false).shown)
        assertEquals(Panel.PLAYLIST, choosePanel(listOf(Panel.PLAYLIST), null, nowPlaying = true, talkBack = false, noSide = false).shown)
    }

    @Test fun talkBackHasNoWheel() {
        val c = choosePanel(both, Panel.WHEEL, nowPlaying = true, talkBack = true, noSide = false)
        assertEquals(Panel.PLAYLIST, c.shown)
        assertFalse(c.strip)
        assertNull(choosePanel(both, null, nowPlaying = false, talkBack = true, noSide = false).shown)
    }

    @Test fun sideNoneAndNothingTickedMeanNoPanel() {
        assertNull(choosePanel(both, null, nowPlaying = true, talkBack = false, noSide = true).shown)
        assertNull(choosePanel(emptyList(), null, nowPlaying = true, talkBack = false, noSide = false).shown)
    }

    @Test fun aRememberedPanelNoLongerTickedFallsBackToTheFirst() {
        assertEquals(Panel.WHEEL, choosePanel(listOf(Panel.WHEEL), Panel.PLAYLIST, nowPlaying = true, talkBack = false, noSide = false).shown)
    }

    // A Pixel 7's portrait space, in pixels at 2.625 per dp: today's wheel 864, the smallest 761, padding 42.
    private val w = 1080f; private val h = 2201f; private val wheel = 864f; private val minWheel = 761f; private val pad = 42f

    @Test fun withoutAThemeTheSlotIsTodaysWheel() {
        val s = portraitSplit(w, h, null, true, wheel, minWheel, pad)
        assertNull(s.screen)
        assertEquals(wheel + pad, s.slot, 0f)
    }

    @Test fun aWideThemeTakesTheWidthAndThePanelTheRest() {
        val s = portraitSplit(w, h, IntSize(320, 240), true, wheel, minWheel, pad)
        assertEquals(810f, s.screen!!, 0f)
        assertEquals(h - 810f, s.slot, 0f)
        assertEquals(wheel, s.wheel, 0f)
    }

    @Test fun aTallThemeGrowsUntilTheSmallestWheel() {
        val s = portraitSplit(w, h, IntSize(240, 320), true, wheel, minWheel, pad)
        assertEquals(h - minWheel - pad, s.screen!!, 0.5f)
        assertEquals(minWheel, s.wheel, 0.5f)
    }

    @Test fun pixelPerfectLeavesTheRestToThePanel() {
        assertEquals(720f, portraitSplit(w, h, IntSize(320, 240), false, wheel, minWheel, pad).screen!!, 0f)
    }
}
