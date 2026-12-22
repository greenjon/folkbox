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
package llm.slop.folkbox.ui.nativeui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController
import kotlinx.coroutines.launch
import llm.slop.folkbox.PlaybackMemory
import llm.slop.folkbox.PlaylistFiles
import llm.slop.folkbox.R
import llm.slop.folkbox.Shortcuts
import llm.slop.folkbox.SlopPlayer
import llm.slop.folkbox.tr
import llm.slop.folkbox.ui.BrowserState
import llm.slop.folkbox.ui.Doc
import llm.slop.folkbox.ui.MusicTree
import llm.slop.folkbox.ui.PlaylistsView
import llm.slop.folkbox.ui.Queue
import llm.slop.folkbox.ui.Screen
import llm.slop.folkbox.ui.Splash
import llm.slop.folkbox.ui.db.Track

/**
 * A group of songs the group menu is about: an album, an artist, a folder, a genre, a composer or a
 * smart playlist. [load] gives its songs in playing order.
 */
class GroupRef(
    val title: String,
    val subtitle: String,
    /** A song whose cover heads the menu; [icon] without one. */
    val cover: Track?,
    val icon: ImageVector,
    val load: suspend (Context) -> List<MediaItem>,
    /** Go to Artist (for an album). */
    val artist: String? = null,
    /** Show in Folder: a song to show, when the whole group is in its folder. */
    val reveal: Track? = null,
    /** Pin: the folder to pin as a Browse shortcut. */
    val pinFolder: Doc? = null,
) {
    companion object {
        fun of(tracks: List<Track>, title: String, subtitle: String, icon: ImageVector, artist: String? = null): GroupRef {
            val oneDir = tracks.map { it.dir }.distinct().size == 1
            return GroupRef(title, subtitle, tracks.firstOrNull(), icon, { ctx -> tracks.toItems(ctx) }, artist,
                reveal = if (oneDir) tracks.first() else null,
                pinFolder = if (oneDir) tracks.first().let { Doc(it.dir, it.dirName, true) } else null)
        }

        fun album(a: Album) = of(a.tracks, a.name, a.artist, NIcons.Disc, artist = a.artist.ifEmpty { null })

        /** A folder and everything below it, as Files' Play button walks it. */
        fun folder(d: Doc, subtitle: String = "") = GroupRef(d.name, subtitle, null, NIcons.Folder, { ctx ->
            val tree = MusicTree.root(ctx)
            if (tree == null) emptyList() else MusicTree.walk(ctx, tree, d).map { (f, dir) -> MusicTree.item(tree, f, dir) }
        }, pinFolder = d)
    }
}

/** Rockbox's Insert Shuffled: each song at a random place after the current one. */
fun insertShuffled(c: MediaController, items: List<MediaItem>) {
    val p = SlopPlayer.current
    if (p == null || c.mediaItemCount == 0) Queue.insertLast(c, items.shuffled())
    else p.addToPlaylist(items, SlopPlayer.PLAYLIST_INSERT_SHUFFLED, false, false)
}

/** What you can do with a group of songs: from a long press or a menu button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupMenuSheet(ref: GroupRef, controller: MediaController?, nnav: NativeNav, browser: BrowserState) {
    val ctx = LocalContext.current
    // Outlives the sheet, which closes before a folder has been walked.
    val scope = LocalLifecycleOwner.current.lifecycleScope
    fun close() { nnav.groupMenu = null }
    fun with(added: Boolean = false, go: (List<MediaItem>) -> Unit) {
        close()
        scope.launch {
            val items = ref.load(ctx)
            if (items.isEmpty()) { Splash.show(ctx, tr(R.string.native_nothing_here)); return@launch }
            go(items)
            if (added) Splash.show(ctx, tr(R.string.native_added))
        }
    }

    ModalBottomSheet(onDismissRequest = { close() }) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (ref.cover != null) Cover(ref.cover, 56.dp, 8.dp)
            else Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                Icon(ref.icon, null, Modifier.size(30.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(ref.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (ref.subtitle.isNotEmpty()) Text(ref.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(4.dp))
        Column(Modifier.padding(bottom = 24.dp)) {
            SheetRow(NIcons.Play, tr(R.string.native_play)) { with { play(ctx, nnav, controller, it) } }
            SheetRow(NIcons.Shuffle, tr(R.string.native_shuffle)) { with { play(ctx, nnav, controller, it, shuffle = true) } }
            SheetRow(NIcons.PlayNext, tr(R.string.native_play_next)) { with(added = true) { items -> controller?.let { Queue.insertNext(it, items) } } }
            SheetRow(NIcons.AddQueue, tr(R.string.native_add_to_queue)) { with(added = true) { items -> controller?.let { Queue.insertLast(it, items) } } }
            SheetRow(NIcons.Shuffle, tr(R.string.native_insert_shuffled)) { with(added = true) { items -> controller?.let { insertShuffled(it, items) } } }
            SheetRow(NIcons.Playlist, tr(R.string.native_add_to_playlist)) {
                with { items ->
                    PlaylistsView.addPaths = items.mapNotNull { it.requestMetadata.mediaUri }.map { PlaybackMemory.pathOf(it) }
                    PlaylistsView.addTitle = ref.title
                    nnav.classic = ClassicRequest(Screen.AddToPlaylist)
                }
            }
            ref.artist?.let { a ->
                SheetRow(NIcons.Person, tr(R.string.native_go_to_artist)) { close(); nnav.open(Tab.Library, NPage.Artist(a)) }
            }
            val tree = MusicTree.root(ctx)
            ref.reveal?.let { t ->
                if (tree != null) SheetRow(NIcons.Folder, tr(R.string.native_show_in_folder)) {
                    close()
                    if (browser.reveal(ctx, tree, t.id)) {
                        nnav.nowPlaying = false; nnav.queue = false; nnav.settings = null; nnav.tab = Tab.Files
                    }
                }
            }
            ref.pinFolder?.let { d ->
                SheetRow(NIcons.Pin, tr(R.string.native_pin)) {
                    val path = PlaylistFiles.pathOf(d.id).trimEnd('/') + "/"
                    Shortcuts(ctx).add(Shortcuts.Shortcut(Shortcuts.Type.BROWSER, name = d.name, data = path))
                    Splash.show(ctx, tr(R.string.native_pinned_done)); close()
                }
            }
        }
    }
}
