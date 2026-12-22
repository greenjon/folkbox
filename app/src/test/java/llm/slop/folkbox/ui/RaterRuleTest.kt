/*
 * Folkbox - https://github.com/greenjon/folkbox
 * Copyright (C) 2026 greenjon and the Folkbox contributors
 *
 * This program is free software; you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by the Free
 * Software Foundation; either version 2 of the License, or (at your option)
 * any later version.
 *
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package llm.slop.folkbox.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Rating is on by the interface in use's own switch: Classic's Rater layout, Native's Rating Mode. */
class RaterRuleTest {
    @Test fun classicGoesByTheLayout() {
        assertEquals(true, Rater.rule(native = false, raterLayout = true, ratingMode = false))
        assertEquals(false, Rater.rule(native = false, raterLayout = false, ratingMode = true))
    }

    @Test fun nativeGoesByRatingMode() {
        // A Rater layout left on in Classic doesn't skip tracks in Native.
        assertEquals(false, Rater.rule(native = true, raterLayout = true, ratingMode = false))
        assertEquals(true, Rater.rule(native = true, raterLayout = false, ratingMode = true))
    }

    @Test fun starsRoundUp() {
        assertEquals(listOf(0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5), (0..10).map(Rater::stars))
    }
}
