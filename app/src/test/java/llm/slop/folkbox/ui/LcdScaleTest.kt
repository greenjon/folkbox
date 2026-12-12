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
}
