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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Which database playlists Auto-Change Directory goes on from (docs/auto-change-plan.md, step 3). */
class WholeAlbumTest {
    private fun t(dir: String, n: Int, album: String, genre: String = "") =
        Track("$dir/$n", dir, dir, "/$dir/$n.mp3", "$n", "artist", album, "", genre, "", 0, n, 0, 0, 0, 0, 0, 0)

    private val one = listOf(t("one", 1, "One", "rock"), t("one", 2, "One"))
    private val cd1 = listOf(t("two/cd1", 1, "Two", "rock"), t("two/cd1", 2, "Two"))
    private val cd2 = listOf(t("two/cd2", 1, "Two"))
    private val loose = listOf(t("loose", 1, "", "rock"), t("loose", 2, ""))
    private val all = one + cd1 + cd2 + loose

    @Test fun wholeAlbumGoesOnFromItsFolder() = assertEquals("one", wholeAlbumFolder(one, all)?.dir)

    @Test fun albumOverDiscFoldersGoesOnFromTheFirst() {
        assertEquals("two/cd1", wholeAlbumFolder(cd1 + cd2, all)?.dir)
        assertEquals("two/cd1", wholeAlbumFolder(cd1, all)?.dir)   // one disc: the other one follows
    }

    @Test fun oneSongStops() = assertNull(wholeAlbumFolder(one.take(1), all))

    @Test fun mixedListsStop() {
        assertNull(wholeAlbumFolder(all.filter { it.genre == "rock" }, all))
        assertNull(wholeAlbumFolder(one + cd1 + cd2, all))   // an artist's albums
        assertNull(wholeAlbumFolder(loose, all))             // no album tag
        assertNull(wholeAlbumFolder(emptyList(), all))
    }
}
