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

import llm.slop.folkbox.ui.FileView

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import llm.slop.folkbox.ui.db.TagDb
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.media3.session.MediaController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import llm.slop.folkbox.PlaylistFiles
import llm.slop.folkbox.R
import llm.slop.folkbox.Shortcuts
import llm.slop.folkbox.tr
import llm.slop.folkbox.ui.BrowserState
import llm.slop.folkbox.ui.Doc
import llm.slop.folkbox.ui.MusicTree
import llm.slop.folkbox.ui.Splash

/** The Files tab: the music folder, a folder at a time, with the path as a row of crumbs. */
@Composable
fun FilesScreen(controller: MediaController?, nnav: NativeNav, browser: BrowserState, pickRoot: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tree = browser.tree
    if (tree == null || browser.path.isEmpty()) {
        Column(Modifier.fillMaxSize()) {
            NTopBar(tr(R.string.native_tab_files)) { SettingsAction(nnav) }
            EmptyState(NIcons.Folder, tr(R.string.native_welcome), tr(R.string.native_welcome_body), tr(R.string.native_choose_folder), pickRoot)
        }
        return
    }
    val dir = browser.path.last()
    var entries by remember { mutableStateOf<List<Doc>?>(null) }
    val fv = remember { llm.slop.folkbox.SettingsStore.get(ctx) }
    var fvRev by remember { mutableStateOf(0) }
    androidx.compose.runtime.DisposableEffect(fv) {
        val l: () -> Unit = { fvRev++ }
        fv.addListener(l)
        onDispose { fv.removeListener(l) }
    }
    LaunchedEffect(dir.id, browser.reload, tree, fvRev) {
        entries = null
        // As Classic's browser: Show Files and Max Entries apply. Native lists only what it can
        // open (folders, tracks and playlists), whatever Show Files allows beyond them.
        val showFiles = fv.int("show files")
        val all = MusicTree.list(ctx, tree, dir.id, hidden = showFiles == 0)
            .filter { FileView.visible(it, showFiles) && (it.isDir || it.isTrack || it.isPlaylist) }
        val max = fv.int("max files in dir")
        if (all.size > max) Splash.show(ctx, fv.catalog.str("LANG_SHOWDIR_BUFFER_FULL"))
        entries = all.take(max)
        browser.remember(ctx)
    }
    // The folder's path from the music root, as the database's track paths are written.
    val folderPath = browser.path.drop(1).joinToString("") { "/" + it.name }
    // A state for each folder, so a folder opened from far down a list starts at its top.
    val list = rememberSaveable(dir.id, saver = LazyListState.Saver) { LazyListState() }
    LaunchedEffect(dir.id, entries) {
        val sel = browser.cursor[dir.id] ?: return@LaunchedEffect
        val i = entries?.indexOfFirst { it.id == sel } ?: -1
        // Coming back to the tab, the list is already where it was.
        if (i >= 0 && list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0) list.scrollToItem((i - 1).coerceAtLeast(0))
    }
    fun tracksHere() = entries.orEmpty().filter { it.isTrack }
    fun playFolder(shuffle: Boolean) = scope.launch {
        val items = MusicTree.fromFolder(MusicTree.walk(ctx, tree, dir).map { (f, d) -> MusicTree.item(tree, f, d) }, dir)
        play(ctx, nnav, controller, items, shuffle = shuffle)
    }

    Column(Modifier.fillMaxSize()) {
        NTopBar(dir.name, onBack = if (browser.path.size > 1) ({ browser.path.removeAt(browser.path.lastIndex) }) else null) {
            IconButton(onClick = {
                val path = PlaylistFiles.pathOf(dir.id).trimEnd('/') + "/"
                Shortcuts(ctx).add(Shortcuts.Shortcut(Shortcuts.Type.BROWSER, name = dir.name, data = path))
                Splash.show(ctx, tr(R.string.native_pinned_done))
            }) { Icon(NIcons.Pin, tr(R.string.native_pin)) }
            IconButton(onClick = pickRoot) { Icon(NIcons.Folder, tr(R.string.native_change_folder)) }
            if (browser.path.size == 1) SettingsAction(nnav)
        }
        if (browser.path.size > 1) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically) {
            browser.path.forEachIndexed { i, d ->
                if (i > 0) Icon(NIcons.Chevron, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(d.name, style = MaterialTheme.typography.labelLarge,
                    color = if (i == browser.path.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable(enabled = i < browser.path.lastIndex) {
                        while (browser.path.size > i + 1) browser.path.removeAt(browser.path.lastIndex)
                    }.padding(horizontal = 4.dp, vertical = 8.dp))
            }
        }
        val es = entries ?: return@Column
        if (es.isEmpty()) { EmptyState(NIcons.Folder, tr(R.string.native_empty_folder)); return@Column }
        LazyColumn(Modifier.fillMaxSize(), state = list) {
            item { PlayShuffle(onPlay = { playFolder(false) }, onShuffle = { playFolder(true) }) }
            itemsIndexed(es, key = { _, d -> d.id }) { _, d ->
                when {
                    d.isDir -> SongRow(d.name, "", cover = { FolderCover(d, folderPath + "/" + d.name) }, onClick = {
                        browser.cursor[dir.id] = d.id
                        browser.path += d
                    }, onMore = { nnav.groupMenu = GroupRef.folder(d) })
                    d.isPlaylist -> IconRow(NIcons.Playlist, FileView.displayName(d, fv), onClick = {
                        scope.launch { play(ctx, nnav, controller, PlaylistFiles.load(ctx, tree, d.id, d.name)) }
                    })
                    else -> {
                        val item = remember(d.id) { MusicTree.item(tree, d, dir) }
                        SongRow(
                            title = FileView.displayName(d, fv),
                            subtitle = "",
                            cover = { ItemCover(item, LocalSongRows.current.cover - 4.dp, 8.dp) },
                            onClick = {
                                browser.cursor[dir.id] = d.id
                                val tracks = tracksHere()
                                play(ctx, nnav, controller, MusicTree.fromFolder(tracks.map { MusicTree.item(tree, it, dir) }, dir), start = tracks.indexOfFirst { it.id == d.id }.coerceAtLeast(0))
                            },
                            onMore = { nnav.trackMenu = TrackRef(item) },
                            highlight = browser.cursor[dir.id] == d.id,
                            song = { item },
                        )
                    }
                }
            }
        }
    }
}

/** Which folder's art stands for a folder, once found: scrolling back to a line shows it at once. */
private val coverDirs = java.util.concurrent.ConcurrentHashMap<String, String>()

/** A folder's album art from a track in it (or below it) in the database; the folder icon without one. */
@Composable
private fun FolderCover(d: Doc, path: String) {
    val ctx = LocalContext.current
    val tracks = TagDb.tracks
    val art by androidx.compose.runtime.produceState(Thumbs.cached(coverDirs[d.id] ?: d.id), d.id, tracks) {
        if (value != null) return@produceState
        val track = withContext(Dispatchers.Default) { TagDb.coverTrack(d.id, path) } ?: return@produceState
        coverDirs[d.id] = track.dir
        value = Thumbs.cached(track.dir) ?: Thumbs.load(ctx, track.dir) { track.toItem(ctx) }
    }
    val a = art
    if (a != null) Box(Modifier.size(LocalSongRows.current.cover), contentAlignment = Alignment.Center) { CoverImage(a, LocalSongRows.current.cover - 4.dp, 8.dp) }
    else Box(Modifier.size(LocalSongRows.current.cover), contentAlignment = Alignment.Center) {
        Icon(NIcons.Folder, null, Modifier.size(26.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
