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

import java.net.URLDecoder

/**
 * Artist, album and song information, Cantata-style: MusicBrainz names the
 * thing and gives a few facts; its Wikidata (or Wikipedia) link leads to the
 * Wikipedia article in [lang], else in English, whose introduction is the text.
 * Every method returns null when nothing matches and throws IOException when
 * a service can't be reached.
 */
class MusicInfo(private val http: Http, private val lang: String) {
    enum class Fact { AREA, ACTIVE, GENRES, RELEASED, COMPOSERS, LYRICISTS }

    class Article(val title: String, val text: String, val url: String)

    /** One artist, album or song: its MusicBrainz name and page, facts, and the Wikipedia article if any. */
    class Entry(val name: String, val musicBrainzUrl: String, val facts: List<Pair<Fact, String>>, val article: Article?)

    fun artist(name: String): Entry? {
        if (name.isBlank()) return null
        val found = search("artist", "artist:${q(name)}", "artists").let { best(it, "name", name) } ?: return null
        val id = found.str("id") ?: return null
        val a = lookup("artist", id, "url-rels+genres") ?: return null
        val facts = mutableListOf<Pair<Fact, String>>()
        (a.obj("area").str("name") ?: a.obj("begin-area").str("name"))?.let { facts += Fact.AREA to it }
        years(a.obj("life-span"))?.let { facts += Fact.ACTIVE to it }
        genres(a)?.let { facts += Fact.GENRES to it }
        return Entry(a.str("name") ?: name, "${Http.MB}artist/$id", facts, article(a))
    }

    fun album(artist: String, album: String): Entry? {
        if (album.isBlank()) return null
        val query = "releasegroup:${q(album)}" + if (artist.isNotBlank()) " AND artist:${q(artist)}" else ""
        val found = search("release-group", query, "release-groups").let { best(it, "title", album) } ?: return null
        val id = found.str("id") ?: return null
        val g = lookup("release-group", id, "url-rels+genres") ?: return null
        val facts = mutableListOf<Pair<Fact, String>>()
        g.str("first-release-date")?.let { facts += Fact.RELEASED to it }
        genres(g)?.let { facts += Fact.GENRES to it }
        return Entry(g.str("title") ?: album, "${Http.MB}release-group/$id", facts, article(g))
    }

    /** A song: the recording ([musicBrainzId] from the tags if any, else searched), then the work it performs. */
    fun track(artist: String, title: String, musicBrainzId: String = ""): Entry? {
        var rec = musicBrainzId.trim().takeIf { MBID.matches(it) }?.let { lookup("recording", it, "work-rels") }
        if (rec == null) {
            if (title.isBlank()) return null
            fun find(t: String): Any? {
                val query = "recording:${q(t)}" + if (artist.isNotBlank()) " AND artist:${q(artist)}" else ""
                return search("recording", query, "recordings").let { best(it, "title", t) }
            }
            val bare = Lrclib.bareTitle(title)
            val found = find(title) ?: (if (bare != title && bare.isNotEmpty()) find(bare) else null) ?: return null
            rec = found.str("id")?.let { lookup("recording", it, "work-rels") } ?: return null
        }
        val recId = rec.str("id") ?: return null
        val facts = mutableListOf<Pair<Fact, String>>()
        rec.str("first-release-date")?.let { facts += Fact.RELEASED to it }
        val workId = rec.arr("relations").firstOrNull { it.str("type") == "performance" }.obj("work").str("id")
        val work = workId?.let { lookup("work", it, "artist-rels+url-rels") }
        if (work != null) {
            fun names(type: String) = work.arr("relations").filter { it.str("type") == type }
                .mapNotNull { it.obj("artist").str("name") }.distinct().joinToString(", ").takeIf { it.isNotEmpty() }
            (names("composer") ?: names("writer"))?.let { facts += Fact.COMPOSERS to it }
            names("lyricist")?.let { facts += Fact.LYRICISTS to it }
        }
        return Entry(rec.str("title") ?: title, "${Http.MB}recording/$recId", facts, work?.let { article(it) })
    }

    // ---- MusicBrainz --------------------------------------------------------------------

    private fun search(entity: String, query: String, listKey: String): List<Any?> {
        val body = http.get("${Http.MB}ws/2/$entity?query=${Http.enc(query)}&limit=10&fmt=json") ?: return emptyList()
        return Json.parse(body).arr(listKey)
    }

