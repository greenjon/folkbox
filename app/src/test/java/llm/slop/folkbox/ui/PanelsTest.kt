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

/** The panel slot: which panel each screen shows ([choosePanel]) and how the screen is shared ([panelSplit]). */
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
        val s = panelSplit(w, h, false, null, true, wheel, minWheel, pad)
        assertNull(s.screen)
        assertEquals(wheel + pad, s.slot, 0f)
    }

    @Test fun aWideThemeTakesTheWidthAndThePanelTheRest() {
        val s = panelSplit(w, h, false, IntSize(320, 240), true, wheel, minWheel, pad)
        assertEquals(810f, s.screen!!, 0f)
        assertEquals(h - 810f, s.slot, 0f)
        assertEquals(wheel, s.wheel, 0f)
    }

    @Test fun aTallThemeGrowsUntilTheSmallestWheel() {
        val s = panelSplit(w, h, false, IntSize(240, 320), true, wheel, minWheel, pad)
        assertEquals(h - minWheel - pad, s.screen!!, 0.5f)
        assertEquals(minWheel, s.wheel, 0.5f)
    }

    @Test fun pixelPerfectLeavesTheRestToThePanel() {
        assertEquals(720f, panelSplit(w, h, false, IntSize(320, 240), false, wheel, minWheel, pad).screen!!, 0f)
    }

    // The same phone turned: the smallest slot is the wheel's own, 85% of the height.
    private val lw = 2201f; private val lh = 1080f; private val side = 918f

    private fun turned(lcd: IntSize?) = panelSplit(lw, lh, true, lcd, true, side, side, pad)

    @Test fun inLandscapeWithoutAThemeOrWithAWideOneTheSlotIsTheWheels() {
        assertNull(turned(null).screen)
        for (lcd in listOf(null, IntSize(320, 240), IntSize(800, 480))) {
            assertEquals(side + pad, turned(lcd).slot, 0.5f)
            assertEquals(side, turned(lcd).wheel, 0.5f)
        }
    }

    @Test fun inLandscapeATallThemeLeavesThePanelTheRest() {
        val s = turned(IntSize(240, 320))
        assertEquals(810f, s.screen!!, 0f)
        assertEquals(lw - 810f, s.slot, 0f)
        assertEquals(side, s.wheel, 0f)
    }

    @Test fun theTwoShapesSwapLargeAndSmallPanelsWhenThePhoneTurns() {
        val upright = IntSize(1080, 1398); val uprightScreen = IntSize(1080, 2201)
        assertTrue(largePanel(320, 240, upright, uprightScreen, true))
        assertFalse(largePanel(240, 320, upright, uprightScreen, true))
        val across = IntSize(1241, 1080); val acrossScreen = IntSize(2201, 1080)
        assertFalse(largePanel(320, 240, across, acrossScreen, true))
        assertTrue(largePanel(240, 320, across, acrossScreen, true))
    }
}
