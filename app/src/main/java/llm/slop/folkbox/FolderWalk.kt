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

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import llm.slop.folkbox.plugins.RandomFolderAdvance
import llm.slop.folkbox.ui.Doc
import llm.slop.folkbox.ui.MusicTree

/**
 * Rockbox "Auto-Change Directory" (apps/playlist.c get_next_dir()): find the
 * next folder, in file browser order, that has music in it -- or the previous
 * one, or a random one from the Random Folder Advance list -- and its tracks.
 *
 * The walk is limited to the chosen music folder (Android only grants that
 * tree), which is what Rockbox's "Constrain Auto-Change" does with the start
 * directory; see docs/DIFFERENCES.md.
 */
object FolderWalk {
    /** The folder a playlist started from: its music tree's Uri and its document ID. */
    data class Start(val tree: String, val dir: String)

    /** [inPlaylist]: the tracks (document IDs) of the playlist that is ending. Random ignores it. */
    suspend fun find(
        ctx: Context, tree: Uri, currentDir: String, direction: Int, random: Boolean, inPlaylist: Set<String>,
    ): Pair<Doc, List<MediaItem>>? {
        val rootId = MusicTree.rootId(tree)
        val root = Doc(rootId, "/", true)
        // Listing a folder is the slow part: each is listed once, and only when the search gets to it.
        val listed = HashMap<String, List<Doc>>()
        suspend fun list(id: String) = listed[id] ?: MusicTree.list(ctx, tree, id).also { listed[id] = it }
        suspend fun tracks(id: String) = list(id).filter { it.isTrack }

        // Rockbox: "Random" picks from folder_advance_list.dat (the Random
        // Folder Advance plugin's list); without one, or if nothing in it has
        // music, it goes on to the next folder as usual.
        val randomPick = if (random) {
            RandomFolderAdvance.pick(ctx, tree, PlaylistFiles.pathOf(rootId)) { id -> tracks(id).isNotEmpty() }
                ?.let { path -> PlaylistFiles.docIdOf(tree, path).let { if (it == rootId) root else Doc(it, path.substringAfterLast('/'), true) } }
        } else null
        val pick = randomPick ?: next(root, currentDir, direction, id = { it.id },
            folders = { d -> list(d.id).filter { it.isDir } },
            // Folkbox: a folder that was queued whole has been heard, so the search passes over it.
            wanted = { d -> tracks(d.id).any { it.id !in inPlaylist } }) ?: return null
        return pick to tracks(pick.id).map { MusicTree.item(tree, it, pick) }
    }

    /**
     * The first folder after [current] that is [wanted], or null. The order is every folder under [root],
     * depth first as the browser lists them, wrapping at the end; backwards ([direction] < 0) each folder's
     * subfolders are taken in reverse, as Rockbox get_next_dir(-1) reverses the sort order and searches
     * forwards. [folders] is asked only for the folders the search gets to: listing a library of 3000 took
     * 12 s on the emulator.
     */
    suspend fun <D> next(
        root: D, current: String, direction: Int, id: (D) -> String,
        folders: suspend (D) -> List<D>, wanted: suspend (D) -> Boolean,
    ): D? {
        suspend fun children(d: D) = folders(d).let { if (direction < 0) it.asReversed() else it }
        suspend fun firstIn(d: D): D? {
            if (wanted(d)) return d
            for (c in children(d)) firstIn(c)?.let { return it }
            return null
        }
        // From the root down to the current folder.
        val chain = chainTo(root, current, id, ::children) ?: return null
        // Below it, then what follows it, then what follows each folder it's in.
        for (c in children(chain.last())) firstIn(c)?.let { return it }
        for (level in chain.lastIndex downTo 1) {
            val at = id(chain[level])
            for (c in children(chain[level - 1]).dropWhile { id(it) != at }.drop(1)) firstIn(c)?.let { return it }
        }
        // Round to the start: the folders it's in and what comes before it.
        for (level in 1..chain.lastIndex) {
            if (wanted(chain[level - 1])) return chain[level - 1]
            val at = id(chain[level])
            for (c in children(chain[level - 1]).takeWhile { id(it) != at }) firstIn(c)?.let { return it }
        }
        return null
    }

    /** The folders from [root] to [current], both included, or null if it isn't there. */
    private suspend fun <D> chainTo(root: D, current: String, id: (D) -> String, children: suspend (D) -> List<D>): List<D>? {
        val rootId = id(root)
        if (current == rootId) return listOf(root)
        // Android's own storage: the ID is the path ("primary:Music/Artist/Album"), so go straight down it.
        val base = if (rootId.endsWith(":")) rootId else "$rootId/"
        if (current.startsWith(base)) {
            val chain = mutableListOf(root)
            var at = base.length
            while (at < current.length) {
                val end = current.indexOf('/', at).let { if (it < 0) current.length else it }
                chain += children(chain.last()).firstOrNull { id(it) == current.substring(0, end) } ?: return null
                at = end + 1
            }
            return chain
        }
        // Another provider's IDs say nothing about where the folder is: look for it.
        suspend fun look(d: D): List<D>? {
            if (id(d) == current) return listOf(d)
            for (c in children(d)) look(c)?.let { return listOf(d) + it }
            return null
        }
        return look(root)
    }
}
