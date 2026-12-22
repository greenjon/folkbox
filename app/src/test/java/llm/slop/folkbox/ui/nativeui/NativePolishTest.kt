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
package llm.slop.folkbox.ui.nativeui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Native's skip choice, the queue's reordering and the keys lists keep their places under. */
class NativePolishTest {
    @Test fun buttonsUseThePlayersSkipRules() {
        for (rating in listOf(false, true)) {
            assertEquals(NativeSkip.How.NEXT, NativeSkip.how(forward = true, swipe = false, ratingMode = rating))
            assertEquals(NativeSkip.How.PREVIOUS, NativeSkip.how(forward = false, swipe = false, ratingMode = rating))
        }
    }

    @Test fun swipesInRatingModeUseTheRaters() {
        assertEquals(NativeSkip.How.NEXT, NativeSkip.how(forward = true, swipe = true, ratingMode = false))
        assertEquals(NativeSkip.How.RATER_NEXT, NativeSkip.how(forward = true, swipe = true, ratingMode = true))
        assertEquals(NativeSkip.How.RATER_PREVIOUS, NativeSkip.how(forward = false, swipe = true, ratingMode = true))
    }

    /** Rows of different heights, as large text makes them, with the list scrolled to row 3. */
    private val rows = listOf(RowSpan(3, -20, 60), RowSpan(4, 40, 90), RowSpan(5, 130, 60))

    @Test fun aHeldRowLandsOnTheRowUnderIt() {
        assertEquals(3, reorderTarget(rows, 10f))
        assertEquals(4, reorderTarget(rows, 40f))
        assertEquals(4, reorderTarget(rows, 129f))
        assertEquals(5, reorderTarget(rows, 130f))
    }

    @Test fun pastTheEndsIsTheNearestRow() {
        assertEquals(3, reorderTarget(rows, -500f))
        assertEquals(5, reorderTarget(rows, 5000f))
        assertNull(reorderTarget(emptyList(), 10f))
    }

    @Test fun rowsBetweenMoveAside() {
        assertEquals(listOf(0, 0, -50, -50, 0), (0..4).map { reorderShift(it, from = 1, to = 3, height = 50) })
        assertEquals(listOf(0, 50, 50, 0, 0), (0..4).map { reorderShift(it, from = 3, to = 1, height = 50) })
        assertEquals(listOf(0, 0, 0), (0..2).map { reorderShift(it, from = 1, to = 1, height = 50) })
    }

    @Test fun aPageAndTheListUnderItKeepSeparatePlaces() {
        val nav = NativeNav()
        nav.tab = Tab.Library
        nav.push(NPage.Album("A", "One"))
        nav.push(NPage.Artist("A"))
        nav.push(NPage.Album("A", "One"))   // the same album again, deeper
        val keys = nav.placeKeys(Tab.Library)
        assertEquals(4, keys.toSet().size)
        assertEquals("Library", keys.first())
        nav.back()
        assertEquals(keys.dropLast(1), nav.placeKeys(Tab.Library))
        assertTrue(Tab.entries.flatMap { nav.placeKeys(it) }.let { it.size == it.toSet().size })
    }
}
