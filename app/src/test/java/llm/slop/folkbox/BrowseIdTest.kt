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
package llm.slop.folkbox

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowseIdTest {
    @Test fun partsSurviveAnyName() {
        val names = listOf("album", "AC/DC", "~l", "100% & more + ünï/~p/2", "")
        assertEquals(names, BrowseId.parse(BrowseId.of(*names.toTypedArray())).parts)
        assertNull(BrowseId.parse(BrowseId.of("album", "~p", "3")).page)
    }

    @Test fun lettersAndPages() {
        val base = BrowseId.of("list", "Genre", "Drum/Bass")
        val p = BrowseId.parse(BrowseId.page(BrowseId.letter(base, "Å"), 2))
        assertEquals(base, p.base)
        assertEquals("Å", p.letter)
        assertEquals(2, p.page)
        assertEquals(listOf(1 to 100, 101 to 200, 201 to 250), BrowseId.pages(250))
        assertEquals("#", BrowseId.letterOf("2pac"))
        assertEquals("#", BrowseId.letterOf(""))
        assertEquals(listOf("#", "A", "B"), BrowseId.letters(listOf("1", "a", "Ab", "b")))
        assertNull(BrowseId.letters(listOf("a", "ab")))
    }

    @Test fun songIsFoundAgain() {
        val base = BrowseId.of("folder", "primary:Music/A B")
        val id = BrowseId.song(base, 1, "y")
        assertTrue(BrowseId.isSong(id))
        assertEquals(base, BrowseId.listOf(id))
        assertEquals(1, BrowseId.find(id, listOf("x", "y", "y")))
        assertEquals(2, BrowseId.find(id, listOf("x", "new", "y")))
        assertEquals(-1, BrowseId.find(id, listOf("x")))
        assertEquals(-1, BrowseId.find("play/x", listOf("x")))
        assertNull(BrowseId.listOf(base))
    }

    @Test fun slices() {
        val l = (0 until 250).toList()
        assertEquals(l, BrowseId.slice(l, 0, Int.MAX_VALUE))
        assertEquals((200 until 250).toList(), BrowseId.slice(l, 2, 100))
        assertEquals(emptyList<Int>(), BrowseId.slice(l, Int.MAX_VALUE, Int.MAX_VALUE))
    }
}
