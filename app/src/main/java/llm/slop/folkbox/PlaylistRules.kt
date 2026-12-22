/*
 * Folkbox - https://github.com/greenjon/folkbox
 * Copyright (C) 2026 greenjon and the Folkbox contributors
 *
 * Derived from Rockbox (https://www.rockbox.org/):
 *   apps/playlist.c - Copyright (C) 2002 by wavey@wavey.org
 * and the other Rockbox contributors (third_party/rockbox/docs/CREDITS).
 *
 * This program is free software; you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by the Free
 * Software Foundation; either version 2 of the License, or (at your option)
 * any later version.
 *
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package llm.slop.folkbox

import kotlin.random.Random

/**
 * The playlist's index and order rules, apart from Android: which track follows
 * or precedes another for each Repeat mode, where inserted tracks go, how the
 * queue is shuffled. [SlopPlayer] calls these, and the unit tests call them
 * directly. The Rockbox source for each rule is named at the function.
 */
object PlaylistRules {
    /** Rockbox "repeat" values (settings.h REPEAT_*). */
    const val REPEAT_OFF = 0
    const val REPEAT_ALL = 1
    const val REPEAT_ONE = 2
    const val REPEAT_SHUFFLE = 3
    const val REPEAT_AB = 4

    /** Rockbox playlist.h insert positions. */
    const val PLAYLIST_PREPEND = -1
    const val PLAYLIST_INSERT = -2
    const val PLAYLIST_INSERT_LAST = -3
    const val PLAYLIST_INSERT_FIRST = -4
    const val PLAYLIST_INSERT_SHUFFLED = -5
    const val PLAYLIST_INSERT_LAST_SHUFFLED = -7

    /**
     * Rockbox get_next_index() for a track that ended by itself (or failed):
     * Repeat One and A-B stay on the track, Repeat All wraps, Off and Shuffle
     * stop (Shuffle reshuffles at the end, in the caller). A failed track never
     * repeats itself: Rockbox marks it skipped and moves on.
     * [playableFrom] is the first entry at or after an index the rating filter
     * lets through.
     */
    fun following(repeat: Int, from: Int, size: Int, failed: Boolean, playableFrom: (Int) -> Int?): Int? {
        if (size == 0 || from < 0) return null
        val mode = if (failed && (repeat == REPEAT_ONE || repeat == REPEAT_AB)) REPEAT_ALL else repeat
        return when (mode) {
            REPEAT_ONE, REPEAT_AB -> from
            else -> playableFrom(from + 1) ?: if (mode == REPEAT_ALL) playableFrom(0) else null
        }
    }

    /** Rockbox get_next_index(): Repeat Shuffle with one track left acts as Repeat All. */
    private fun manualMode(repeat: Int, size: Int): Int {
        // playlist_next() turns a manual skip under Repeat One into Repeat All.
        if (repeat == REPEAT_ONE) return REPEAT_ALL
        if (repeat == REPEAT_SHUFFLE && size <= 1) return REPEAT_ALL
        return repeat
    }

    /** What Next does when the playlist has no further playable track. */
    enum class AtEnd { WRAP_TO_FIRST, RESHUFFLE, NONE }

    /**
     * Rockbox playlist_check(1) / playlist_next() for a manual Next past the
     * last track: Repeat All and Repeat One go to the first track, Repeat
     * Shuffle reshuffles, Off (and A-B, which the caller handles first) stop.
     */
    fun nextAtEnd(repeat: Int, size: Int): AtEnd = when (manualMode(repeat, size)) {
        REPEAT_ALL -> AtEnd.WRAP_TO_FIRST
        REPEAT_SHUFFLE -> AtEnd.RESHUFFLE
        else -> AtEnd.NONE
    }

    /**
     * Rockbox playlist_check(-1): the track a manual Previous goes to from
     * [index]. Repeat All and Repeat One wrap to the last track. Repeat Shuffle
     * treats a backward step like Off (playlist_check() only retries with
     * Repeat All for steps >= 0), so it stops at the first track.
     */
    fun previous(repeat: Int, index: Int, size: Int, playableBefore: (Int) -> Int?): Int? =
        playableBefore(index - 1)
            ?: if (manualMode(repeat, size) == REPEAT_ALL) playableBefore(size - 1) else null

