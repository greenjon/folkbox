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

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.lifecycleScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import kotlinx.coroutines.launch
import llm.slop.folkbox.FileOps
import llm.slop.folkbox.PlaybackMemory
import llm.slop.folkbox.R
import llm.slop.folkbox.Shortcuts
import llm.slop.folkbox.tr
import llm.slop.folkbox.ui.BrowserState
import llm.slop.folkbox.ui.MusicTree
import llm.slop.folkbox.ui.PlaylistsView
import llm.slop.folkbox.ui.Queue
import llm.slop.folkbox.ui.Screen
import llm.slop.folkbox.ui.Splash
import llm.slop.folkbox.ui.TrackInfoView
import llm.slop.folkbox.ui.db.TagDb
import kotlin.math.roundToInt

private val ROW = 64.dp

/** The queue (Rockbox's current playlist), as a sheet over Now Playing: tap to play, drag to move. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(controller: MediaController?, nnav: NativeNav, ps: PlayState) {
    val c = controller ?: run { nnav.queue = false; return }
    var rev by remember { mutableIntStateOf(0) }
    DisposableEffect(c) {
        val l = object : Player.Listener {
            override fun onTimelineChanged(timeline: Timeline, reason: Int) { rev++ }
        }
        c.addListener(l)
        onDispose { c.removeListener(l) }
    }
    val items = remember(rev, c.mediaItemCount) { (0 until c.mediaItemCount).map { c.getMediaItemAt(it) } }
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val list = rememberLazyListState()
    LaunchedEffect(Unit) { list.scrollToItem((ps.index - 1).coerceAtLeast(0)) }
    var dragFrom by remember { mutableStateOf<Int?>(null) }
    var dragBy by remember { mutableFloatStateOf(0f) }
    val rowPx = with(LocalDensity.current) { ROW.toPx() }

    ModalBottomSheet(onDismissRequest = { nnav.queue = false }, sheetState = state) {
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr(R.string.native_queue), style = MaterialTheme.typography.titleLarge)
                Text(tr(R.string.native_items, items.size), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { nnav.classic = ClassicRequest(Screen.CurrentPlaylist) }) { Icon(NIcons.Save, tr(R.string.native_save_queue)) }
            IconButton(onClick = {
                nnav.confirm = tr(R.string.native_clear_queue) + "?" to { c.clearMediaItems(); nnav.queue = false; nnav.nowPlaying = false }
            }) { Icon(NIcons.Trash, tr(R.string.native_clear_queue)) }
        }
        LazyColumn(state = list, modifier = Modifier.fillMaxWidth().fillMaxHeight(0.85f)) {
            items(items.size, key = { "${items[it].mediaId}#$it" }) { i ->
                val item = items[i]
                val moving = dragFrom == i
                Row(
                    Modifier.fillMaxWidth().height(ROW)
                        .zIndex(if (moving) 1f else 0f)
                        .offset { IntOffset(0, if (moving) dragBy.roundToInt() else 0) }
                        .background(if (moving) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(start = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(40.dp).pointerInput(i, items.size) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { dragFrom = i; dragBy = 0f },
                                onDrag = { ch, d -> ch.consume(); dragBy += d.y },
                                onDragEnd = {
                                    val to = (i + (dragBy / rowPx).roundToInt()).coerceIn(0, items.size - 1)
                                    if (to != i) c.moveMediaItem(i, to)
                                    dragFrom = null; dragBy = 0f
                                },
                                onDragCancel = { dragFrom = null; dragBy = 0f },
                            )
                        },
                        contentAlignment = Alignment.Center,
                    ) { Icon(NIcons.Drag, tr(R.string.native_drag), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                    QueueLine(item, i == ps.index, Modifier.weight(1f)) { c.seekTo(i, 0); if (!c.isPlaying) c.play() }
                    IconButton(onClick = { nnav.trackMenu = TrackRef(item, i) }) { Icon(NIcons.More, tr(R.string.native_more_options)) }
                }
            }
        }
    }
}

@Composable
private fun QueueLine(item: MediaItem, current: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val track = TagDb.track(item.mediaId)
    val title = track?.title?.ifEmpty { null } ?: item.mediaMetadata.title?.toString() ?: item.mediaId.substringAfterLast('/')
    val artist = track?.artist ?: item.mediaMetadata.artist?.toString().orEmpty()
    Row(modifier.fillMaxHeight().clickable(onClick = onClick).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge,
                color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            if (artist.isNotEmpty()) Text(artist, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (current) { Spacer(Modifier.width(8.dp)); Icon(NIcons.EqBars, null, tint = MaterialTheme.colorScheme.primary) }
    }
}

/** What you can do with one track: from a list's menu button, a long press, or Now Playing's menu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackMenuSheet(ref: TrackRef, controller: MediaController?, nnav: NativeNav, browser: BrowserState) {
    val ctx = LocalContext.current
    // Outlives the sheet, which closes before the delete is confirmed.
    val scope = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycleScope
    val item = ref.item
    val track = TagDb.track(item.mediaId)
    val tags = rememberTags(item, withArt = false)
    val title = track?.title?.ifEmpty { null } ?: titleOf(item, tags)
    val artist = track?.artist?.ifEmpty { null } ?: artistOf(item, tags)
    val tree = MusicTree.root(ctx)
    val uri = item.requestMetadata.mediaUri
    fun close() { nnav.trackMenu = null }

    ModalBottomSheet(onDismissRequest = { close() }) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            ItemCover(item, 56.dp, 8.dp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (artist.isNotEmpty()) Text(artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(4.dp))
        Column(Modifier.padding(bottom = 24.dp)) {
            if (ref.queueIndex == null) {
                SheetRow(NIcons.PlayNext, tr(R.string.native_play_next)) {
                    controller?.let { Queue.insertNext(it, listOf(item)) }; Splash.show(ctx, tr(R.string.native_added)); close()
                }
                SheetRow(NIcons.AddQueue, tr(R.string.native_add_to_queue)) {
                    controller?.let { Queue.insertLast(it, listOf(item)) }; Splash.show(ctx, tr(R.string.native_added)); close()
                }
            } else if (ref.queueIndex != controller?.currentMediaItemIndex) {
                SheetRow(NIcons.Close, tr(R.string.native_remove)) {
                    controller?.removeMediaItem(ref.queueIndex); close()
                }
            }
            if (uri != null) SheetRow(NIcons.Playlist, tr(R.string.native_add_to_playlist)) {
                PlaylistsView.addPaths = listOf(PlaybackMemory.pathOf(uri))
                PlaylistsView.addTitle = title
                close(); nnav.classic = ClassicRequest(Screen.AddToPlaylist)
            }
            if (track != null && track.album.isNotEmpty()) SheetRow(NIcons.Disc, tr(R.string.native_go_to_album)) {
                close(); nnav.open(Tab.Library, NPage.Album(track.albumArtist.ifEmpty { track.artist }, track.album))
            }
            val artistName = track?.let { it.albumArtist.ifEmpty { it.artist } }.orEmpty()
            if (artistName.isNotEmpty()) SheetRow(NIcons.Person, tr(R.string.native_go_to_artist)) {
                close(); nnav.open(Tab.Library, NPage.Artist(artistName))
            }
            if (tree != null && item.requestMetadata.extras?.getString(MusicTree.EXTRA_DIR) != null) SheetRow(NIcons.Folder, tr(R.string.native_show_in_folder)) {
                close()
                if (browser.reveal(ctx, tree, item.mediaId)) {
                    nnav.nowPlaying = false; nnav.queue = false; nnav.settings = null; nnav.tab = Tab.Files
                }
            }
            if (uri != null) SheetRow(NIcons.Pin, tr(R.string.native_pin)) {
                Shortcuts(ctx).add(Shortcuts.Shortcut(Shortcuts.Type.FILE, name = title, data = PlaybackMemory.pathOf(uri)))
                Splash.show(ctx, tr(R.string.native_pinned_done)); close()
            }
            SheetRow(NIcons.Info, tr(R.string.native_track_info)) {
                TrackInfoView.item = item
                close(); nnav.classic = ClassicRequest(Screen.TrackInfo)
            }
            if (llm.slop.folkbox.online.Online.enabled(ctx)) SheetRow(NIcons.Globe, tr(R.string.settings_online_info)) {
                close()
                nnav.info = llm.slop.folkbox.ui.InfoRequest.of(item).let { r ->
                    if (track == null) r else r.copy(artist = track.artist.ifEmpty { r.artist }, album = track.album.ifEmpty { r.album },
                        albumArtist = track.albumArtist.ifEmpty { r.albumArtist }, title = track.title.ifEmpty { r.title })
                }
            }
            if (tree != null && ref.queueIndex == null && item.requestMetadata.extras?.getString(MusicTree.EXTRA_DIR) != null) {
                SheetRow(NIcons.Trash, tr(R.string.native_delete_file)) {
                    close()
                    nnav.confirm = tr(R.string.native_delete_confirm, title) to {
                        scope.launch {
                            val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { FileOps.delete(ctx, tree, item.mediaId) }
                            Splash.show(ctx, tr(if (ok) R.string.native_deleted else R.string.native_cant_delete))
                            if (ok) browser.reload++
                        }
                    }
                }
            }
        }
    }
}
