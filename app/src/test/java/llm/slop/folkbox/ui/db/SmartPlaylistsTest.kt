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

import llm.slop.folkbox.ui.db.SmartPlaylists.Field
import llm.slop.folkbox.ui.db.SmartPlaylists.Op
import llm.slop.folkbox.ui.db.SmartPlaylists.Order
import llm.slop.folkbox.ui.db.SmartPlaylists.Playlist
import llm.slop.folkbox.ui.db.SmartPlaylists.Rule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SmartPlaylistsTest {
    private fun t(id: String, artist: String, title: String, genre: String = "", year: Int = 2000, ext: String = "flac") =
        Track(id, "d", "dir", "/$artist/$id.$ext", title, artist, "Al", "", genre, "", year, 1, 0, 180_000, 320, 0, 0, 1)

    private val tracks = listOf(
        t("a", "Ann", "One", genre = "Folk", year = 1970),
        t("b", "Bob", "Two", genre = "Rock", year = 1985, ext = "mp3"),
        t("c", "Cat", "Three", genre = "Folk", year = 1999),
        t("d", "Dan", "Four", genre = "folk rock", year = 2010),
    )
    private val stats = mapOf(
        "a" to Stats(playcount = 5, rating = 10),
        "b" to Stats(playcount = 1, rating = 6),
        "c" to Stats(playcount = 9, rating = 8),
        "d" to Stats(playcount = 0, rating = 0),
    )
    private fun run(p: Playlist) = SmartPlaylists.tracks(p, tracks, 1, stats = { stats[it] ?: Stats() }).map { it.id }

    private val top = Playlist("Top \"folk\"", listOf(Rule(Field.GENRE, Op.CONTAINS, "folk"), Rule(Field.RATING, Op.AT_LEAST, "4")),
        order = Order.RATING, limit = 10)

    @Test fun writesTagnavi() {
        val b = SmartPlaylists.block(listOf(top))
        assertTrue(b, "%format \"fmt_folkbox_1\" \"%02d%s - %s\" rating canonicalartist title %sort = \"inverse\" %limit = \"10\" %strip = \"2\"" in b)
        assertTrue(b, "%menu_start \"custom\" \"Custom menu\"" in b)
        assertTrue(b, "\"Top folk\" -> title = \"fmt_folkbox_1\" ? genre ~ \"folk\" & rating >= \"8\"" in b)
    }

    @Test fun runsRules() {
        assertEquals(listOf("a", "c"), run(top))
        assertEquals(listOf("a", "b"), run(Playlist("x", listOf(Rule(Field.YEAR, Op.LESS, "1990")), order = Order.ARTIST)))
        assertEquals(listOf("c", "a", "b", "d"), run(Playlist("x", order = Order.MOST_PLAYED)))
        assertEquals(listOf("c", "a"), run(Playlist("x", order = Order.MOST_PLAYED, limit = 2)))
        assertEquals(listOf("b", "d"), run(Playlist("x", listOf(Rule(Field.PATH, Op.ENDS, ".mp3"), Rule(Field.ARTIST, Op.IS, "dan")), any = true)))
        assertEquals(listOf("a", "c"), run(Playlist("x", listOf(Rule(Field.GENRE, Op.ONE_OF, "folk|jazz")))))
        // An empty value would ask the user in Rockbox: such a rule is left out.
        assertEquals(4, run(Playlist("x", listOf(Rule(Field.GENRE, Op.IS, "")))).size)
    }

    @Test fun random() {
        val p = Playlist("Mix", listOf(Rule(Field.GENRE, Op.CONTAINS, "folk")), order = Order.RANDOM, limit = 2)
        assertTrue(SmartPlaylists.block(listOf(p)), "\"Mix\" ~> title = \"fmt_folkbox_1\" ? genre ~ \"folk\"" in SmartPlaylists.block(listOf(p)))
        val seen = HashSet<List<String>>()
        repeat(40) { i ->
            val ids = SmartPlaylists.tracks(p, tracks, 1, { stats[it] ?: Stats() }, kotlin.random.Random(i)).map { it.id }
            assertEquals(2, ids.size)
            assertTrue(ids.all { it in setOf("a", "c", "d") })
            seen += ids
        }
        assertTrue(seen.size > 3) // not always the same two
        assertEquals(listOf(p), SmartPlaylists.read(SmartPlaylists.replaceBlock(null, listOf(p))))
    }

    @Test fun readsBack() {
        val lists = listOf(
            top.copy(name = "Top folk"),
            Playlist("Fresh", listOf(Rule(Field.AGE, Op.LESS, "3"), Rule(Field.PLAYCOUNT, Op.IS, "0")), any = true, order = Order.LEAST_RECENT),
            Playlist("All"),
        )
        assertEquals(lists, SmartPlaylists.read(SmartPlaylists.replaceBlock(null, lists)))
    }

    @Test fun keepsHandWrittenLines() {
        val mine = "# mine\n%menu_start \"custom\" \"My menu\"\n\"Long\" -> title ? length > \"600000\"\n"
        val once = SmartPlaylists.replaceBlock(mine, listOf(top))
        assertTrue(once.startsWith(mine))
        assertTrue(once, "%menu_start \"custom\" \"My menu\"\n\"Top folk\"" in once)
        val twice = SmartPlaylists.replaceBlock(once, listOf(top.copy(name = "Other")))
        assertTrue(twice.startsWith(mine))
        assertTrue("Top folk" !in twice && "Other" in twice)
        assertEquals(mine, SmartPlaylists.replaceBlock(twice, emptyList()))
        // Lines after the block stay too.
        val after = once + "\"After\" -> title\n"
        assertTrue(SmartPlaylists.replaceBlock(after, emptyList()).endsWith("\"After\" -> title\n"))
    }

    @Test fun rockboxConfigShowsThem() {
        val custom = SmartPlaylists.replaceBlock(null, listOf(top))
        val navi = TagNavi.parse(File("../third_party/rockbox/apps/tagnavi.config").readText()) { if (it.endsWith(SmartPlaylists.FILE)) custom else null }
        val custom1 = navi.menu("main")!!.entries.first { it.label == "Custom menu" } as TagNavi.Entry.Sub
        assertEquals(listOf("Top folk"), navi.menu(custom1.menuId)!!.entries.map { it.label })
        // The stock menus after the %include are unchanged.
        assertEquals(28, navi.menu("custom_artist")!!.entries.size)
    }
}
