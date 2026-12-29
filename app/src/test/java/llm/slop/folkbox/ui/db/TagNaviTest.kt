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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Runs Rockbox's real tagnavi.config over a few fake tracks. */
class TagNaviTest {
    private val navi = TagNavi.parse(
        File("../third_party/rockbox/apps/tagnavi.config").readText(),
    ) { null }

    private fun t(id: String, title: String, artist: String, album: String, n: Int, year: Int = 2000,
                  albumArtist: String = "", genre: String = "", commit: Int = 1) =
        Track(id, "d", "dir", "/$artist/$album/$id.flac", title, artist, album, albumArtist, genre, "",
            year, n, 0, 125_000, 320, 0, 0, commit)

    private val tracks = listOf(
        t("a1", "Second", "Beta", "Bee Album", 2),
        t("a2", "First", "Beta", "Bee Album", 1),
        t("a3", "Track 10", "alpha", "Alpha One", 10, year = 1999),
        t("a4", "Track 9", "alpha", "Alpha One", 9, year = 1999),
        t("a5", "", "", "", 0, year = 0),
        t("a6", "Only AA", "", "Comp", 1, albumArtist = "Various", commit = 3),
    )
    private val q = Query(navi, tracks, commits = 3, playing = tracks[0], stats = { Stats() })

    private fun entry(menu: String, label: String) =
        navi.menu(menu)!!.entries.first { it.label == label } as TagNavi.Entry.Chain

    @Test fun mainMenu() {
        assertEquals("main", navi.root)
        val labels = navi.menu("main")!!.entries.map { it.label }
        assertTrue(labels.containsAll(listOf("Artist", "Album", "Genre", "Year", "First Letter", "Search", "Shuffle Songs")))
        assertFalse("Edit Menus" in labels) // %edit_menus: no menu editor here
        assertEquals(28, navi.menu("custom_artist")!!.entries.size) // Numeric, A-Z, Special
    }

    @Test fun interpretNumbersOff() {
        val plain = Query(navi, tracks, commits = 3, playing = tracks[0], stats = { Stats() }, natural = false)
        val e = entry("main", "Artist")
        val l2 = Level(e, 2, listOf("alpha", "Alpha One"), emptyMap(), "Alpha One")
        // Rockbox strncasecmp: digit by digit, so "Track 10" before "Track 9" by title.
        assertEquals(listOf("09. Track 9 - 02:05", "10. Track 10 - 02:05"), plain.trackLines(l2).map { it.first })
        val mini = TagNavi.parse("%menu_start \"m\" \"M\"\n\"T\" -> title\n") { null }
        val t = mini.menu("m")!!.entries.first() as TagNavi.Entry.Chain
        fun titles(natural: Boolean) = Query(mini, tracks, 3, null, { Stats() }, natural)
            .trackLines(Level(t, 0, emptyList(), emptyMap(), "T")).map { it.first }.filter { it.startsWith("Track") }
        assertEquals(listOf("Track 10", "Track 9"), titles(false))
        assertEquals(listOf("Track 9", "Track 10"), titles(true))
    }

    @Test fun artistAlbumTitle() {
        val e = entry("main", "Artist")
        val l0 = Level(e, 0, emptyList(), emptyMap(), "Artist")
        // canonicalartist falls back to album artist; empty shows as [Untagged].
        assertEquals(listOf("[Untagged]", "alpha", "Beta", "Various"), q.values(l0))
        val l1 = Level(e, 1, listOf("alpha"), emptyMap(), "alpha")
        assertEquals(listOf("Alpha One"), q.values(l1))
        val l2 = Level(e, 2, listOf("alpha", "Alpha One"), emptyMap(), "Alpha One")
        // fmt_title: "%02d. %s - %02d:%02d" tracknum title Lm Ls, natural sort.
        assertEquals(listOf("09. Track 9 - 02:05", "10. Track 10 - 02:05"), q.trackLines(l2).map { it.first })
    }

    @Test fun untaggedUsesFileName() {
        val e = entry("main", "Album")
        val l = Level(e, 1, listOf("[Untagged]"), emptyMap(), "x")
        assertEquals(listOf("a5.flac - 02:05 (///a5.flac)"), q.trackLines(l).map { it.first })
    }

    @Test fun allTracksAndYearCondition() {
        val e = entry("main", "Year")
        val l0 = Level(e, 0, emptyList(), emptyMap(), "Year")
        assertEquals(listOf("1999", "2000"), q.values(l0)) // year > "0" drops the untagged one
        assertEquals(3, q.allTracks(Level(e, 1, listOf("2000"), emptyMap(), "")).size)
    }

    @Test fun searchAsksAndMatches() {
        val e = entry("search", "Album")
        val ask = e.steps.flatMap { it.cond?.clauses.orEmpty() }.single { it.asksUser }
        val l = Level(e, 0, emptyList(), mapOf(ask to "alpha"), "")
        assertEquals(listOf("Alpha One"), q.values(l))
    }

