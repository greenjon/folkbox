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
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which folder Auto-Change Directory goes to, and how much it has to list to find it. */
class FolderWalkTest {
    /** A folder; [tracks] are its own. IDs are paths, as Android's storage has them. */
    private class Dir(val name: String, val tracks: List<String> = emptyList(), val kids: List<Dir> = emptyList()) {
        var id = ""
        fun placed(at: String): Dir { id = at; kids.forEach { it.placed("$at/${it.name}") }; return this }
    }

    private fun d(name: String, vararg kids: Dir) = Dir(name, kids = kids.toList())
    private fun album(name: String, vararg tracks: String) = Dir(name, tracks.toList())
    private fun all(d: Dir): List<Dir> = listOf(d) + d.kids.flatMap(::all)

    private var listings = 0
    private fun after(root: Dir, start: Dir, direction: Int, heard: Set<String> = emptySet()): Dir? = runBlocking {
        FolderWalk.next(root, start.id, direction, { it.id }, { listings++; it.kids }) { f -> f.tracks.any { it !in heard } }
    }

    private fun Dir.named(name: String) = all(this).first { it.name == name }

    // A2-15: Previous folder reverses the child order and searches forwards.
    @Test fun previousFolderPicksParentBeforeItsLastSubfolder() {
        val tree = d("root", Dir("A", listOf("a"), listOf(album("x", "x1"))), album("B", "b")).placed("p:root")
        assertEquals("A", after(tree, tree.named("B"), -1)?.name)
        assertEquals("x", after(tree, tree.named("A"), 1)?.name)
    }

    // After the queue was edited (docs/auto-change-plan.md, rule 2).
    private val albums = d("root", album("A", "a1", "a2"), album("B", "b1", "b2"), album("art"), album("C", "c1")).placed("p:root")
    private fun folderAfter(start: String, vararg inPlaylist: String) = after(albums, albums.named(start), 1, inPlaylist.toSet())?.name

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
        val tree = d("root", d("A", album("a", "a1")), d("B", album("x", "x1"), album("y", "y1")), d("C", album("c", "c1"))).placed("p:root")
        assertEquals("c", after(tree, tree.named("B"), 1, setOf("x1", "y1"))?.name)
        assertEquals("a", after(tree, tree.named("B"), -1, setOf("x1", "y1"))?.name)
    }

    @Test fun aFolderThatIsGoneFindsNothing() {
        assertNull(after(albums, Dir("Gone").placed("p:root/Gone"), 1))
        assertNull(after(albums, Dir("Gone").placed("elsewhere:7"), 1))
    }

    /** Against the whole order written out: every folder depth first, from the one after the start round to it. */
    @Test fun sameFolderAsListingEverything() {
        val rnd = Random(7)
        fun grow(name: String, depth: Int): Dir = Dir(name, if (rnd.nextInt(3) == 0) listOf(name) else emptyList(),
            if (depth == 0) emptyList() else List(rnd.nextInt(4)) { grow("$name$it", depth - 1) })
        repeat(200) { n ->
            // Half with IDs that aren't paths, as another storage provider's.
            val tree = grow("r", 3).placed(if (n % 4 == 0) "p:" else "p:root")
            if (n % 4 == 0) all(tree).forEach { it.id = it.id.replaceFirst("p:/", "p:") }
            if (n % 2 == 1) all(tree).shuffled(rnd).forEachIndexed { i, f -> f.id = "doc$i" }
            val heard = all(tree).filter { rnd.nextInt(4) == 0 }.flatMap { it.tracks }.toSet()
            for (direction in listOf(1, -1)) {
                fun order(f: Dir): List<Dir> = listOf(f) + (if (direction < 0) f.kids.asReversed() else f.kids).flatMap(::order)
                val order = order(tree)
                for ((at, start) in order.withIndex()) {
                    val expected = (order.drop(at + 1) + order.take(at)).firstOrNull { f -> f.tracks.any { it !in heard } }
                    assertEquals("tree $n from ${start.name} $direction", expected?.name, after(tree, start, direction, heard)?.name)
                }
            }
        }
    }

    @Test fun aNeighbourIsFoundWithoutListingTheLibrary() {
        val big = d("root", *Array(1000) { a -> d("artist$a", *Array(4) { b -> album("album$a-$b", "t$a-$b") }) }).placed("p:root")
        for ((start, next) in listOf("album500-1" to "album500-2", "album500-3" to "album501-0")) {
            listings = 0
            assertEquals(next, after(big, big.named(start), 1)?.name)
            assertTrue("$listings listings", listings < 10)
        }
    }
}
