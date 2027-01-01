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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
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

/** The Search tab: the database's songs, albums and artists, and folder names, in every field or one; then a link to Settings. */
@Composable
fun SearchScreen(controller: MediaController?, nnav: NativeNav, browser: BrowserState, pickRoot: () -> Unit) {
    val ctx = LocalContext.current
    val lib = rememberLibrary()
    val rows = LocalSongRows.current
    val focus = remember { FocusRequester() }
    var results by remember { mutableStateOf<SearchResults?>(null) }
    val query = nnav.searchQuery
    val field = nnav.searchField
    LaunchedEffect(query, field, lib) {
        if (query.isBlank()) { results = null; return@LaunchedEffect }
        delay(150)
        results = withContext(Dispatchers.Default) { searchLibrary(lib, query, field) }
    }
    LaunchedEffect(Unit) { if (query.isEmpty()) runCatching { focus.requestFocus() } }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(end = 4.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        TextField(
            value = query,
            onValueChange = { nnav.searchQuery = it },
            placeholder = { Text(tr(R.string.native_search_music)) },
            leadingIcon = { Icon(NIcons.Search, null) },
            trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { nnav.searchQuery = "" }) { Icon(NIcons.Close, tr(R.string.native_close)) } },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
            modifier = Modifier.weight(1f).padding(start = 16.dp, end = 12.dp, top = 16.dp, bottom = 8.dp).focusRequester(focus),
        )
        SettingsAction(nnav)
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (f in SearchField.entries) FilterChip(selected = f == field, onClick = { nnav.searchField = f }, label = { Text(tr(f.label)) })
        }
        if (lib.tracks.isEmpty() && query.isEmpty()) { NoDatabase(pickRoot); return@Column }
        val r = results
        if (r == null) {
            EmptyState(NIcons.Search, tr(R.string.native_search_music), tr(R.string.native_search_hint))
            return@Column
        }
        // Rating and play count sorts follow changes made while the list is shown.
        val statsRev = llm.slop.folkbox.ui.db.TagDb.statsRevision
        val sorted = remember(r, field, nnav.searchSort, nnav.searchDescending, statsRev) {
            if (field == SearchField.Any) r.songs else sortSongs(r.songs, nnav.searchSort, nnav.searchDescending)
        }
        LazyColumn(Modifier.fillMaxSize()) {
            if (r.empty) item { Text(tr(R.string.native_no_results), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp)) }
            val any = field == SearchField.Any
            if (r.values.isNotEmpty()) {
                val kind = if (field == SearchField.Composer) TrackList.Composer else TrackList.Genre
                items(r.values, key = { "v:" + it.first }) { (v, n) ->
                    IconRow(if (kind == TrackList.Composer) NIcons.Note else NIcons.EqBars, v, llm.slop.folkbox.SlopText.plural(R.plurals.native_song_count, n),
                        onClick = { nnav.push(NPage.Tracks(kind, v)) }, onLongClick = { nnav.groupMenu = valueGroup(lib, kind, v) })
                }
            }
            if (r.artists.isNotEmpty()) {
                if (any) item { SectionTitle(tr(R.string.native_artists)) }
                items(if (any) r.artists.take(5) else r.artists, key = { "a:" + it.first }) { (name, n) ->
                    IconRow(NIcons.Person, name, llm.slop.folkbox.SlopText.plural(R.plurals.native_song_count, n), onClick = { nnav.push(NPage.Artist(name)) },
                        onLongClick = { nnav.groupMenu = artistGroup(lib, name) })
                }
            }
            if (r.albums.isNotEmpty() && !any) {
                items(r.albums, key = { "l:" + it.artist + "\u0000" + it.name }) { a ->
                    SongRow(a.name, a.artist, cover = { Cover(a.first, LocalSongRows.current.cover, 8.dp) }, onClick = { nnav.push(NPage.Album(a.artist, a.name)) },
                        onMore = { nnav.groupMenu = GroupRef.album(a) })
                }
            }
            if (r.albums.isNotEmpty() && any) {
                item { SectionTitle(tr(R.string.native_albums)) }
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(r.albums, key = { it.artist + "\u0000" + it.name }) { a -> AlbumTile(a, 130.dp, { nnav.groupMenu = GroupRef.album(a) }) { nnav.push(NPage.Album(a.artist, a.name)) } }
                    }
                }
            }
            if (r.songs.isNotEmpty()) {
                if (any) item { SectionTitle(tr(R.string.native_songs)) }
                else item { SortBar(nnav) }
                val songs = sorted
                items(songs, key = { "s:" + it.id }) { t ->
                    TrackRow(t, onClick = { t.toItem(ctx)?.let { play(ctx, nnav, controller, listOf(it)) } },
                        onMore = { t.toItem(ctx)?.let { nnav.trackMenu = TrackRef(it) } },
                        // The usual line, unless what matched isn't on it.
                        line = if (any && foundBy(t, query)?.second?.let { it !in songLine(t, rows.line) } == true) foundLine(t, query) else null)
                }
            }
            if (r.folders.isNotEmpty()) {
                if (any) item { SectionTitle(tr(R.string.native_folders)) }
                items(r.folders, key = { "f:" + it.first }) { (id, name) ->
                    IconRow(NIcons.Folder, name, onClick = {
                        val tree = MusicTree.root(ctx) ?: return@IconRow
                        if (browser.openDir(ctx, tree, id)) nnav.tab = Tab.Files
                    }, onLongClick = { nnav.groupMenu = GroupRef.folder(llm.slop.folkbox.ui.Doc(id, name, true)) })
                }
            }
            if (any) item {
                IconRow(NIcons.Gear, tr(R.string.native_search_settings_for, query.trim()), onClick = { nnav.openSettings("", query.trim()) })
            }
        }
    }
}

/** A one-field search's sort: the field, and which way. */
@Composable
private fun SortBar(nnav: NativeNav) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        androidx.compose.foundation.layout.Box {
            androidx.compose.material3.TextButton(onClick = { open = true }) {
                Icon(NIcons.Sort, null)
                androidx.compose.foundation.layout.Spacer(Modifier.padding(start = 8.dp))
                Text(tr(R.string.search_sort_label, tr(nnav.searchSort.label)))
            }
            androidx.compose.material3.DropdownMenu(open, { open = false }) {
                for (o in SearchSort.entries) androidx.compose.material3.DropdownMenuItem(text = { Text(tr(o.label)) },
                    onClick = { open = false; nnav.searchSort = o })
            }
        }
        androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
        androidx.compose.material3.TextButton(onClick = { nnav.searchDescending = !nnav.searchDescending }) {
            Text(tr(if (nnav.searchDescending) R.string.search_sort_down else R.string.search_sort_up))
        }
    }
}
