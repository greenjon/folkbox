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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

/** Write-to-temp-then-replace for app files, and Add to Existing Playlist's append. */
class SafeWriteTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun replacesAndLeavesNoTempFile() {
        val f = File(tmp.root, "config.cfg").apply { writeText("old") }
        FileOps.writeFileAtomic(f, "new")
        assertEquals("new", f.readText())
        assertFalse(File(tmp.root, "config.cfg.tmp").exists())
    }

    @Test fun createsAMissingFile() {
        val f = File(tmp.root, "a.txt")
        FileOps.writeFileAtomic(f, "x")
        assertEquals("x", f.readText())
    }

    @Test fun failedRenameKeepsTheOldFileAndRemovesTheTemp() {
        // A non-empty folder can't be replaced by a file, so the rename fails.
        val f = File(tmp.root, "target").apply { mkdirs() }
        File(f, "inner").writeText("keep")
        try { FileOps.writeFileAtomic(f, "new"); fail("expected IOException") } catch (e: IOException) {}
        assertEquals("keep", File(f, "inner").readText())
        assertFalse(File(tmp.root, "target.tmp").exists())
    }

    @Test fun failedWriteKeepsTheOldFile() {
        val f = File(tmp.root, "x.txt").apply { writeText("old") }
        File(tmp.root, "x.txt.tmp").mkdirs()          // the temp name is taken by a folder: can't be written
        try { FileOps.writeFileAtomic(f, "new"); fail("expected IOException") } catch (e: IOException) {}
        assertEquals("old", f.readText())
    }

    @Test fun pasteRelations() {
        assertTrue(FileOps.related("primary:Music/X/X", "primary:Music/X"))        // target is the source's parent
        assertTrue(FileOps.related("primary:Music/X", "primary:Music/X/Y/X"))      // into itself
        assertTrue(FileOps.related("primary:Music/X", "primary:Music/X"))
        assertFalse(FileOps.related("primary:Music/X", "primary:Music/XY"))
        assertFalse(FileOps.related("primary:Music/A/X", "primary:Music/B/X"))
    }

    @Test fun appendKeepsOldBytesAndAddsAtTheEnd() {
        val old = "#EXTM3U\r\n#EXTINF:1,a\r\n/Music/a.mp3\r\n".toByteArray()
        val out = PlaylistFiles.appended(old, "x.m3u", "/Playlists/x.m3u", listOf("/Music/b.mp3"))
        assertEquals(String(old) + "/Music/b.mp3\r\n", String(out))
        assertTrue(out.copyOf(old.size).contentEquals(old))
    }

    @Test fun appendAddsANewlineAndKeepsLatin1() {
        val old = "/Music/café.mp3".toByteArray(Charsets.ISO_8859_1)
        val out = PlaylistFiles.appended(old, "x.m3u", "/P/x.m3u", listOf("/Music/été.mp3"))
        assertEquals("/Music/café.mp3\n/Music/été.mp3\n", String(out, Charsets.ISO_8859_1))
    }

    @Test fun appendUtf8PlaylistStaysUtf8() {
        val old = "/Music/a.mp3\n".toByteArray()
        val out = PlaylistFiles.appended(old, "x.m3u8", "/P/x.m3u8", listOf("/Music/é.mp3"))
        assertEquals("/Music/a.mp3\n/Music/é.mp3\n", String(out, Charsets.UTF_8))
    }

    @Test fun appendFollowsRelativeAndBackslashStyle() {
        val rel = PlaylistFiles.appended("../Music/a.mp3\n".toByteArray(), "x.m3u8", "/Playlists/x.m3u8", listOf("/Music/b.mp3"))
        assertEquals("../Music/a.mp3\n../Music/b.mp3\n", String(rel))
        val bs = PlaylistFiles.appended("\\Music\\a.mp3\n".toByteArray(), "x.m3u8", "/P/x.m3u8", listOf("/Music/b.mp3"))
        assertEquals("\\Music\\a.mp3\n\\Music\\b.mp3\n", String(bs))
    }

    @Test fun appendToAnEmptyFileWritesANormalPlaylist() {
        val out = PlaylistFiles.appended(ByteArray(0), "x.m3u8", "/P/x.m3u8", listOf("/a.mp3"))
        assertEquals("/a.mp3\n", String(out))
    }
}
