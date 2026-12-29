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
        // Every folder, depth first in browser order, with its own tracks.
        val folders = mutableListOf<Pair<Doc, List<Doc>>>()
        // Previous: Rockbox get_next_dir(-1) reverses the sort order and searches
        // forwards, so the walk lists the children backwards.
        suspend fun walk(dir: Doc) {
            val children = MusicTree.list(ctx, tree, dir.id)
            folders += dir to children.filter { it.isTrack }
            for (c in orderChildren(children, direction)) if (c.isDir) walk(c)
        }
        walk(Doc(MusicTree.rootId(tree), "/", true))

        val withMusic = folders.filter { it.second.isNotEmpty() }
        if (withMusic.isEmpty()) return null
        // Rockbox: "Random" picks from folder_advance_list.dat (the Random
        // Folder Advance plugin's list); without one, or if nothing in it has
        // music, it goes on to the next folder as usual.
        val randomPick = if (random) {
            val root = MusicTree.rootId(tree)
            llm.slop.folkbox.plugins.RandomFolderAdvance.pick(ctx, tree,
                llm.slop.folkbox.PlaylistFiles.pathOf(root)) { id -> folders.any { it.first.id == id && it.second.isNotEmpty() } }
                ?.let { path -> folders.firstOrNull { it.first.id == llm.slop.folkbox.PlaylistFiles.docIdOf(tree, path) } }
        } else null
        val pick: Pair<Doc, List<Doc>> = if (randomPick != null) randomPick else {
            val at = folders.indexOfFirst { it.first.id == currentDir }
            if (at < 0) return null
            // Search onwards (wrapping) for a folder that has tracks the playlist didn't.
            val n = folders.size
            nextWithMusic(at, n) { i -> hasMore(folders[i].second.map { it.id }, inPlaylist) }?.let { folders[it] } ?: return null
        }
        val (dir, files) = pick
        return dir to files.map { MusicTree.item(tree, it, dir) }
    }

    /** Children in the order the walk visits them: backwards for Previous. */
    fun <T> orderChildren(children: List<T>, direction: Int): List<T> =
        if (direction < 0) children.asReversed() else children

    /** Folkbox: a folder that was queued whole has been heard, so the walk passes over it. */
    fun hasMore(tracks: List<String>, inPlaylist: Set<String>): Boolean = tracks.any { it !in inPlaylist }

    /** The first folder after [at] in the (wrapping) walk order that has music. */
    fun nextWithMusic(at: Int, n: Int, hasMusic: (Int) -> Boolean): Int? =
        (1 until n).map { (at + it) % n }.firstOrNull(hasMusic)
}
