/*
 * Folkbox - https://github.com/greenjon/folkbox
 * Copyright (C) 2026 greenjon and the Folkbox contributors
 *
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package llm.slop.folkbox.skin

import llm.slop.folkbox.ui.coverage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RockboxScreensTest {
    private fun best(w: Float, h: Float) =
        RockboxScreens.forScreen { coverage(it.w, it.h, w, h, true) }.take(3).map { "${it.w}x${it.h}" }

    // A 1080x2340 phone's space for the theme in each layout (docs/theme-guide-plan.md).
    @Test fun tallPhone() {
        assertEquals(listOf("360x640", "480x800", "240x400"), best(1080f, 2340f))
        assertEquals("240x320", best(1080f, 1434f)[0])
        // 480x272 would cover more, but the theme site has no player with it.
        assertEquals(listOf("400x240", "320x240"), best(2340f, 1080f).take(2))
        assertEquals("320x240", best(1380f, 1080f)[0])
    }

    @Test fun nearlySquareSpaceOn16by9() {
        // Above the wheel on a 1080x1920 phone: square fits best, then 360x400.
        assertEquals(listOf("240x240", "360x400"), best(1080f, 1072f).take(2))
    }

    @Test fun smallAndUnownedSizesAreLeftOut() {
        val sizes = RockboxScreens.forScreen { 1f }
        assertTrue(sizes.all { minOf(it.w, it.h) >= 240 && it.themes > 0 })
        // Same cover: the bigger first.
        assertEquals("480x800", "${sizes[0].w}x${sizes[0].h}")
    }

    @Test fun roundsUpToTheSmallestThatHolds() {
        // A 360x640 theme without a backdrop: its viewports' extent. 480x640 holds it too but is bigger.
        assertEquals(360 to 640, RockboxScreens.holding(340, 630))
        assertEquals(320 to 240, RockboxScreens.holding(300, 200))
        assertEquals(1000 to 1000, RockboxScreens.holding(1000, 1000))
    }
}
