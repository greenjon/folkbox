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

import androidx.media3.common.MediaItem
import llm.slop.folkbox.ui.MusicTree
import llm.slop.folkbox.ui.db.TagDb
import kotlin.random.Random

/**
 * What Shuffle mixes (the setting [FolkboxSettings.SHUFFLE_BY]; Rockbox only mixes songs): songs,
 * whole albums, whole artists, or songs with the same artist kept apart.
 */
object ShuffleBy {
    /** The setting's values, in its order. */
    const val SONGS = 0
    const val ALBUMS = 1
    const val ARTISTS = 2
    const val SPREAD = 3

    /** What a song is grouped and ordered by. [artist] and [album] are only compared, never shown. */
    data class Key(val artist: String, val album: String, val year: Int = 0, val disc: Int = 0, val track: Int = 0, val name: String = "")

    /**
     * A song's key, from the database. One that isn't in it, or lacks a tag, counts by its folder.
     * An album with no album artist does too, or a compilation would be as many albums as artists.
     */
    fun keyOf(item: MediaItem): Key {
        val t = TagDb.track(item.mediaId)
        val dir = "\u0000" + (t?.dir ?: item.requestMetadata.extras?.getString(MusicTree.EXTRA_DIR) ?: "")
        val name = item.mediaId.substringAfterLast('/').lowercase()
        if (t == null) return Key(dir, dir, name = name)
        val artist = t.albumArtist.ifEmpty { t.artist }.lowercase().ifEmpty { dir }
        val album = if (t.album.isEmpty()) dir else t.album.lowercase() + "\u0000" + t.albumArtist.lowercase().ifEmpty { dir }
        return Key(artist, album, t.year, t.discNum, t.trackNum, name)
    }

    private val albumOrder = compareBy<Key>({ it.disc }, { it.track }, { it.name })
    private val artistOrder = compareBy<Key>({ it.year }, { it.album }).then(albumOrder)

    /**
     * [entries] shuffled by [kind]. With [first] (the playing or chosen song), Songs and Spread put
     * it at the start; Albums and Artists put its whole album or artist there, in order, so [first]
     * can be further in: look it up. Every entry comes back once, and equal ones are told apart.
     */
    fun <E : Any> order(kind: Int, entries: List<E>, first: E?, rnd: Random, key: (E) -> Key): List<E> = when (kind) {
        ALBUMS -> groups(entries, first, rnd, key, { it.album }, albumOrder)
        ARTISTS -> groups(entries, first, rnd, key, { it.artist }, artistOrder)
        SPREAD -> spread(entries, first, rnd) { key(it).artist }
        else -> {
            val rest = entries.filter { it !== first }.shuffled(rnd)
            if (first != null) listOf(first) + rest else rest
        }
    }

    private fun <E : Any> groups(entries: List<E>, first: E?, rnd: Random, key: (E) -> Key, by: (Key) -> String, order: Comparator<Key>): List<E> {
        val groups = entries.map { it to key(it) }.groupBy { by(it.second) }
        val lead = first?.let { by(key(it)) }
        val names = groups.keys.filter { it != lead }.shuffled(rnd)
        return (listOfNotNull(lead) + names).flatMap { n ->
            groups[n].orEmpty().sortedWith { a, b -> order.compare(a.second, b.second) }.map { it.first }
        }
    }

    /**
     * Random songs, never two in a row by one artist unless there's no way round it. Each step draws
     * from the songs left, except that an artist with half of them or more has to be used now.
     */
    private fun <E : Any> spread(entries: List<E>, first: E?, rnd: Random, artist: (E) -> String): List<E> {
        val queues = entries.filter { it !== first }.shuffled(rnd).groupByTo(LinkedHashMap(), artist)
        val names = queues.keys.toList()
        val left = IntArray(names.size) { queues.getValue(names[it]).size }
        // One ticket (the artist's number) for each song left, and how many artists have n songs left.
        val tickets = names.indices.flatMap { i -> List(left[i]) { i } }.toIntArray()
        var n = tickets.size
        val withCount = IntArray((left.maxOrNull() ?: 0) + 1).also { c -> left.forEach { c[it]++ } }
        var most = withCount.size - 1
        val out = ArrayList<E>(entries.size)
        var last = first?.let { names.indexOf(artist(it)) } ?: -1
        if (first != null) out += first
        while (n > 0) {
            while (most > 0 && withCount[most] == 0) most--
            // Only one artist can have more than half; two can have exactly half each, and either will do.
            val must = if (most * 2 > n) left.indexOfFirst { it == most }.takeIf { it != last } else null
            var t = rnd.nextInt(n)
            if (must != null) while (tickets[t] != must) t = rnd.nextInt(n)
            else if (last < 0 || left[last] < n) while (tickets[t] == last) t = rnd.nextInt(n)
            val a = tickets[t]
            tickets[t] = tickets[--n]
            withCount[left[a]]--; left[a]--; withCount[left[a]]++
            out += queues.getValue(names[a])[left[a]]
            last = a
        }
        return out
    }
}
