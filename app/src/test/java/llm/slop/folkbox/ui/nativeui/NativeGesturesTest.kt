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

import llm.slop.folkbox.ui.HoldSeek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The decisions behind Native's gestures (NativeGestures.kt, NativeFastScroller.kt, ui/HoldSeek.kt). */
class NativeGesturesTest {
    private val all = DragWay.entries.toSet()

    @Test fun `a drag goes the way it started, if that way is on`() {
        assertEquals(DragWay.SIDE, dragWay(-20f, 5f, all))
        assertEquals(DragWay.UP, dragWay(5f, -20f, all))
        assertEquals(DragWay.DOWN, dragWay(5f, 20f, all))
        assertNull(dragWay(20f, 0f, all - DragWay.SIDE))
        assertNull("up and down are a list's own", dragWay(5f, 20f, setOf(DragWay.SIDE)))
        assertNull("a diagonal isn't a sideways swipe", dragWay(20f, 20f, setOf(DragWay.SIDE)))
    }

    @Test fun `far enough or thrown does it, thrown back doesn't`() {
        assertTrue(dragDone(100f, 0f, 64f, 600f))
        assertFalse(dragDone(40f, 0f, 64f, 600f))
        assertTrue(dragDone(40f, 900f, 64f, 600f))
        assertFalse(dragDone(200f, -900f, 64f, 600f))
        assertFalse(dragDone(-10f, 900f, 64f, 600f))
    }

    @Test fun `a drag's speed is never the wrong way, and a stop is a stop`() {
        // The reports of a real first swipe up, which a curve fit took for a throw downwards.
        val up = DragSpeed()
        var y = 0f
        for (t in listOf(500L, 510, 541, 633, 675, 705)) { up.add(t, 0f, y); y -= 150f }
        up.add(739, 0f, y + 150f)
        assertTrue(up.now().second < -600f)
        val held = DragSpeed()
        held.add(0, 0f, 0f); held.add(50, 0f, 200f); held.add(400, 0f, 200f)
        assertEquals(0f, held.now().second, 0f)
        assertEquals(0f, DragSpeed().now().first, 0f)
    }

    @Test fun `a pinch steps one size and stops at the ends`() {
        assertEquals(1, pinchStep(1, 1.1f, 3))
        assertEquals(2, pinchStep(1, 1.3f, 3))
        assertEquals(0, pinchStep(1, 0.7f, 3))
        assertEquals(2, pinchStep(2, 2f, 3))
        assertEquals(0, pinchStep(0, 0.5f, 3))
    }

    @Test fun `undo takes out the added copy, wherever the queue has moved it`() {
        assertEquals(1, addedIndex(listOf("a", "x", "b"), "x", 1, 0))
        assertEquals(2, addedIndex(listOf("a", "b", "x"), "x", 1, 0))
        // One was there already: the one nearest where it was added goes.
        assertEquals(3, addedIndex(listOf("x", "a", "b", "x"), "x", 3, 1))
        // Already removed by hand: the older copy stays.
        assertNull(addedIndex(listOf("x", "a"), "x", 2, 1))
        assertNull(addedIndex(emptyList(), "x", 0, 0))
    }

    @Test fun `the fast scroller is for long lists, and reaches both ends`() {
        assertNull(scrollSpan(30, 1, 100f, 0, 0, 1000))
        assertNull(scrollSpan(0, 1, 0f, 0, 0, 1000))
        val top = scrollSpan(500, 1, 100f, 0, 0, 1000)!!
        assertEquals(0f, top.progress, 0f)
        assertEquals(0, top.itemAt(0f))
        assertEquals(490, top.itemAt(1f))
        assertEquals(1f, scrollSpan(500, 1, 100f, 490, 0, 1000)!!.progress, 0.001f)
        // Three covers to a line: the last screen starts 30 covers from the end.
        val grid = scrollSpan(500, 3, 100f, 0, 0, 1000)!!
        assertEquals(470, grid.itemAt(1f))
    }

    @Test fun `letters follow the sort order`() {
        assertEquals("B", scrollLetter(nameKey("The Beatles")))
        assertEquals("#", scrollLetter(nameKey("10cc")))
        assertEquals("#", scrollLetter("(what's the story)"))
        assertEquals("#", scrollLetter(""))
        assertEquals("É", scrollLetter("éloise"))
    }

    @Test fun `holding seeks faster and faster, and letting go gives the place`() {
        val s = HoldSeek({ 1 }, { 0 })
        assertNull(s.release())
        s.hold(1, 10_000, 600_000)
        assertEquals(11_000L, s.target)
        assertEquals(1, s.direction)
        s.hold(1, 10_100, 600_000)
        assertEquals("grown by an eighth", 12_125L, s.target)
        assertEquals(12_125L, s.release())
        assertNull(s.target)
        assertEquals(0, s.direction)
    }

    @Test fun `holding stops at the track's ends`() {
        val s = HoldSeek({ 60 }, { 0 })
        repeat(3) { s.hold(-1, 5_000, 200_000) }
        assertEquals(0L, s.release())
        s.hold(1, 190_000, 200_000)
        assertEquals(200_000L, s.release())
    }
}
