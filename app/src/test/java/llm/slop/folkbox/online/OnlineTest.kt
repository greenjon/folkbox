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
package llm.slop.folkbox.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

/** Online Info's JSON reader, cache, LRCLIB matching and the MusicBrainz → Wikipedia chain, offline. */
class OnlineTest {
    @get:Rule val tmp = TemporaryFolder()

    // ---- Json -----------------------------------------------------------------------------

    @Test fun jsonParsesNestedValues() {
        val v = Json.parse("""{"a": [1, 2.5, -3e2], "b": {"c": "x\"y\u00e9\n"}, "t": true, "f": false, "n": null}""")
        assertEquals(listOf(1.0, 2.5, -300.0), v.arr("a"))
        assertEquals("x\"yé\n", v.obj("b").str("c"))
        assertTrue(v.bool("t"))
        assertFalse(v.bool("f"))
        assertNull(v.str("n"))
        assertNull(v.str("missing"))
        assertEquals(emptyList<Any?>(), Json.parse("[]"))
        assertEquals(emptyMap<String, Any?>(), Json.parse(" { } "))
    }

    @Test fun jsonRejectsBrokenText() {
        for (bad in listOf("{", "[1,", "{\"a\" 1}", "tru", "\"open", "[1] x")) {
            try { Json.parse(bad); fail("parsed $bad") } catch (_: Json.Error) {}
        }
    }

    // ---- Http and the cache ---------------------------------------------------------------

    private class FakeNet(val answers: Map<String, Pair<Int, String>>) {
        val asked = mutableListOf<String>()
        fun fetch(url: String, @Suppress("UNUSED_PARAMETER") ua: String): Pair<Int, String> {
            asked += url
            return answers.entries.firstOrNull { url.startsWith(it.key) }?.value ?: (404 to "")
        }
    }

    @Test fun httpCachesHitsAndMissesButNotFailures() {
        var now = 1_000_000L
        val net = FakeNet(mapOf("https://a/ok" to (200 to "body"), "https://a/err" to (503 to "")))
        val http = Http("UA", OnlineCache(tmp.root, { now }), net::fetch, { now }, {})
        assertEquals("body", http.get("https://a/ok"))
        assertEquals("body", http.get("https://a/ok"))
        assertNull(http.get("https://a/none"))
        assertNull(http.get("https://a/none"))
        assertEquals(listOf("https://a/ok", "https://a/none"), net.asked)
        repeat(2) { try { http.get("https://a/err"); fail() } catch (_: IOException) {} }
        assertEquals(4, net.asked.size)
        // A miss is forgotten after a week, a hit after 30 days.
        now += 8 * OnlineCache.DAY
        assertEquals("body", http.get("https://a/ok"))
        assertNull(http.get("https://a/none"))
        assertEquals(5, net.asked.size)
        now += 31 * OnlineCache.DAY
        http.get("https://a/ok")
        assertEquals(6, net.asked.size)
    }

    @Test fun httpRefusesPlainHttp() {
        val http = Http("UA", null, FakeNet(emptyMap())::fetch)
        try { http.get("http://example.com/"); fail() } catch (_: IllegalArgumentException) {}
    }

    @Test fun musicBrainzRequestsAreSpacedOut() {
        var now = 0L
        val waits = mutableListOf<Long>()
        val http = Http("UA", null, { _, _ -> 200 to "{}" }, { now }, { waits += it; now += it })
        http.get("${Http.MB}ws/2/artist/1")
        http.get("${Http.MB}ws/2/artist/2")
        http.get("https://lrclib.net/api/x")
        assertEquals(listOf(Http.MB_GAP_MS), waits)
    }

    @Test fun cacheClearEmptiesIt() {
        val c = OnlineCache(tmp.root)
        c.put("k", "v")
        assertEquals("v", c.get("k")?.body)
        c.clear()
        assertNull(c.get("k"))
    }

    // ---- LRCLIB ---------------------------------------------------------------------------

