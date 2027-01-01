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
package llm.slop.folkbox.ui.db

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.nio.file.Files

class TagDbScanTest {
    private val dir = Files.createTempDirectory("tagdb").toFile()

    private fun track(id: String, mod: Long = 1) =
        Track(id, "root", "", "/$id.flac", id, "", "", "", "", "", 0, 0, 0, 1000, 0, mod, 10, 1)

    private fun child(id: String, mod: Long = 1) = TagDb.Child(id, "$id.flac", false, mod, 10)

    private fun read(c: TagDb.Child, d: String, dn: String, p: String, commit: Int) = track(c.id, c.modified)

    @Before fun seed() {
        TagDb.seed(listOf(track("a"), track("b")), mapOf("a" to Stats(3, 8, 100, 5, true)))
    }

    @Test fun listingFailureKeepsTracksAndStats() = runBlocking {
        for (full in listOf(false, true)) {
            try {
                TagDb.scanCore(dir, full, "root", list = { null }, read = ::read)
                fail("expected failure")
            } catch (e: TagDb.ListingFailed) { }
            assertEquals(listOf("a", "b"), TagDb.tracks.map { it.id })
            assertEquals(8, TagDb.statsOf("a").rating)
            assertEquals(3, TagDb.statsOf("a").playcount)
            assertFalse(java.io.File(dir, "tagdb.bin").exists())
        }
    }

    @Test fun subfolderFailureKeepsDatabase() = runBlocking {
        val tree = mapOf("root" to listOf(child("a"), TagDb.Child("sub", "sub", true, 0, 0)))
        try {
            TagDb.scanCore(dir, false, "root", list = { tree[it] }, read = ::read)
            fail("expected failure")
        } catch (e: TagDb.ListingFailed) { }
        assertEquals(listOf("a", "b"), TagDb.tracks.map { it.id })
        assertEquals(8, TagDb.statsOf("a").rating)
    }

    @Test fun emptyFolderStillCommits() = runBlocking {
        TagDb.scanCore(dir, false, "root", list = { emptyList() }, read = ::read)
        assertTrue(TagDb.tracks.isEmpty())
        assertEquals(0, TagDb.statsOf("a").rating)
        assertTrue(java.io.File(dir, "tagdb.bin").exists())
    }

    @Test fun healthyUpdateKeepsStats() = runBlocking {
        TagDb.scanCore(dir, false, "root", list = { listOf(child("a"), child("c")) }, read = ::read)
        assertEquals(listOf("a", "c"), TagDb.tracks.map { it.id })
        assertEquals(8, TagDb.statsOf("a").rating)
    }

    @Test fun onlyAnUpdateWithNewFilesCounts() = runBlocking {
        suspend fun update(full: Boolean, vararg files: TagDb.Child): Int {
            TagDb.scanCore(dir, full, "root", list = { files.toList() }, read = ::read)
            return TagDb.commits
        }
        assertEquals("nothing new", 1, update(false, child("a"), child("b")))
        assertEquals("a file gone", 1, update(false, child("a")))
        assertEquals("a new file", 2, update(false, child("a"), child("c")))
        assertEquals("a changed file", 3, update(false, child("a", mod = 2), child("c")))
        assertEquals("Initialize Now", 1, update(true, child("a")))
    }

    @Test fun checkpointOncePerBatch() = runBlocking {
        // 250 fresh reads, then 600 unchanged files that need no read: one checkpoint, not 600.
        val fresh = (1..250).map { child("n$it") }
        val kept = (1..600).map { child("k$it") }
        TagDb.seed(kept.map { track(it.id) }, emptyMap())
        val partial = java.io.File(dir, "tagdb.partial.bin")
        var checkpoints = 0
        TagDb.scanCore(dir, false, "root", list = { fresh + kept }, read = ::read, onProgress = {
            // Every 10 files: note a checkpoint written since the last look, and clear it.
            if (partial.exists()) { checkpoints++; partial.delete() }
        })
        assertEquals(1, checkpoints)
        assertEquals(850, TagDb.tracks.size)
    }

    @Test fun raterStarsClamped() {
        // The Rater draws stars from the rating: 0..5 whatever is stored.
        assertEquals(5, llm.slop.folkbox.ui.Rater.stars(80))
        assertEquals(0, llm.slop.folkbox.ui.Rater.stars(-4))
    }
}
