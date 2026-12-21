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

import kotlin.math.abs

/**
 * Lyrics from LRCLIB (https://lrclib.net), an open lyrics database: synced
 * (.lrc text) where it has them, else plain. The exact match first (artist,
 * title, album, length), then a search, keeping a result whose length is
 * within a few seconds of the track's.
 */
class Lrclib(private val http: Http) {
    /** [text] is .lrc text when [synced], else plain lines. */
    class Found(val text: String, val synced: Boolean)

    fun find(artist: String, title: String, album: String, lengthMs: Long): Found? {
        if (artist.isBlank() || title.isBlank()) return null
        val secs = lengthMs / 1000
        if (album.isNotBlank() && secs > 0) {
            val url = "$BASE/get?artist_name=${Http.enc(artist)}&track_name=${Http.enc(title)}" +
                "&album_name=${Http.enc(album)}&duration=$secs"
            http.get(url)?.let { body -> pick(listOf(Json.parse(body)), lengthMs)?.let { return it } }
        }
        search(artist, title, lengthMs)?.let { return it }
        // "Song (Live)", "Song [Remastered]": the title without its bracketed notes.
        val bare = bareTitle(title)
        return if (bare != title && bare.isNotEmpty()) search(artist, bare, lengthMs) else null
    }

    private fun search(artist: String, title: String, lengthMs: Long): Found? {
        val url = "$BASE/search?artist_name=${Http.enc(artist)}&track_name=${Http.enc(title)}"
        val list = http.get(url)?.let { Json.parse(it) as? List<*> } ?: return null
        return pick(list, lengthMs)
    }

    companion object {
        const val BASE = "https://lrclib.net/api"
        private const val SLACK_S = 3.0
        private val BRACKETS = Regex("\\s*[(\\[][^)\\]]*[)\\]]")

        internal fun bareTitle(t: String): String = t.replace(BRACKETS, "").trim()

        /** The first record with lyrics and a length close to the track's: synced ones before plain ones. */
        internal fun pick(records: List<Any?>, lengthMs: Long): Found? {
            val close = records.filter { r ->
                val d = r.num("duration")
                lengthMs <= 0 || d == null || abs(d - lengthMs / 1000.0) <= SLACK_S
            }.filter { !it.bool("instrumental") }
            close.firstNotNullOfOrNull { it.str("syncedLyrics") }?.let { return Found(it, true) }
            close.firstNotNullOfOrNull { it.str("plainLyrics") }?.let { return Found(it, false) }
            return null
        }
    }
}
