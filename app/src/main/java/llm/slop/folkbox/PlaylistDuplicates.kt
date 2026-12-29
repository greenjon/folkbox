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

import java.text.Normalizer
import java.util.Locale

/**
 * Which songs being added to a saved playlist are duplicates (docs/playlist-duplicates-plan.md).
 * A duplicate is the same file, by path. Rockbox doesn't check at all.
 */
object PlaylistDuplicates {
    // Values of FolkboxSettings.PLAYLIST_DUPLICATES.
    const val ASK = 0
    const val ADD = 1
    const val SKIP = 2

    /**
     * [fresh] are the songs to add when duplicates are left out, in order. [existing] songs were in
     * the playlist already; [repeats] are only repeated among the songs being added.
     */
    class Check(val fresh: List<String>, val existing: Int, val repeats: Int) {
        val duplicates get() = existing + repeats
    }

    /** Android's shared storage ignores case, and accents can be stored in two ways. */
    private fun fold(s: String) = Normalizer.normalize(s, Normalizer.Form.NFC).lowercase(Locale.ROOT)

    private fun key(path: String) = fold(PlaylistFiles.normalize(path))

    fun same(a: String, b: String) = key(a) == key(b)

    /**
     * Does the playlist file [bytes], called [name] and at [plPath], have the song [path]? The same
     * answer as [check], but quick enough for a whole folder of long playlists: only lines ending in
     * the song's file name are worked out.
     */
    fun has(bytes: ByteArray, name: String, plPath: String, path: String): Boolean {
        val k = key(path)
        val file = k.substringAfterLast('/')
        val text = fold(PlaylistFiles.decode(bytes, name))
        if (file !in text) return false
        val plDir = fold(plPath.substringBeforeLast('/', ""))
        return text.split('\n', '\r').any { it.trimEnd(' ', '\t').endsWith(file) && PlaylistFiles.resolve(it, plDir) == k }
    }

    /** [items] with only the first of each song, in the same order. [path] gives an item's path. */
    fun <T> withoutRepeats(items: List<T>, path: (T) -> String): List<T> = items.distinctBy { key(path(it)) }

    fun check(playlist: List<String>, adding: List<String>): Check {
        val old = playlist.mapTo(HashSet()) { key(it) }
        val seen = HashSet<String>()
        val fresh = ArrayList<String>()
        var existing = 0
        var repeats = 0
        for (p in adding) {
            val k = key(p)
            if (k in old) existing++
            else if (!seen.add(k)) repeats++
            else fresh.add(p)
        }
        return Check(fresh, existing, repeats)
    }
}
