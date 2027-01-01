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

import llm.slop.folkbox.ui.db.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchFilterTest {
    private fun t(id: String, title: String, artist: String, album: String, genre: String = "", composer: String = "",
                  year: Int = 0, dir: String = "Dir", albumArtist: String = "") =
        Track(id, "d:$dir", dir, "/$artist/$album/$id.flac", title, artist, album, albumArtist, genre, composer, year, 1, 0, 1000, 320, 0, 0, 1)

    private val lib = LibraryIndex(listOf(
        t("1", "Satta Dub", "Augustus Pablo", "King Tubby Meets Rockers Uptown", genre = "Dub", year = 1976),
        t("2", "Moog Dub", "2562", "Aerial", genre = "Dubstep", year = 2008, dir = "Aerial"),
        t("3", "Ave Maria", "Choir", "Sacred", composer = "Schubert", genre = "Classical", year = 1995),
        t("4", "Song", "Someone", "Dub Album", albumArtist = "Various"),
    ))

    private fun ids(r: SearchResults) = r.songs.map { it.id }.toSet()

    @Test fun anySearchesMoreFields() {
        assertEquals(setOf("1", "2", "4"), ids(searchLibrary(lib, "dub", SearchField.Any)))
        assertEquals(setOf("3"), ids(searchLibrary(lib, "schubert", SearchField.Any)))
        assertEquals(setOf("4"), ids(searchLibrary(lib, "various", SearchField.Any)))
        // An album matches on any of its tracks' artists, not only the album artist.
        assertEquals(listOf("Dub Album"), searchLibrary(lib, "someone", SearchField.Any).albums.map { it.name })
    }

    @Test fun anyListsWordStartsFirst() {
        // Alphabetically "Beautiful" comes first, and enough of them would push Autechre off the list.
        val many = LibraryIndex((1..60).map { t("b$it", "A Beautiful Day $it", "Band", "Days") } +
            t("x", "Zoo", "Autechre", "Amber") + t("y", "Rising (Aurora)", "Zed", "Zed"))
        val r = searchLibrary(many, "AU", SearchField.Any)
        assertEquals(listOf("y", "x"), r.songs.take(2).map { it.id })
        assertEquals(50, r.songs.size)
    }

    @Test fun anyListsTheTitleBeforeHiddenFields() {
        val l = LibraryIndex(listOf(t("c", "Copy Cat", "Skream", "Outside", composer = "Autumn Rowe"), t("a", "Breakin", "LSN", "Automation EP"),
            t("t", "Zoo Autumn", "Die", "X"), t("r", "Yes", "Author", "Y"), t("i", "Beautiful", "Z", "Z")))
        assertEquals(listOf("t", "r", "a", "c", "i"), searchLibrary(l, "au", SearchField.Any).songs.map { it.id })
        fun why(id: String) = foundBy(l.tracks.first { it.id == id }, "Au ")
        assertEquals(SearchField.Composer to "Autumn Rowe", why("c"))
        assertEquals(SearchField.Album to "Automation EP", why("a"))
        listOf("t", "r", "i").forEach { assertEquals(null, why(it)) }
        assertEquals(null, foundBy(l.albums.first { it.name == "Automation EP" }, "au"))
        assertEquals("Someone", foundBy(lib.albums.first { it.name == "Dub Album" }, "someone"))
    }

    @Test fun wordStarts() {
        assertTrue(startsWord("the au pair", "au"))
        assertTrue(startsWord("beau (aurora)", "au"))
        assertTrue(!startsWord("black is beautiful", "au"))
        assertTrue(!startsWord("", "au"))
    }

    @Test fun oneField() {
        assertEquals(setOf("1", "2"), ids(searchLibrary(lib, "DUB", SearchField.Title)))
        assertEquals(listOf("Dub Album"), searchLibrary(lib, "dub", SearchField.Album).albums.map { it.name })
        assertEquals(listOf("Dub" to 1, "Dubstep" to 1), searchLibrary(lib, "dub", SearchField.Genre).values)
        assertEquals(listOf("Schubert" to 1), searchLibrary(lib, "schu", SearchField.Composer).values)
        assertEquals(listOf("Augustus Pablo"), searchLibrary(lib, "pablo", SearchField.Artist).artists.map { it.first })
        assertEquals(listOf("d:Aerial"), searchLibrary(lib, "aer", SearchField.Folder).folders.map { it.first })
        assertTrue(searchLibrary(lib, "dub", SearchField.Artist).empty)
    }

    @Test fun yearMatchesItsStart() {
        assertEquals(listOf("1", "3"), searchLibrary(lib, "19", SearchField.Year).songs.map { it.id })
        assertTrue(searchLibrary(lib, "97", SearchField.Year).empty)
    }

    @Test fun fileMatchesThePath() {
        assertEquals(listOf("1"), searchLibrary(lib, "pablo/king", SearchField.File).songs.map { it.id })
        assertEquals(4, searchLibrary(lib, ".flac", SearchField.File).songs.size)
    }

    @Test fun blankFindsNothing() {
        assertTrue(searchLibrary(lib, "  ", SearchField.Any).empty)
    }

    @Test fun songRowFields() {
        val t = lib.tracks.first { it.id == "4" }   // Someone, Dub Album, album artist Various, no year
        assertEquals("Someone · Dub Album", songLine(t, 0))
        assertEquals("Various · Dub Album", songLine(t, 4))
        assertEquals("Someone", songLine(t, 2))   // no year: left out
        val s = { id: String -> if (id == "4") llm.slop.folkbox.ui.db.Stats(playcount = 3, rating = 7) else llm.slop.folkbox.ui.db.Stats() }
        assertEquals("★★★★", songRight(t, 3, s))
        assertEquals("3", songRight(t, 4, s))
        assertEquals("320 kbps", songRight(t, 6, s))
        assertEquals("", songRight(t, 5, s))
        assertEquals("", songRight(t, 0, s))
    }

    @Test fun sortsSongs() {
        val songs = searchLibrary(lib, ".flac", SearchField.File).songs
        val none = { _: String -> llm.slop.folkbox.ui.db.Stats() }
        assertEquals(listOf("2", "3", "1", "4"), sortSongs(songs, SearchSort.Year, true, none).map { it.id })
        assertEquals(listOf("3", "2", "1", "4"), sortSongs(songs, SearchSort.Title, false, none).map { it.id })
        assertEquals(songs.reversed(), sortSongs(songs, SearchSort.Found, true, none))
    }
}
