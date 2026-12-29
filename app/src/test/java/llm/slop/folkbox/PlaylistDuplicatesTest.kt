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
import org.junit.Test

/** Reading a playlist file's paths and finding the songs it already has. */
class PlaylistDuplicatesTest {
    private fun parse(text: String, name: String = "x.m3u8") =
        PlaylistFiles.parse(text.toByteArray(), name, "/Music/Playlists/$name")

    @Test fun differentSpellingsOfOnePath() {
        val same = "/Music/A/1.mp3"
        assertEquals(List(5) { same }, parse("/Music/A/1.mp3\n../A/1.mp3\r\n\\Music\\A\\1.mp3\nC:\\Music\\A\\1.mp3\n/Music/./B/../A/1.mp3  \n"))
    }

    @Test fun commentsAndBlankLinesAreNotSongs() {
        assertEquals(listOf("/a.mp3"), parse("#EXTM3U\n\n#EXTINF:1,x\n/a.mp3\n\n"))
        assertEquals(emptyList<String>(), parse(""))
    }

    @Test fun encodings() {
        val latin = "/Music/été.mp3\n".toByteArray(Charsets.ISO_8859_1)
        assertEquals(listOf("/Music/été.mp3"), PlaylistFiles.parse(latin, "x.m3u", "/P/x.m3u"))
        assertEquals(listOf("/Music/été.mp3"), PlaylistFiles.parse(PlaylistFiles.content("x.m3u", listOf("/Music/été.mp3")), "x.m3u", "/P/x.m3u"))
    }

    @Test fun splitsNewFromExisting() {
        val c = PlaylistDuplicates.check(listOf("/a.mp3", "/b.mp3"), listOf("/c.mp3", "/a.mp3", "/d.mp3"))
        assertEquals(listOf("/c.mp3", "/d.mp3"), c.fresh)
        assertEquals(1, c.existing)
        assertEquals(0, c.repeats)
    }

    @Test fun repeatsAmongTheAddedSongs() {
        val c = PlaylistDuplicates.check(listOf("/a.mp3"), listOf("/b.mp3", "/b.mp3", "/a.mp3", "/a.mp3"))
        assertEquals(listOf("/b.mp3"), c.fresh)
        assertEquals(2, c.existing)
        assertEquals(1, c.repeats)
        assertEquals(3, c.duplicates)
    }

    @Test fun emptyPlaylistHasNoDuplicates() {
        val c = PlaylistDuplicates.check(emptyList(), listOf("/b.mp3", "/a.mp3"))
        assertEquals(listOf("/b.mp3", "/a.mp3"), c.fresh)
        assertEquals(0, c.duplicates)
    }

    @Test fun withoutRepeatsKeepsTheFirstOfEach() {
        val l = listOf("/b.mp3", "/a.mp3", "/B.MP3", "/c.mp3", "/a.mp3", "/a.mp3")
        assertEquals(listOf("/b.mp3", "/a.mp3", "/c.mp3"), PlaylistDuplicates.withoutRepeats(l) { it })
        assertEquals(emptyList<String>(), PlaylistDuplicates.withoutRepeats(emptyList<String>()) { it })
    }

    @Test fun caseAndAccentFormAreIgnored() {
        assertTrue(PlaylistDuplicates.same("/Music/\u00c9t\u00e9.mp3", "/music/E\u0301te\u0301.MP3"))
        assertFalse(PlaylistDuplicates.same("/Music/a.mp3", "/Music/a.flac"))
        assertFalse(PlaylistDuplicates.same("/Music/ete.mp3", "/Music/\u00e9t\u00e9.mp3"))
    }

    // The quick look at a file, for the marks in the list of playlists, agrees with the full check.
    @Test fun findsOneSong() {
        val name = "x.m3u8"; val pl = "/Music/Playlists/$name"
        val text = "#EXTM3U\n#/Music/C/9.mp3\n../A/1.mp3  \r\n\\Music\\B\\E\u0301t\u00e9.mp3\nC:\\Music\\D\\x1.mp3\n"
        fun has(song: String): Boolean {
            val quick = PlaylistDuplicates.has(text.toByteArray(), name, pl, song)
            assertEquals(song, PlaylistDuplicates.check(PlaylistFiles.parse(text.toByteArray(), name, pl), listOf(song)).existing == 1, quick)
            return quick
        }
        assertTrue(has("/music/a/1.MP3"))
        assertTrue(has("/Music/B/\u00c9t\u00e9.mp3"))
        assertTrue(has("/Music/D/x1.mp3"))
        assertFalse(has("/Music/D/1.mp3"))   // another folder's file name ends the same
        assertFalse(has("/Music/C/9.mp3"))   // a comment
        assertFalse(has("/Music/A/2.mp3"))
        assertFalse(PlaylistDuplicates.has(ByteArray(0), name, pl, "/Music/A/1.mp3"))
    }

    // What was appended is found again, in the playlist's own path style.
    @Test fun appendedSongsAreFoundAgain() {
        for (first in listOf("/Music/A/1.mp3", "../A/1.mp3", "\\Music\\A\\1.mp3")) {
            val name = "x.m3u8"; val pl = "/Music/Playlists/$name"
            val out = PlaylistFiles.appended("$first\n".toByteArray(), name, pl, listOf("/Music/B/é.mp3"))
            assertEquals(2, PlaylistDuplicates.check(PlaylistFiles.parse(out, name, pl), listOf("/Music/A/1.mp3", "/Music/B/é.mp3")).existing)
        }
    }
}