    @Test fun lrclibPrefersSyncedLyricsOfTheRightLength() {
        val records = Json.parse("""[
            {"duration": 300, "syncedLyrics": "[00:01.00]wrong length"},
            {"duration": 200, "instrumental": true, "plainLyrics": ""},
            {"duration": 201, "plainLyrics": "plain"},
            {"duration": 199.5, "syncedLyrics": "[00:01.00]synced"}
        ]""") as List<*>
        val f = Lrclib.pick(records, 200_000)!!
        assertTrue(f.synced)
        assertEquals("[00:01.00]synced", f.text)
        assertEquals("plain", Lrclib.pick(records.take(3), 200_000)!!.text)
        assertNull(Lrclib.pick(records.take(2), 200_000))
    }

    @Test fun lrclibTriesTheExactMatchThenSearches() {
        val net = FakeNet(mapOf(
            "https://lrclib.net/api/get?" to (404 to "{}"),
            "https://lrclib.net/api/search?" to (200 to """[{"duration": 180, "plainLyrics": "la la"}]"""),
        ))
        val f = Lrclib(Http("UA", null, net::fetch)).find("A B", "Song", "Album", 180_400)
        assertEquals("la la", f?.text)
        assertEquals(2, net.asked.size)
        assertTrue(net.asked[0], net.asked[0].contains("artist_name=A%20B") && net.asked[0].contains("duration=180"))
        assertNull(Lrclib(Http("UA", null, net::fetch)).find("", "Song", "", 0))
    }

    @Test fun bracketedNotesComeOffTitles() {
        assertEquals("The Killing Moon", Lrclib.bareTitle("The Killing Moon (Originally Performed by Echo & The Bunnymen)"))
        assertEquals("Song", Lrclib.bareTitle("Song [2011 Remaster] (Live)"))
        assertEquals("Plain", Lrclib.bareTitle("Plain"))
    }

    // ---- MusicBrainz, Wikidata, Wikipedia --------------------------------------------------

    private val artistNet = FakeNet(mapOf(
        "${Http.MB}ws/2/artist?" to (200 to """{"artists": [
            {"id": "x1", "name": "The Beatles Tribute", "score": 100},
            {"id": "b1", "name": "The Beatles", "score": 98}]}"""),
        "${Http.MB}ws/2/artist/b1?" to (200 to """{"id": "b1", "name": "The Beatles",
            "area": {"name": "United Kingdom"}, "life-span": {"begin": "1960", "end": "1970-04-10", "ended": true},
            "genres": [{"name": "pop", "count": 3}, {"name": "rock", "count": 9}],
            "relations": [{"type": "wikidata", "url": {"resource": "https://www.wikidata.org/wiki/Q1299"}}]}"""),
        "https://www.wikidata.org/w/api.php?" to (200 to """{"entities": {"Q1299": {"sitelinks": {
            "enwiki": {"title": "The Beatles"}, "dewiki": {"title": "The Beatles (Band)"}}}}}"""),
        "https://de.wikipedia.org/w/api.php?" to (200 to """{"query": {"pages": [{"title": "The Beatles (Band)",
            "extract": "Die Beatles waren eine Band.\nAus Liverpool."}]}}"""),
    ))

    @Test fun artistInfoFollowsWikidataToTheRightWikipedia() {
        val e = MusicInfo(Http("UA", null, artistNet::fetch), "de").artist("the beatles")!!
        assertEquals("The Beatles", e.name)
        assertEquals("${Http.MB}artist/b1", e.musicBrainzUrl)
        assertEquals(listOf(MusicInfo.Fact.AREA to "United Kingdom", MusicInfo.Fact.ACTIVE to "1960 – 1970",
            MusicInfo.Fact.GENRES to "rock, pop"), e.facts)
        assertEquals("Die Beatles waren eine Band.\nAus Liverpool.", e.article?.text)
        assertEquals("https://de.wikipedia.org/wiki/The_Beatles_%28Band%29", e.article?.url)
    }

    @Test fun artistInfoFallsBackToEnglishWikipedia() {
        val net = FakeNet(artistNet.answers + mapOf("https://en.wikipedia.org/w/api.php?" to
            (200 to """{"query": {"pages": [{"title": "The Beatles", "extract": "English."}]}}""")))
        val e = MusicInfo(Http("UA", null, net::fetch), "fr").artist("The Beatles")!!
        assertEquals("English.", e.article?.text)
    }