    private fun lookup(entity: String, id: String, inc: String): Map<String, Any?>? {
        val body = http.get("${Http.MB}ws/2/$entity/$id?inc=$inc&fmt=json") ?: return null
        @Suppress("UNCHECKED_CAST")
        return Json.parse(body) as? Map<String, Any?>
    }

    // ---- Wikipedia ----------------------------------------------------------------------

    /** The Wikipedia introduction an entity's Wikidata (or Wikipedia) link leads to. */
    private fun article(entity: Map<String, Any?>): Article? {
        val urls = entity.arr("relations").mapNotNull { r -> r.str("type")?.let { it to (r.obj("url").str("resource") ?: "") } }
        urls.firstOrNull { it.first == "wikidata" }?.second?.substringAfterLast('/')?.takeIf { QID.matches(it) }?.let { qid ->
            sitelink(qid)?.let { (l, t) -> return extract(l, t) }
        }
        urls.firstOrNull { it.first == "wikipedia" }?.second?.let { WIKI_URL.matchEntire(it) }?.let { m ->
            return extract(m.groupValues[1], URLDecoder.decode(m.groupValues[2], "UTF-8").replace('_', ' '))
        }
        return null
    }

    /** The article's language and title: [lang] if it has one, else English. */
    private fun sitelink(qid: String): Pair<String, String>? {
        val body = http.get("https://www.wikidata.org/w/api.php?action=wbgetentities&ids=$qid&props=sitelinks&format=json")
            ?: return null
        val links = Json.parse(body).obj("entities").obj(qid).obj("sitelinks")
        for (l in listOf(lang, "en").distinct()) links.obj("${l}wiki").str("title")?.let { return l to it }
        return null
    }

    private fun extract(l: String, title: String): Article? {
        val body = http.get("https://$l.wikipedia.org/w/api.php?action=query&prop=extracts&exintro=1&explaintext=1" +
            "&redirects=1&format=json&formatversion=2&titles=${Http.enc(title)}") ?: return null
        val page = Json.parse(body).obj("query").arr("pages").firstOrNull() ?: return null
        val text = page.str("extract")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val t = page.str("title") ?: title
        return Article(t, text, "https://$l.wikipedia.org/wiki/${Http.enc(t.replace(' ', '_')).replace("%2F", "/")}")
    }

    companion object {
        private val MBID = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
        private val QID = Regex("Q[0-9]+")
        private val WIKI_URL = Regex("https?://([a-z-]+)\\.wikipedia\\.org/wiki/(.+)")
        private const val MIN_SCORE = 90.0

        /** A Lucene phrase for MusicBrainz search, its special characters escaped. */
        internal fun q(s: String): String =
            "\"" + s.trim().replace(Regex("([+\\-&|!(){}\\[\\]^\"~*?:\\\\/])"), "\\\\$1") + "\""

        /** For comparing names: no case, accents or punctuation ("Bande A' Part" = "Bande à part"). */
        internal fun norm(s: String?): String =
            java.text.Normalizer.normalize((s ?: "").lowercase(), java.text.Normalizer.Form.NFD)
                .replace(Regex("\\p{M}+"), "").replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

        /** The search result named exactly [name] (ignoring case) with a good score, else a perfect-score one. */
        internal fun best(list: List<Any?>, key: String, name: String): Any? {
            val good = list.filter { (it.num("score") ?: 0.0) >= MIN_SCORE }
            return good.firstOrNull { norm(it.str(key)) == norm(name) }
                ?: good.firstOrNull { (it.num("score") ?: 0.0) >= 100.0 && norm(it.str(key)).startsWith(norm(name)) }
        }

        internal fun years(span: Map<String, Any?>?): String? {
            val b = span.str("begin")?.take(4) ?: return null
            val e = span.str("end")?.take(4)
            return when {
                e != null && e != b -> "$b – $e"
                e != null -> b
                span.bool("ended") -> b
                else -> "$b –"
            }
        }

        internal fun genres(e: Map<String, Any?>): String? =
            e.arr("genres").sortedByDescending { it.num("count") ?: 0.0 }.mapNotNull { it.str("name") }
                .take(4).joinToString(", ").takeIf { it.isNotEmpty() }
    }
}