    /** A playlist entry's flags, which the insert rules read and write. */
    interface Slot {
        /** Rockbox PLAYLIST_QUEUED: played once, then taken out. */
        var queued: Boolean
        /** Added by an insert (Rockbox PLAYLIST_INSERT_TYPE_INSERT). */
        var inserted: Boolean
    }

    /** Rockbox's playlist insert state: current index, last_insert_pos, first_shuffled_start. */
    class Cursor(var index: Int = 0, var lastInsertPos: Int = -1, var lastShuffledStart: Int = 0)

    /**
     * Rockbox add_track_to_playlist_unlocked() for one track: where it goes,
     * and the cursor's lastInsertPos updated.
     */
    fun <E : Slot> insertPosition(position: Int, entries: List<E>, c: Cursor, rnd: Random): Int {
        val n = entries.size
        return when (position) {
            PLAYLIST_PREPEND -> 0
            PLAYLIST_INSERT -> {
                val p = if (c.lastInsertPos in 0 until n && entries[c.lastInsertPos].inserted) c.lastInsertPos + 1
                    else if (n > 0) c.index + 1 else 0
                c.lastInsertPos = p
                p
            }
            PLAYLIST_INSERT_FIRST -> (if (n > 0) c.index + 1 else 0).also { c.lastInsertPos = it }
            PLAYLIST_INSERT_LAST -> n.also { c.lastInsertPos = it }
            PLAYLIST_INSERT_SHUFFLED -> if (n > 0) c.index + 1 + rnd.nextInt(n - c.index) else 0
            PLAYLIST_INSERT_LAST_SHUFFLED -> c.lastShuffledStart + rnd.nextInt(n - c.lastShuffledStart + 1)
            else -> n
        }
    }

    /**
     * Rockbox add_to_playlist(): put [items] into [entries] (and [original], the
     * unshuffled order). Every added track is flagged inserted, as Rockbox does,
     * so "Play Next" keeps a folder in order; [queue] flags them queued.
     * [newPlaylist] means [entries] was just emptied (the current index doesn't move).
     */
    fun <E : Slot> insertAll(
        entries: MutableList<E>, original: MutableList<E>, items: List<E>,
        position: Int, queue: Boolean, newPlaylist: Boolean, c: Cursor, rnd: Random,
    ) {
        if (position == PLAYLIST_INSERT_LAST_SHUFFLED) c.lastShuffledStart = entries.size
        var pos = position
        for (e in items) {
            e.queued = queue
            e.inserted = true
            val at = insertPosition(pos, entries, c, rnd).coerceIn(0, entries.size)
            entries.add(at, e)
            original += e
            if (!newPlaylist && entries.size > 1 && at <= c.index) c.index++
            if (c.lastInsertPos >= 0 && at < c.lastInsertPos) c.lastInsertPos++
            // Rockbox keeps a directory in order: after the first track "Play Next" adds after it.
            if (pos == PLAYLIST_INSERT_FIRST) pos = PLAYLIST_INSERT
        }
    }

    /**
     * Rockbox randomise_playlist_unlocked(): a random order of [entries], with
     * [current] first if [keepCurrentFirst]. The caller resets lastInsertPos
     * (Rockbox playlist.c:1585). Folkbox: [by] mixes whole albums or artists instead
     * ([ShuffleBy]), and [current] is then somewhere in the first one.
     */
    fun <E : Any> shuffledOrder(entries: List<E>, current: E?, keepCurrentFirst: Boolean, rnd: Random,
        by: Int = ShuffleBy.SONGS, key: (E) -> ShuffleBy.Key = { ShuffleBy.Key("", "") }): List<E> =
        ShuffleBy.order(by, entries, current.takeIf { keepCurrentFirst }, rnd, key)

    /**
     * The playlist a bookmark loads: [natural] order, the bookmark's track at
     * [at], and Shuffle as the bookmark had it (the bookmarked track leads the
     * shuffled list). Returns the order to play and the index of the track.
     * The bookmarked track is decided here, before any setting is written.
     */
    fun <E : Any> bookmarkLayout(natural: List<E>, at: Int, shuffle: Boolean, rnd: Random,
        by: Int = ShuffleBy.SONGS, key: (E) -> ShuffleBy.Key = { ShuffleBy.Key("", "") }): Pair<List<E>, Int> {
        val cur = natural[at.coerceIn(0, natural.size - 1)]
        val order = if (shuffle && natural.size > 1) shuffledOrder(natural, cur, true, rnd, by, key) else natural
        return order to order.indexOfFirst { it === cur }
    }
}
