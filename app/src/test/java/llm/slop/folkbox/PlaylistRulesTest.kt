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

import kotlin.random.Random
import llm.slop.folkbox.PlaylistRules as R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The playlist index and order rules against Rockbox's playlist.c. */
class PlaylistRulesTest {
    private class T(val name: String) : R.Slot {
        override var queued = false
        override var inserted = false
        override fun toString() = name
    }

    private fun tracks(vararg n: String) = n.map { T(it) }
    private fun names(l: List<T>) = l.joinToString("") { it.name }
    private val all: (Int) -> Int? = { it }

    // A2-1: Play Next > Play on a new playlist keeps the folder in order.
    @Test fun insertPlayOnNewPlaylistKeepsOrder() {
        val entries = mutableListOf<T>(); val orig = mutableListOf<T>()
        R.insertAll(entries, orig, tracks("A", "B", "C", "D", "E"), R.PLAYLIST_INSERT, false, true, R.Cursor(), Random(1))
        assertEquals("ABCDE", names(entries))
        assertTrue(entries.all { it.inserted })
    }

    @Test fun insertNextAfterCurrentInOrder() {
        val entries = tracks("A", "B").toMutableList(); val orig = entries.toMutableList()
        val c = R.Cursor(index = 0)
        R.insertAll(entries, orig, tracks("x", "y", "z"), R.PLAYLIST_INSERT, false, false, c, Random(1))
        assertEquals("Axyz" + "B", names(entries))
    }

    @Test fun insertFirstThenInsertKeepsOrder() {
        val entries = tracks("A", "B").toMutableList(); val orig = entries.toMutableList()
        R.insertAll(entries, orig, tracks("x", "y"), R.PLAYLIST_INSERT_FIRST, false, false, R.Cursor(index = 0), Random(1))
        assertEquals("AxyB", names(entries))
    }

    @Test fun insertLastAndQueueFlag() {
        val entries = tracks("A").toMutableList(); val orig = entries.toMutableList()
        R.insertAll(entries, orig, tracks("x", "y"), R.PLAYLIST_INSERT_LAST, true, false, R.Cursor(index = 0), Random(1))
        assertEquals("Axy", names(entries))
        assertTrue(entries.drop(1).all { it.queued })
        assertEquals(3, orig.size)
    }

    @Test fun insertBeforeCurrentMovesIndex() {
        val entries = tracks("A", "B").toMutableList(); val orig = entries.toMutableList()
        val c = R.Cursor(index = 1)
        R.insertAll(entries, orig, tracks("x"), R.PLAYLIST_PREPEND, false, false, c, Random(1))
        assertEquals("xAB", names(entries)); assertEquals(2, c.index)
    }

    // A2-2: a bookmark's track is fixed before settings change.
    @Test fun bookmarkLayoutKeepsBookmarkedTrack() {
        val nat = tracks("A", "B", "C", "D", "E")
        for (seed in 0..20) {
            val (o, i) = R.bookmarkLayout(nat, 3, true, Random(seed))
            assertEquals("D", o[i].name); assertEquals(0, i); assertEquals(5, o.size)
        }
        val (o, i) = R.bookmarkLayout(nat, 3, false, Random(1))
        assertEquals("ABCDE", names(o)); assertEquals(3, i)
    }

    @Test fun shuffledOrderKeepsCurrentFirstAndEveryone() {
        val nat = tracks("A", "B", "C", "D")
        val o = R.shuffledOrder(nat, nat[2], true, Random(5))
        assertEquals("C", o[0].name); assertEquals(setOf("A", "B", "C", "D"), o.map { it.name }.toSet())
    }

    // A2-6: manual skips at the ends.
    @Test fun nextAtEnd() {
        assertEquals(R.AtEnd.WRAP_TO_FIRST, R.nextAtEnd(R.REPEAT_ALL, 5))
        assertEquals(R.AtEnd.WRAP_TO_FIRST, R.nextAtEnd(R.REPEAT_ONE, 5))
        assertEquals(R.AtEnd.RESHUFFLE, R.nextAtEnd(R.REPEAT_SHUFFLE, 5))
        assertEquals(R.AtEnd.WRAP_TO_FIRST, R.nextAtEnd(R.REPEAT_SHUFFLE, 1))
        assertEquals(R.AtEnd.NONE, R.nextAtEnd(R.REPEAT_OFF, 5))
    }

    @Test fun previousAtStart() {
        val before: (Int) -> Int? = { if (it >= 0) it else null }
        assertEquals(4, R.previous(R.REPEAT_ALL, 0, 5) { before(it.coerceAtMost(4)) })
        assertEquals(4, R.previous(R.REPEAT_ONE, 0, 5) { before(it.coerceAtMost(4)) })
        assertNull(R.previous(R.REPEAT_SHUFFLE, 0, 5, before))
        assertNull(R.previous(R.REPEAT_OFF, 0, 5, before))
        assertEquals(2, R.previous(R.REPEAT_OFF, 3, 5, before))
    }

