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

import androidx.compose.foundation.layout.Box
import android.os.Bundle
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import llm.slop.folkbox.Bookmarks
import llm.slop.folkbox.FileOps
import llm.slop.folkbox.PlaybackService
import llm.slop.folkbox.PlaylistFiles
import llm.slop.folkbox.PowerMgmt
import llm.slop.folkbox.R
import llm.slop.folkbox.SettingsStore
import llm.slop.folkbox.Shortcuts
import llm.slop.folkbox.tr
import llm.slop.folkbox.ui.BrowserState
import llm.slop.folkbox.ui.Doc
import llm.slop.folkbox.ui.MusicTree
import llm.slop.folkbox.ui.Screen
import llm.slop.folkbox.ui.Splash
import llm.slop.folkbox.ui.db.TagDb

/** Home's two small files as last read, so coming back to Home doesn't flash without them. */
private object HomeFiles {
    var bookmarks by mutableStateOf<List<Bookmarks.Bookmark>>(emptyList())
    var pins by mutableStateOf<List<Shortcuts.Shortcut>>(emptyList())
}

/** Home: where you left off, what you played and added lately, your pins, and the plugins. */
@Composable
fun HomeScreen(controller: MediaController?, nnav: NativeNav, browser: BrowserState, pickRoot: () -> Unit, ps: PlayState) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val lib = rememberLibrary()
    var card by remember { mutableStateOf(NativeUi.homeCard(ctx)) }
    var pinsRev by remember { mutableIntStateOf(0) }
    LaunchedEffect(ps.item?.mediaId) {
        HomeFiles.bookmarks = withContext(Dispatchers.IO) { runCatching { Bookmarks(ctx).recent() }.getOrDefault(emptyList()).take(8) }
    }
    LaunchedEffect(pinsRev, nnav.classic) {
        HomeFiles.pins = withContext(Dispatchers.IO) { Shortcuts(ctx).load().filter { it.type != Shortcuts.Type.SEPARATOR } }
    }
    val bookmarks = HomeFiles.bookmarks
    val pins = HomeFiles.pins
    @Suppress("UNUSED_VARIABLE") val statsRev = TagDb.statsRevision
    val recentPlayed = remember(lib, statsRev) {
        lib.tracks(TrackList.RecentlyPlayed, "").mapNotNull { t -> lib.album(t.albumArtist.ifEmpty { t.artist }, t.album) }.distinct().take(12)
    }
    val recentAdded = remember(lib) {
        lib.tracks(TrackList.RecentlyAdded, "").mapNotNull { t -> lib.album(t.albumArtist.ifEmpty { t.artist }, t.album) }.distinct().take(12)
    }

    fun runPin(sc: Shortcuts.Shortcut) {
        val tree = MusicTree.root(ctx)
        fun docFor(path: String): Doc? {
            tree ?: return null
            val id = PlaylistFiles.docIdOf(tree, path.trimEnd('/'))
            val info = FileOps.info(ctx, tree, id) ?: return null
            return Doc(id, info.name, info.isDir)
        }
        val store = SettingsStore.get(ctx)
        when (sc.type) {
            Shortcuts.Type.BROWSER -> {
                val d = docFor(sc.data)
                if (d == null || tree == null) Splash.show(ctx, store.catalog.str("LANG_NO_FILES"))
                else if (if (d.isDir) browser.openDir(ctx, tree, d.id) else browser.reveal(ctx, tree, d.id)) nnav.tab = Tab.Files
            }
            Shortcuts.Type.FILE -> scope.launch {
                val d = docFor(sc.data)
                if (d == null || tree == null) { Splash.show(ctx, store.catalog.str("LANG_NO_FILES")); return@launch }
                when {
                    d.isPlaylist -> play(ctx, nnav, controller, PlaylistFiles.load(ctx, tree, d.id, d.name))
                    d.isDir -> if (browser.openDir(ctx, tree, d.id)) nnav.tab = Tab.Files
                    else -> {
                        val dir = Doc(d.id.substringBeforeLast('/'), "", true)
                        val files = MusicTree.list(ctx, tree, dir.id).filter { it.isTrack }
                        play(ctx, nnav, controller, MusicTree.fromFolder(files.map { MusicTree.item(tree, it, dir) }, dir), start = files.indexOfFirst { it.id == d.id }.coerceAtLeast(0))
                    }
                }
            }
            Shortcuts.Type.SETTING -> {
                val s = store.catalog.byCfg[sc.data]
                nnav.openSettings("", s?.title ?: sc.name)
            }
            Shortcuts.Type.SETTING_APPLY -> store.loadCfg("${sc.data}: ${sc.value}")
            Shortcuts.Type.TIME -> when {
                sc.sleepTimeout == null -> llm.slop.folkbox.Talk.timeDate(ctx)
                sc.sleepTimeout < 0 -> PowerMgmt.toggleSleepTimer()
                else -> PowerMgmt.setSleepTimer(sc.sleepTimeout)
            }
            else -> nnav.classic = ClassicRequest(Screen.Shortcuts)
        }
    }

    val settings = remember { SettingsStore.get(ctx) }
    val settingsRev = rememberSettingsRevision(settings)
    val sections = remember(settingsRev) { Customize.Home.shown(settings) }
    val customize = { nnav.customize = Customize.Home }

    Column(Modifier.fillMaxSize()) {
        NTopBar("Folkbox") {
            SettingsAction(nnav)
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            if (card) item {
                InfoCard(tr(R.string.native_home_card), tr(R.string.native_got_it)) { NativeUi.homeCardSeen(ctx); card = false }
            }
            if (browser.tree == null) item {
                InfoCard(tr(R.string.native_welcome_body), tr(R.string.native_choose_folder), title = tr(R.string.native_welcome), onClick = pickRoot)
            }
            // The first scan of a big library takes minutes, and the lists below are empty until it ends.
            if (TagDb.loaded && TagDb.tracks.isEmpty()) TagDb.progress?.let { p -> item { ScanCard(p) } }
            if (sections.isEmpty()) item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.FilledTonalButton(onClick = customize) { Text(tr(R.string.native_customize)) }
                }
            }
            for (section in sections) when (section) {
            "continue" -> if (bookmarks.isNotEmpty()) {
                item { SectionTitle(tr(R.string.native_continue), onHold = customize) }
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Recent bookmarks can repeat a line (two saves at one spot): key by position too.
                        itemsIndexed(bookmarks, key = { i, b -> "$i\u0000${b.line}" }) { _, b ->
                            Card(
                                onClick = {
                                    controller?.sendCustomCommand(SessionCommand(PlaybackService.CMD_BOOKMARK_PLAY, Bundle.EMPTY),
                                        Bundle().apply { putString(PlaybackService.ARG_LINE, b.line) })
                                    songStarted(ctx, nnav)
                                },
                                modifier = Modifier.width(220.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                            ) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(NIcons.PlayCircle, null, Modifier.size(36.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(b.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(b.playlist.trimEnd('/').substringAfterLast('/').ifEmpty { "/" } + " · " + formatTime(b.elapsedMs),
                                            style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            "recently played" -> if (recentPlayed.isNotEmpty()) {
                item { SectionTitle(tr(R.string.native_recently_played), tr(R.string.native_all), onHold = customize) { nnav.open(Tab.Home, NPage.Tracks(TrackList.RecentlyPlayed)) } }
                item { AlbumRow(recentPlayed, nnav) }
            }
            "recently added" -> if (recentAdded.isNotEmpty()) {
                item { SectionTitle(tr(R.string.native_recently_added), tr(R.string.native_all), onHold = customize) { nnav.open(Tab.Home, NPage.Tracks(TrackList.RecentlyAdded)) } }
                item { AlbumRow(recentAdded, nnav) }
            }
            "pinned" -> {
            item { SectionTitle(tr(R.string.native_pinned), if (pins.isNotEmpty()) tr(R.string.native_edit) else null, onHold = customize) { nnav.classic = ClassicRequest(Screen.Shortcuts) } }
            if (pins.isEmpty()) item {
                Text(tr(R.string.native_nothing_pinned), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp))
            } else item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(pins.size) { i ->
                        val sc = pins[i]
                        AssistChip(
                            onClick = { runPin(sc); pinsRev++ },
                            label = { Text(pinName(sc), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingIcon = { Icon(pinIcon(sc), null, Modifier.size(18.dp)) },
                        )
                    }
                }
            }
            }
            "plugins" -> {
            item { SectionTitle(tr(R.string.native_plugins_row), onHold = customize) }
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp))
                        .clickable { nnav.classic = ClassicRequest(Screen.Plugins) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(NIcons.Puzzle, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(tr(R.string.native_plugins_row), style = MaterialTheme.typography.titleSmall)
                        Text(tr(R.string.native_plugins_about), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(NIcons.Chevron, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            }
            }
        }
    }
}

@Composable
private fun AlbumRow(albums: List<Album>, nnav: NativeNav) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(albums, key = { it.artist + "\u0000" + it.name }) { a -> AlbumTile(a, 140.dp, { nnav.groupMenu = GroupRef.album(a) }) { nnav.open(Tab.Library, NPage.Album(a.artist, a.name)) } }
    }
}

@Composable
private fun InfoCard(text: String, button: String, title: String? = null, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 16.dp, bottom = 4.dp)) {
            if (title != null) { Text(title, style = MaterialTheme.typography.titleMedium); Spacer(Modifier.height(4.dp)) }
            Text(text, style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                // Not the button's usual primary: on primaryContainer it can be too close to read.
                TextButton(onClick = onClick, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onPrimaryContainer)) { Text(button) }
             }
        }
    }
}

/** The first scan's progress: "Building the database…", and how many files it has found. */
@Composable
private fun ScanCard(progress: String) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(tr(R.string.native_building), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(progress, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(12.dp))
            androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }
}

private fun pinName(sc: Shortcuts.Shortcut): String = sc.name.ifEmpty {
    when (sc.type) {
        Shortcuts.Type.TIME -> tr(R.string.native_shortcut_sleep)
        else -> sc.data.trimEnd('/').substringAfterLast('/').ifEmpty { sc.data }
    }
}

private fun pinIcon(sc: Shortcuts.Shortcut) = when (sc.type) {
    Shortcuts.Type.BROWSER -> if (sc.data.endsWith("/")) NIcons.Folder else NIcons.Note
    Shortcuts.Type.FILE -> if (PlaylistFiles.isPlaylist(sc.data)) NIcons.Playlist else NIcons.Note
    Shortcuts.Type.SETTING, Shortcuts.Type.SETTING_APPLY -> NIcons.Gear
    Shortcuts.Type.TIME -> NIcons.Moon
    else -> NIcons.Pin
}
