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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.media3.session.MediaController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import llm.slop.folkbox.R
import llm.slop.folkbox.tr
import llm.slop.folkbox.ui.BrowserState
import llm.slop.folkbox.ui.MusicTree
import llm.slop.folkbox.ui.db.Track

private class Results(
    val songs: List<Track>,
    val albums: List<Album>,
    val artists: List<Pair<String, Int>>,
    val folders: List<Pair<String, String>>,   // folder id to name
) {
    val empty get() = songs.isEmpty() && albums.isEmpty() && artists.isEmpty() && folders.isEmpty()
}

/** The Search tab: the database's songs, albums and artists, and folder names; then a link to Settings. */
@Composable
fun SearchScreen(controller: MediaController?, nnav: NativeNav, browser: BrowserState, pickRoot: () -> Unit) {
    val ctx = LocalContext.current
    val lib = rememberLibrary()
    val focus = remember { FocusRequester() }
    var results by remember { mutableStateOf<Results?>(null) }
    val query = nnav.searchQuery
    LaunchedEffect(query, lib) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) { results = null; return@LaunchedEffect }
        delay(150)
        results = withContext(Dispatchers.Default) {
            fun has(s: String) = s.lowercase().contains(q)
            Results(
                songs = lib.songs.filter { has(it.title.ifEmpty { it.name }) || has(it.artist) }.take(50),
                albums = lib.albums.filter { has(it.name) || has(it.artist) }.take(30),
                artists = lib.artists.filter { has(it.first) }.take(20),
                folders = lib.tracks.asSequence().filter { has(it.dirName) }.map { it.dir to it.dirName }.distinct().take(20).toList(),
            )
        }
    }
    LaunchedEffect(Unit) { if (query.isEmpty()) runCatching { focus.requestFocus() } }

    Column(Modifier.fillMaxSize()) {
        TextField(
            value = query,
            onValueChange = { nnav.searchQuery = it },
            placeholder = { Text(tr(R.string.native_search_music)) },
            leadingIcon = { Icon(NIcons.Search, null) },
            trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { nnav.searchQuery = "" }) { Icon(NIcons.Close, tr(R.string.native_close)) } },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
            modifier = Modifier.fillMaxWidth().padding(16.dp).focusRequester(focus),
        )
        if (lib.tracks.isEmpty() && query.isEmpty()) { NoDatabase(pickRoot); return@Column }
        val r = results
        if (r == null) {
            EmptyState(NIcons.Search, tr(R.string.native_search_music), tr(R.string.native_search_hint))
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize()) {
            if (r.empty) item { Text(tr(R.string.native_no_results), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp)) }
            if (r.artists.isNotEmpty()) {
                item { SectionTitle(tr(R.string.native_artists)) }
                items(r.artists.take(5), key = { "a:" + it.first }) { (name, n) ->
                    IconRow(NIcons.Person, name, llm.slop.folkbox.SlopText.plural(R.plurals.native_song_count, n), onClick = { nnav.push(NPage.Artist(name)) })
                }
            }
            if (r.albums.isNotEmpty()) {
                item { SectionTitle(tr(R.string.native_albums)) }
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(r.albums, key = { it.artist + "\u0000" + it.name }) { a -> AlbumTile(a, 130.dp) { nnav.push(NPage.Album(a.artist, a.name)) } }
                    }
                }
            }
            if (r.songs.isNotEmpty()) {
                item { SectionTitle(tr(R.string.native_songs)) }
                items(r.songs, key = { "s:" + it.id }) { t ->
                    TrackRow(t, onClick = { t.toItem(ctx)?.let { play(ctx, nnav, controller, listOf(it)) } },
                        onMore = { t.toItem(ctx)?.let { nnav.trackMenu = TrackRef(it) } })
                }
            }
            if (r.folders.isNotEmpty()) {
                item { SectionTitle(tr(R.string.native_folders)) }
                items(r.folders, key = { "f:" + it.first }) { (id, name) ->
                    IconRow(NIcons.Folder, name, onClick = {
                        val tree = MusicTree.root(ctx) ?: return@IconRow
                        if (browser.openDir(ctx, tree, id)) nnav.tab = Tab.Files
                    })
                }
            }
            item {
                IconRow(NIcons.Gear, tr(R.string.native_search_settings_for, query.trim()), onClick = { nnav.openSettings("", query.trim()) })
            }
        }
    }
}
