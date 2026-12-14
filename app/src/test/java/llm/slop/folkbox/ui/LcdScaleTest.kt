/*
 * Folkbox - https://github.com/greenjon/folkbox
 * Copyright (C) 2026 greenjon and the Folkbox contributors
 *
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package llm.slop.folkbox.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Theme Scaling: [fit] in Pixel Perfect and Fill. */
class LcdScaleTest {
    private fun scale(lw: Int, lh: Int, w: Float, h: Float, fill: Boolean) = fit(lw, lh, w, h, fill).first

    @Test fun pixelPerfectScalesByAWholeNumber() {
        assertEquals(1f, scale(480, 800, 1080f, 1432f, false), 0f)
        assertEquals(3f, scale(320, 240, 1080f, 2000f, false), 0f)
    }

    @Test fun fillScalesByTheLargestFactorThatFits() {
        assertEquals(1432f / 800, scale(480, 800, 1080f, 1432f, true), 1e-6f)
        assertEquals(1080f / 320, scale(320, 240, 1080f, 2000f, true), 1e-6f)
    }

    @Test fun fillKeepsAWholeNumberWithin4Percent() {
        assertEquals(3f, scale(320, 240, 3.12f * 320, 2000f, true), 0f)
        assertEquals(3.13f, scale(320, 240, 3.13f * 320, 2000f, true), 1e-4f)
    }

    @Test fun belowOneIsFractionalInBothModes() {
        assertEquals(0.5f, scale(480, 800, 240f, 1000f, false), 0f)
        assertEquals(0.5f, scale(480, 800, 240f, 1000f, true), 0f)
    }

    @Test fun centred() {
        val (k, at) = fit(320, 240, 1080f, 2000f, true)
        assertEquals(0f, at.x, 1e-3f)
        assertEquals((2000f - 240 * k) / 2f, at.y, 1e-3f)
    }

    // cabbiev2's sizes, and a 1080-wide phone's space above the wheel (portrait) and beside it (landscape).
    private val cabbie = listOf(240 to 320, 320 to 240, 240 to 400, 320 to 480, 360 to 400, 360 to 640,
        400 to 240, 480 to 272, 480 to 800)

    @Test fun bestFitPicksTheShapeThatCoversMost() {
        assertEquals(240 to 320, cabbie[bestFit(cabbie, 1080f, 1440f, true)])
        assertEquals(400 to 240, cabbie[bestFit(cabbie, 1380f, 900f, true)])
    }

    @Test fun bestFitAvoidsShrinkingWhenAnySizeFits() {
        // 480x800 would cover more at 0.9x, but 240x320 fits at 1x.
        val sizes = listOf(480 to 800, 240 to 320)
        assertEquals(1, bestFit(sizes, 432f, 720f, false))
        assertEquals(0, bestFit(listOf(480 to 800), 432f, 720f, false))
    }

    @Test fun labels() {
        assertEquals("3× · 83%", fitLabel(360, 400, 1080f, 1440f, true))
        assertEquals("1.79× · 80%", fitLabel(480, 800, 1080f, 1432f, true))
        assertEquals("1× · 25%", fitLabel(480, 800, 1080f, 1432f, false))
    }

    private val family = listOf(240 to 320, 240 to 400, 320 to 240, 360 to 400)

    @Test fun withAPanelTheChosenSizeThen320x240() {
        assertEquals(3, pickSize(family, 360 to 400, true, 1080f, 1400f, true))
        assertEquals(2, pickSize(family, null, true, 1080f, 1400f, true))
        // A choice the theme no longer has is ignored.
        assertEquals(2, pickSize(family, 480 to 800, true, 1080f, 1400f, true))
    }

    @Test fun withoutAPanelOrWithout320x240TheBestFit() {
        assertEquals(bestFit(family, 1080f, 1400f, true), pickSize(family, 360 to 400, false, 1080f, 1400f, true))
        val tall = listOf(240 to 320, 360 to 400)
        assertEquals(bestFit(tall, 1080f, 1400f, true), pickSize(tall, null, true, 1080f, 1400f, true))
    }
}