    // A2-7 and following().
    @Test fun followingByRepeatMode() {
        val from: (Int) -> Int? = { if (it < 3) it else null }
        assertEquals(1, R.following(R.REPEAT_OFF, 0, 3, false, from))
        assertNull(R.following(R.REPEAT_OFF, 2, 3, false, from))
        assertEquals(0, R.following(R.REPEAT_ALL, 2, 3, false, from))
        assertEquals(2, R.following(R.REPEAT_ONE, 2, 3, false, from))
        assertEquals(2, R.following(R.REPEAT_AB, 2, 3, false, from))   // no markers: repeat the track
        assertNull(R.following(R.REPEAT_SHUFFLE, 2, 3, false, from))
    }

    // A2-13: a failed track moves on even under Repeat One.
    @Test fun failedTrackMovesOn() {
        val from: (Int) -> Int? = { if (it < 3) it else null }
        assertEquals(1, R.following(R.REPEAT_ONE, 0, 3, true, from))
        assertEquals(1, R.following(R.REPEAT_AB, 0, 3, true, from))
    }

    // A2-15: Previous folder reverses the child order and searches forwards.
    private class Dir(val name: String, val music: Boolean, val kids: List<Dir> = emptyList())

    private fun walk(d: Dir, dir: Int, out: MutableList<Dir>) {
        out += d
        for (c in FolderWalk.orderChildren(d.kids, dir)) walk(c, dir, out)
    }

    @Test fun previousFolderPicksParentBeforeItsLastSubfolder() {
        val tree = Dir("root", false, listOf(Dir("A", true, listOf(Dir("x", true))), Dir("B", true)))
        val fwd = mutableListOf<Dir>(); walk(tree, 1, fwd)
        val back = mutableListOf<Dir>(); walk(tree, -1, back)
        val atB = back.indexOfFirst { it.name == "B" }
        assertEquals("A", back[FolderWalk.nextWithMusic(atB, back.size) { back[it].music }!!].name)
        val atA = fwd.indexOfFirst { it.name == "A" }
        assertEquals("x", fwd[FolderWalk.nextWithMusic(atA, fwd.size) { fwd[it].music }!!].name)
    }

    // Auto-Change Directory after the queue was edited (docs/auto-change-plan.md, rule 2).
    private val albums = listOf("A" to listOf("a1", "a2"), "B" to listOf("b1", "b2"), "art" to emptyList(), "C" to listOf("c1"))

    private fun folderAfter(start: String, vararg inPlaylist: String): String? {
        val at = albums.indexOfFirst { it.first == start }
        return FolderWalk.nextWithMusic(at, albums.size) { FolderWalk.hasMore(albums[it].second, inPlaylist.toSet()) }
            ?.let { albums[it].first }
    }

    @Test fun nextFolderFollowsTheStartNotTheQueuedAlbum() {
        assertEquals("B", folderAfter("A", "a1", "a2"))
        assertEquals("B", folderAfter("A", "a1", "a2", "c1"))
    }

    @Test fun nextFolderPassesOverOneQueuedWhole() {
        assertEquals("C", folderAfter("A", "a1", "a2", "b1", "b2"))
        assertEquals("B", folderAfter("A", "a1", "a2", "b1"))   // only part of it was queued
    }

    @Test fun nextFolderWrapsAndStopsWhenAllWereHeard() {
        assertEquals("A", folderAfter("C", "c1"))
        assertEquals("B", folderAfter("C", "c1", "a1", "a2"))
        assertNull(folderAfter("A", "a1", "a2", "b1", "b2", "c1"))
    }

    // An artist folder played with its subfolders: rule 2 passes over them both ways.
    @Test fun folderPlayedWithSubfoldersGoesToItsNeighbours() {
        val tree = Dir("root", false, listOf(Dir("A", false, listOf(Dir("a", true))),
            Dir("B", false, listOf(Dir("x", true), Dir("y", true))), Dir("C", false, listOf(Dir("c", true)))))
        fun from(direction: Int): String {
            val l = mutableListOf<Dir>(); walk(tree, direction, l)
            return l[FolderWalk.nextWithMusic(l.indexOfFirst { it.name == "B" }, l.size) { i ->
                FolderWalk.hasMore(if (l[i].music) listOf(l[i].name) else emptyList(), setOf("x", "y")) }!!].name
        }
        assertEquals("c", from(1))
        assertEquals("a", from(-1))
    }
}
