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

import java.net.URLDecoder
import java.net.URLEncoder

/**
 * The IDs of what a car or another media browser can open ([MediaTree]). A folder's ID is its parts
 * joined with "/", each URL-encoded ("album/Artist/Name"). Lists too long for one page get a marker at the
 * end: "~l" and a letter, "~p" and a page number. A song's ID is "play", its list's ID, its place in the
 * list and a hash of its file, so the whole list can be queued from it. Nothing here needs Android.
 */
internal object BrowseId {
    /** Most rows in one list: Media3 cuts off what doesn't fit in 256 KB, without a word. */
    const val MAX_ROWS = 100
    private const val PLAY = "play"
    private const val LETTER = "~l"
    private const val PAGE = "~p"

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("~", "%7E")
    private fun dec(s: String): String = URLDecoder.decode(s, "UTF-8")

    fun of(vararg parts: String) = parts.joinToString("/") { enc(it) }

    /** A folder's ID taken apart; [base] is the ID without the markers. */
    class Parsed(val base: String, val letter: String?, val page: Int?) {
        val parts: List<String> get() = base.split('/').map(::dec)
    }

    fun parse(id: String): Parsed {
        val raw = id.split('/')
        val at = raw.indexOfFirst { it == LETTER || it == PAGE }.let { if (it < 0) raw.size else it }
        var letter: String? = null
        var page: Int? = null
        for (i in at until raw.size - 1 step 2) when (raw[i]) {
            LETTER -> letter = dec(raw[i + 1])
            PAGE -> page = raw[i + 1].toIntOrNull()
        }
        return Parsed(raw.take(at).joinToString("/"), letter, page)
    }

    fun letter(base: String, letter: String) = "$base/$LETTER/${enc(letter)}"
    fun page(id: String, n: Int) = "$id/$PAGE/$n"

    private fun hash(docId: String) = Integer.toHexString(docId.hashCode())

    fun song(base: String, index: Int, docId: String) = "$PLAY/${enc(base)}/$index/${hash(docId)}"
    fun isSong(id: String) = id.startsWith("$PLAY/")

    /** The list a song's ID is from, or null if it isn't one. */
    fun listOf(songId: String): String? = songId.split('/').takeIf { it.size == 4 && it[0] == PLAY }?.let { dec(it[1]) }

    /** Where the song is in its list's files now: at its old place, or wherever it has moved to; -1 if it's gone. */
    fun find(songId: String, docIds: List<String>): Int {
        val p = songId.split('/')
        if (p.size != 4) return -1
        val i = p[2].toIntOrNull() ?: return -1
        if (docIds.getOrNull(i)?.let(::hash) == p[3]) return i
        return docIds.indexOfFirst { hash(it) == p[3] }
    }

    /** The letter a name is listed under. */
    fun letterOf(key: String): String = key.firstOrNull()?.takeIf { it.isLetter() }?.uppercase() ?: "#"

    /** The letters to split [keys] by, in order; null if that doesn't help (one letter, or too many). */
    fun letters(keys: List<String>): List<String>? = keys.map(::letterOf).distinct().takeIf { it.size in 2..MAX_ROWS }

    /** The pages of [total] rows, as first and last row counted from 1. */
    fun pages(total: Int): List<Pair<Int, Int>> = (0 until total step MAX_ROWS).map { it + 1 to minOf(it + MAX_ROWS, total) }

    /** What a browser that asks for pages gets of [list]; the numbers can be anything up to Int.MAX_VALUE. */
    fun <T> slice(list: List<T>, page: Int, pageSize: Int): List<T> {
        if (pageSize <= 0 || page < 0) return list
        val from = page.toLong() * pageSize
        return if (from >= list.size) emptyList() else list.subList(from.toInt(), minOf(from + pageSize, list.size.toLong()).toInt())
    }
}