    @Test fun firstLetterAndRecent() {
        val b = navi.menu("custom_artist")!!.entries.first { it.label == "B" } as TagNavi.Entry.Chain
        assertEquals(listOf("Beta"), q.values(Level(b, 0, emptyList(), emptyMap(), "")))
        val recent = entry("main", "Recently Added")
        assertEquals(4, q.values(Level(recent, 0, emptyList(), emptyMap(), "")).size) // every album is < 4 scans old
        val same = navi.menu("same")!!.entries.first { it.label == "Album" } as TagNavi.Entry.Chain
        assertEquals(2, q.trackLines(Level(same, 0, emptyList(), emptyMap(), "")).size)
    }

    @Test fun playbackHistory() {
        // a1: played 5 times in full; a3: twice, half each time; a4 once, rated 7.
        val st = mapOf(
            "a1" to Stats(playcount = 5, playtime = 5 * 125_000L, lastplayed = 2),
            "a3" to Stats(playcount = 2, playtime = 125_000L, lastplayed = 7),
            "a4" to Stats(playcount = 1, rating = 7, playtime = 125_000L, lastplayed = 4),
        )
        val rq = Query(navi, tracks, commits = 3, playing = null, stats = { st[it] ?: Stats() })
        // fmt_mostplayed "%2d|%3d %s (%s)" playcount autoscore title canonicalartist, sorted inverse.
        val most = rq.trackLines(Level(entry("runtime", "Most played (Plays|Score)"), 0, emptyList(), emptyMap(), "x"))
        assertEquals(listOf(" 5|100 Second (Beta)", " 2| 50 Track 10 (alpha)", " 1|100 Track 9 (alpha)"), most.map { it.first })
        // fmt_lastplayed "%06d%s - %s" lastplayed ..., inverse, the 6-digit key stripped.
        val recent = rq.trackLines(Level(entry("runtime", "Recently played tracks"), 0, emptyList(), emptyMap(), "x"))
        assertEquals(listOf("alpha - Track 10", "alpha - Track 9", "Beta - Second"), recent.map { it.first })
        // "User Rating" -> rating: the values present.
        assertEquals(listOf("0", "7"), rq.values(Level(entry("main", "User Rating"), 0, emptyList(), emptyMap(), "x")))
    }

    @Test fun stripKeepsShorterLines() {
        val n = TagNavi.parse("%format \"f\" \"%s\" title %strip = \"3\"\n%menu_start \"m\" \"M\"\n\"T\" -> title = \"f\"\n") { null }
        val e = n.menu("m")!!.entries.first() as TagNavi.Entry.Chain
        val short = listOf(t("s1", "Go", "A", "B", 1), t("s2", "One", "A", "B", 2), t("s3", "Title", "A", "B", 3))
        val lines = Query(n, short, commits = 1, playing = null, stats = { Stats() })
            .trackLines(Level(e, 0, emptyList(), emptyMap(), "T"))
        assertEquals(listOf("Go", "", "le"), lines.map { it.first })
    }

    @Test fun changelogLine() {
        val m = TagDb.parseChangelogLine("""artist="A \"B\"" filename="/Music/x.mp3" playcount="3" title="l1\nl2" """)
        assertEquals("A \"B\"", m["artist"])
        assertEquals("/Music/x.mp3", m["filename"])
        assertEquals("3", m["playcount"])
        assertEquals("l1\nl2", m["title"])
    }

    @Test fun customMenuIncludedWithReload() {
        val custom = """
            %menu_start "custom" "My menus"
            "Beta only" -> canonicalartist ? canonicalartist == "Beta" -> title = "fmt_title"
            "Reload" -> %reload
        """.trimIndent()
        val asked = mutableListOf<String>()
        val n = TagNavi.parse(File("../third_party/rockbox/apps/tagnavi.config").readText()) { path ->
            asked += path
            custom.takeIf { path.endsWith("/tagnavi_custom.config") }
        }
        assertEquals(listOf("/.rockbox/tagnavi_custom.config"), asked)
        val entries = n.menu("custom")!!.entries.map { it as TagNavi.Entry.Chain }
        assertEquals(listOf("Beta only", "Reload"), entries.map { it.label })
        assertEquals(listOf(false, true), entries.map { it.isReload })
        val q = Query(n, tracks, commits = 3, playing = tracks[0], stats = { Stats() })
        assertEquals(listOf("Beta"), q.values(Level(entries[0], 0, emptyList(), emptyMap(), "")))
    }

    @Test fun rootMenuFallsBackToTheFirst() {
        // initialize_tagtree(): rootmenu 0 when none is set, or it names no menu.
        val menu = "%menu_start \"mine\" \"My menus\"\n\"Artists\" -> artist -> title\n"
        assertEquals("mine", TagNavi.parse(menu) { null }.root)
        assertEquals("mine", TagNavi.parse(menu + "%root_menu \"gone\"\n") { null }.root)
    }
}
