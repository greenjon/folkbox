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
import llm.slop.folkbox.ui.db.SmartPlaylists.Sort
import llm.slop.folkbox.ui.db.SmartPlaylists.Playlist
import llm.slop.folkbox.ui.db.SmartPlaylists.Rule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import llm.slop.folkbox.ui.db.SmartPlaylists.BEGIN
import llm.slop.folkbox.ui.db.SmartPlaylists.END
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

    private val top = Playlist("Top \"folk\"", listOf(listOf(Rule(Field.GENRE, Op.CONTAINS, "folk"), Rule(Field.RATING, Op.AT_LEAST, "4"))),
        sort = Sort.RATING, descending = true, limit = 10)

    @Test fun writesTagnavi() {
        val b = SmartPlaylists.block(listOf(top))
        assertTrue(b, "%format \"fmt_folkbox_1\" \"%02d%s - %s\" rating canonicalartist title %sort = \"inverse\" %limit = \"10\" %strip = \"2\"" in b)
        assertTrue(b, "%menu_start \"custom\" \"Custom menu\"" in b)
        assertTrue(b, "\"Top folk\" -> title = \"fmt_folkbox_1\" ? genre ~ \"folk\" & rating >= \"7\"" in b)
    }

    @Test fun runsRules() {
        assertEquals(listOf("a", "c"), run(top))
        assertEquals(listOf("a", "b"), run(Playlist("x", listOf(listOf(Rule(Field.YEAR, Op.LESS, "1990"))))))
        assertEquals(listOf("c", "a", "b", "d"), run(Playlist("x", sort = Sort.PLAYCOUNT, descending = true)))
        assertEquals(listOf("c", "a"), run(Playlist("x", sort = Sort.PLAYCOUNT, descending = true, limit = 2)))
        assertEquals(listOf("d", "b", "a", "c"), run(Playlist("x", sort = Sort.PLAYCOUNT)))
        assertEquals(listOf("b", "d"), run(Playlist("x", listOf(listOf(Rule(Field.PATH, Op.ENDS, ".mp3")), listOf(Rule(Field.ARTIST, Op.IS, "dan"))))))
        assertEquals(listOf("a", "c"), run(Playlist("x", listOf(listOf(Rule(Field.GENRE, Op.ONE_OF, "folk|jazz"))))))
        // An empty value would ask the user in Rockbox: such a rule is left out.
        assertEquals(4, run(Playlist("x", listOf(listOf(Rule(Field.GENRE, Op.IS, ""))))).size)
    }

    @Test fun commentAndGroupingRules() {
        val list = listOf(
            Track("x", "d", "dir", "/x.flac", "Gloria", "Ann", "Al", "", "", "", 0, 1, 0, 1000, 320, 0, 0, 1, comment = "Live in Oslo", grouping = "Mass"),
            Track("y", "d", "dir", "/y.flac", "Mass", "Bob", "Al", "", "", "", 0, 1, 0, 1000, 320, 0, 0, 1))
        fun ids(r: Rule) = SmartPlaylists.tracks(Playlist("x", listOf(listOf(r))), list, 1, stats = { Stats() }).map { it.id }
        assertEquals(listOf("x"), ids(Rule(Field.COMMENT, Op.CONTAINS, "live")))
        assertEquals(listOf("y"), ids(Rule(Field.COMMENT, Op.NOT_CONTAINS, "live")))
        // A song with no grouping has its title there, as in Rockbox's database.
        assertEquals(listOf("x", "y"), ids(Rule(Field.GROUPING, Op.IS, "Mass")))
    }

    @Test fun textSorts() {
        val b = SmartPlaylists.block(listOf(Playlist("T", sort = Sort.TITLE, descending = true), Playlist("Y", sort = Sort.GENRE)))
        assertTrue(b, "%format \"fmt_folkbox_1\" \"%s - %s\" title canonicalartist %sort = \"inverse\"" in b)
        assertTrue(b, "%format \"fmt_folkbox_2\" \"%s - %s - %s\" genre canonicalartist title" in b)
        assertEquals(listOf("b", "c", "a", "d"), run(Playlist("T", sort = Sort.TITLE, descending = true)))   // Two, Three, One, Four
        assertEquals(listOf("a", "c", "d", "b"), run(Playlist("G", sort = Sort.GENRE)))
    }

    @Test fun excludeIsNegatedIntoEveryGroup() {
        val p = Playlist("x", listOf(listOf(Rule(Field.GENRE, Op.CONTAINS, "folk")), listOf(Rule(Field.YEAR, Op.LESS, "1990"))),
            exclude = listOf(Rule(Field.ARTIST, Op.IS, "Ann"), Rule(Field.RATING, Op.AT_LEAST, "4")))
        val b = SmartPlaylists.block(listOf(p))
        assertTrue(b, "? genre ~ \"folk\" & artist != \"Ann\" & rating < \"7\" | year < \"1990\" & artist != \"Ann\" & rating < \"7\"" in b)
        // a: Ann; c: 4 stars. b: 1985, 3 stars; d: folk rock, unrated.
        assertEquals(listOf("b", "d"), run(p))
        assertEquals(7, p.clauseCount())
        // Exclude alone: everything but.
        assertEquals(listOf("b", "c", "d"), run(Playlist("x", exclude = listOf(Rule(Field.ARTIST, Op.STARTS, "an")))))
    }

    @Test fun includeUnrated() {
        val p = Playlist("x", listOf(listOf(Rule(Field.GENRE, Op.CONTAINS, "folk"), Rule(Field.RATING, Op.AT_LEAST, "5"))), unrated = true)
        assertEquals(listOf("a", "d"), run(p))
        assertTrue(SmartPlaylists.block(listOf(p)).contains("? genre ~ \"folk\" & rating >= \"9\" | genre ~ \"folk\" & rating = \"0\""))
        // No rating rule: nothing to add.
        assertEquals(1, Playlist("x", listOf(listOf(Rule(Field.GENRE, Op.IS, "Rock"))), unrated = true).groups().size)
    }

    @Test fun starsCountAsShown() {
        // A rating of 7 shows as 4 stars, so "at least 4" takes it and "less than 4" doesn't.
        val odd = mapOf("a" to Stats(rating = 7), "b" to Stats(rating = 6))
        fun ids(r: Rule) = SmartPlaylists.tracks(Playlist("x", listOf(listOf(r))), tracks, 1, stats = { odd[it] ?: Stats() }).map { it.id }
        assertEquals(listOf("a"), ids(Rule(Field.RATING, Op.AT_LEAST, "4")))
        assertEquals(listOf("b", "c", "d"), ids(Rule(Field.RATING, Op.LESS, "4")))
        assertEquals(listOf("a"), ids(Rule(Field.RATING, Op.MORE, "3")))
        assertEquals(listOf("b", "c", "d"), ids(Rule(Field.RATING, Op.AT_MOST, "3")))
        // Each reads back as written.
        val p = Playlist("x", listOf(Op.AT_LEAST, Op.MORE, Op.LESS, Op.AT_MOST, Op.IS).map { listOf(Rule(Field.RATING, it, "3")) })
        assertEquals(listOf(p), SmartPlaylists.read(SmartPlaylists.replaceBlock(null, listOf(p))))
    }

    @Test fun rockboxLimits() {
        assertEquals(63, SmartPlaylists.cleanName("x".repeat(80)).length)
        assertEquals(null, SmartPlaylists.problem(top))
        val long = Playlist("x", listOf(listOf(Rule(Field.GENRE, Op.ONE_OF, "y".repeat(300)))))
        assertEquals(SmartPlaylists.Problem.ValueTooLong, SmartPlaylists.problem(long))
        val wide = Playlist("x", (1..12).map { listOf(Rule(Field.TITLE, Op.CONTAINS, "z".repeat(90))) })
        assertTrue(SmartPlaylists.problem(wide) is SmartPlaylists.Problem.LineTooLong)
    }

    @Test fun lengthInMinutesAndSeconds() {
        val r = Rule(Field.LENGTH, Op.AT_LEAST, "2:59")
        assertEquals("179000", r.written())
        assertEquals(4, run(Playlist("x", listOf(listOf(r)))).size)
        assertEquals(0, run(Playlist("x", listOf(listOf(r.copy(value = "3:01"))))).size)
        assertTrue(!r.copy(value = "3:75").usable)
        // Older files' whole minutes still read back.
        val old = "$BEGIN\n%format \"fmt_folkbox_1\" \"%s - %s\" canonicalartist title\n%menu_start \"custom\" \"Custom menu\"\n" +
            "\"Long\" -> title = \"fmt_folkbox_1\" ? lm > \"5\"\n$END\n"
        assertEquals(listOf(Playlist("Long", listOf(listOf(Rule(Field.LENGTH_MIN, Op.MORE, "5"))))), SmartPlaylists.read(old))
    }

    @Test fun random() {
        val p = Playlist("Mix", listOf(listOf(Rule(Field.GENRE, Op.CONTAINS, "folk"))), sort = Sort.RANDOM, limit = 2)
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
            Playlist("Fresh", listOf(listOf(Rule(Field.AGE, Op.LESS, "3")), listOf(Rule(Field.PLAYCOUNT, Op.IS, "0"))), sort = Sort.LAST_PLAYED),
            Playlist("All"),
            Playlist("Mixed", listOf(listOf(Rule(Field.GENRE, Op.ONE_OF, "Reggae|Dub"), Rule(Field.RATING, Op.AT_LEAST, "3")),
                listOf(Rule(Field.ARTIST, Op.IS, "Bob"))),
                exclude = listOf(Rule(Field.TITLE, Op.CONTAINS, "live"), Rule(Field.LENGTH, Op.MORE, "10:00")),
                unrated = true, sort = Sort.ALBUM, descending = true),
            Playlist("Not", exclude = listOf(Rule(Field.GENRE, Op.STARTS, "Christmas"))),
        )
        assertEquals(lists, SmartPlaylists.read(SmartPlaylists.replaceBlock(null, lists)))
    }

    @Test fun readsTheOldAnyForm() {
        // Before include and exclude, Any was rules joined by |: each is a group of its own.
        val old = "$BEGIN\n%format \"fmt_folkbox_1\" \"%08d%s - %s\" lastplayed canonicalartist title %strip = \"8\"\n" +
            "%menu_start \"custom\" \"Custom menu\"\n\"Fresh\" -> title = \"fmt_folkbox_1\" ? entryage < \"3\" | playcount = \"0\"\n$END\n"
        assertEquals(listOf(Playlist("Fresh", listOf(listOf(Rule(Field.AGE, Op.LESS, "3")), listOf(Rule(Field.PLAYCOUNT, Op.IS, "0"))),
            sort = Sort.LAST_PLAYED)), SmartPlaylists.read(old))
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