    @Test fun noGoodMatchIsNothing() {
        val net = FakeNet(mapOf("${Http.MB}ws/2/artist?" to (200 to """{"artists": [{"id": "z", "name": "Someone Else", "score": 95}]}""")))
        assertNull(MusicInfo(Http("UA", null, net::fetch), "en").artist("Nobody"))
        assertNull(MusicInfo(Http("UA", null, net::fetch), "en").artist(""))
    }

    @Test fun trackInfoUsesTheTagIdAndTheWork() {
        val id = "0123abcd-0000-1111-2222-333344445555"
        val net = FakeNet(mapOf(
            "${Http.MB}ws/2/recording/$id?" to (200 to """{"id": "$id", "title": "Yesterday", "first-release-date": "1965-08-06",
                "relations": [{"type": "performance", "work": {"id": "w1", "title": "Yesterday"}}]}"""),
            "${Http.MB}ws/2/work/w1?" to (200 to """{"relations": [
                {"type": "composer", "artist": {"name": "John Lennon"}}, {"type": "composer", "artist": {"name": "Paul McCartney"}},
                {"type": "lyricist", "artist": {"name": "Paul McCartney"}},
                {"type": "wikipedia", "url": {"resource": "https://en.wikipedia.org/wiki/Yesterday_(Beatles_song)"}}]}"""),
            "https://en.wikipedia.org/w/api.php?" to (200 to """{"query": {"pages": [{"title": "Yesterday (Beatles song)", "extract": "A song."}]}}"""),
        ))
        val e = MusicInfo(Http("UA", null, net::fetch), "en").track("The Beatles", "Yesterday", id)!!
        assertEquals(listOf(MusicInfo.Fact.RELEASED to "1965-08-06", MusicInfo.Fact.COMPOSERS to "John Lennon, Paul McCartney",
            MusicInfo.Fact.LYRICISTS to "Paul McCartney"), e.facts)
        assertEquals("A song.", e.article?.text)
        assertTrue(net.asked.none { it.contains("query=") })
        assertTrue(net.asked.last(), net.asked.last().contains("titles=Yesterday%20%28Beatles%20song%29"))
    }

    @Test fun albumInfoWithoutAnArticleStillHasFacts() {
        val net = FakeNet(mapOf(
            "${Http.MB}ws/2/release-group?" to (200 to """{"release-groups": [{"id": "g1", "title": "Abbey Road", "score": 100}]}"""),
            "${Http.MB}ws/2/release-group/g1?" to (200 to """{"id": "g1", "title": "Abbey Road", "first-release-date": "1969-09-26"}"""),
        ))
        val e = MusicInfo(Http("UA", null, net::fetch), "en").album("The Beatles", "Abbey Road")!!
        assertEquals(listOf(MusicInfo.Fact.RELEASED to "1969-09-26"), e.facts)
        assertNull(e.article)
        assertTrue(net.asked[0], net.asked[0].contains("query=releasegroup%3A%22Abbey%20Road%22%20AND%20artist%3A%22The%20Beatles%22"))
    }

    @Test fun namesCompareWithoutAccentsOrPunctuation() {
        assertEquals(MusicInfo.norm("Bande à part"), MusicInfo.norm("Bande A' Part"))
        assertEquals(MusicInfo.norm("Sigur Rós"), MusicInfo.norm("sigur ros"))
        assertTrue(MusicInfo.norm("AC/DC") != MusicInfo.norm("ACDC"))
    }

    @Test fun searchTextIsEscaped() {
        assertEquals("\"AC\\/DC\"", MusicInfo.q("AC/DC"))
        assertEquals("\"Who\\? \\\"Me\\\"\"", MusicInfo.q("Who? \"Me\""))
    }

    @Test fun yearsRead() {
        assertEquals("1960 – 1970", MusicInfo.years(mapOf("begin" to "1960", "end" to "1970-04-10")))
        assertEquals("1994 –", MusicInfo.years(mapOf("begin" to "1994-02")))
        assertEquals("1999", MusicInfo.years(mapOf("begin" to "1999", "ended" to true)))
        assertNull(MusicInfo.years(null))
        assertNotNull(MusicInfo.years(mapOf("begin" to "2001", "end" to "2001")))
    }
}
