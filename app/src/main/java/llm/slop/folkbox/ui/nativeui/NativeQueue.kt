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

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.clearAndSetSemantics
import llm.slop.folkbox.ui.rememberHaptics
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Snackbar
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import kotlinx.coroutines.launch
import llm.slop.folkbox.FileOps
import llm.slop.folkbox.PlaybackMemory
import llm.slop.folkbox.R
import llm.slop.folkbox.SettingsStore
import llm.slop.folkbox.Shortcuts
import llm.slop.folkbox.tr
import llm.slop.folkbox.ui.BrowserState
import llm.slop.folkbox.ui.MusicTree
import llm.slop.folkbox.ui.PlaylistsView
import llm.slop.folkbox.ui.Queue
import llm.slop.folkbox.ui.Rater
import llm.slop.folkbox.ui.RatingFilter
import llm.slop.folkbox.ui.rememberSay
import llm.slop.folkbox.ui.Screen
import llm.slop.folkbox.ui.Splash
import llm.slop.folkbox.ui.TrackInfoView
import llm.slop.folkbox.ui.db.TagDb
import kotlin.math.roundToInt

private val ROW = 64.dp
/** The strip at a line's start that takes hold of it. */
private val HANDLE = 48.dp

/**
 * The queue (Rockbox's current playlist), as a sheet over Now Playing: tap to play, drag the
 * handle to move, swipe a line left to remove it (with Undo for a few seconds), as Classic's does.
 */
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
    val reorder = rememberReorder(list, items)
    val haptics = rememberHaptics()
    val say = rememberSay()
    var undo by remember { mutableStateOf<Pair<Int, MediaItem>?>(null) }
    LaunchedEffect(undo) { if (undo != null) { kotlinx.coroutines.delay(5000); undo = null } }
    fun remove(i: Int, item: MediaItem) { undo = i to item; c.removeMediaItem(i) }
    val removeLabel = tr(R.string.native_remove)
    // Which entries Next and the automatic track change will pass over (Minimum Stars, or Skip
    // Rated in Rating Mode): dimmed, not hidden, since tapping one still plays it.
    val ctx = LocalContext.current
    val store = remember { SettingsStore.get(ctx) }
    val settingsRev = rememberSettingsRevision(store)
    val filtering = remember(settingsRev) { RatingFilter.minStars(store) > 0 || Rater.skipping(store) }

    ModalBottomSheet(onDismissRequest = { nnav.queue = false }, sheetState = state) {
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr(R.string.native_queue), style = MaterialTheme.typography.titleLarge)
                Text(llm.slop.folkbox.SlopText.plural(R.plurals.native_items, items.size), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { nnav.classic = ClassicRequest(Screen.CurrentPlaylist) }) { Icon(NIcons.Save, tr(R.string.native_save_queue)) }
            IconButton(onClick = {
                nnav.confirm = tr(R.string.native_clear_queue_ask) to { c.clearMediaItems(); nnav.queue = false; nnav.nowPlaying = false }
            }) { Icon(NIcons.Trash, tr(R.string.native_clear_queue)) }
        }
        Box(Modifier.fillMaxWidth().fillMaxHeight(0.85f).clipToBounds()) {
        LazyColumn(state = list, modifier = Modifier.fillMaxSize()
            .reorderHandles(reorder, HANDLE) { from, to -> c.moveMediaItem(from, to) }) {
            items(items.size, key = { "${items[it].mediaId}#$it" }) { i ->
                val item = items[i]
                // The playing track stays (as in the track menu): removing it would skip.
                val removable = i != ps.index
                var dx by remember { mutableFloatStateOf(0f) }
                // Rows move aside for a held one; once it's let go they are in place, so no sliding back.
                val shift by animateIntAsState(reorder.shift(i), if (reorder.from != null) spring() else snap(), label = "reorder")
                val actions = buildList {
                    if (i > 0) add(CustomAccessibilityAction(say.moveUp) { c.moveMediaItem(i, i - 1); true })
                    if (i < items.size - 1) add(CustomAccessibilityAction(say.moveDown) { c.moveMediaItem(i, i + 1); true })
                    if (removable) add(CustomAccessibilityAction(removeLabel) { remove(i, item); true })
                }
                QueueRow(item, i == ps.index, filtering && i != ps.index && !RatingFilter.passes(store, item.mediaId),
                    Modifier.offset { IntOffset(dx.roundToInt(), shift) }
                        .graphicsLayer { alpha = when { reorder.from == i -> 0f; dx < 0 -> (1f + dx / size.width).coerceIn(0.3f, 1f); else -> 1f } }
                        .pointerInput(i, items.size, removable) {
                            // The playing track only gives a little, then springs back; the drag is still
                            // taken, so it doesn't end as a tap that restarts the track.
                            detectHorizontalDragGestures(
                                onDragEnd = { if (removable && dx < -size.width * 0.35f) { haptics.press(); remove(i, item) }; dx = 0f },
                                onDragCancel = { dx = 0f },
                            ) { ch, d ->
                                ch.consume()
                                dx = (dx + d).coerceIn(if (removable) -size.width.toFloat() else -size.width * 0.12f, 0f)
                            }
                        },
                    lineSemantics = Modifier.semantics { customActions = actions },
                    onMore = { nnav.trackMenu = TrackRef(item, i) }) { c.seekTo(i, 0); if (!c.isPlaying) c.play() }
            }
        }
        // The held row, over the list and under the finger.
        reorder.from?.let { items.getOrNull(it) }?.let { held ->
            QueueRow(held, reorder.from == ps.index, false,
                Modifier.offset { IntOffset(0, reorder.top.roundToInt()) }.shadow(6.dp).clearAndSetSemantics {}, held = true, onMore = {}) {}
        }
        undo?.let { (at, item) ->
            Snackbar(
                Modifier.align(Alignment.BottomCenter).padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                action = {
                    TextButton(onClick = { c.addMediaItem(at.coerceAtMost(c.mediaItemCount), item); undo = null },
                        colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.inversePrimary)) {
                        Text(tr(R.string.native_undo))
                    }
                },
            ) {
                val t = TagDb.track(item.mediaId)?.title?.ifEmpty { null } ?: item.mediaMetadata.title?.toString()
                    ?: item.mediaId.substringAfterLast('/')
                Text(tr(R.string.native_removed, t), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        }
    }
}

/** One line of the queue: its handle, the track, and a menu button. [held]: it's being moved. */
@Composable
private fun QueueRow(item: MediaItem, current: Boolean, passed: Boolean, modifier: Modifier, held: Boolean = false,
    lineSemantics: Modifier = Modifier, onMore: () -> Unit, onClick: () -> Unit) {
    @Suppress("UNUSED_VARIABLE") val statsRev = TagDb.statsRevision   // redraw when a rating changes
    Row(
        modifier.fillMaxWidth()
            .background(if (held) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(start = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(HANDLE - 8.dp), contentAlignment = Alignment.Center) {
            Icon(NIcons.Drag, tr(R.string.native_drag), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        QueueLine(item, current, passed, Modifier.weight(1f).then(lineSemantics), onClick)
        IconButton(onClick = onMore) { Icon(NIcons.More, tr(R.string.native_more_options)) }
    }
}

@Composable
private fun QueueLine(item: MediaItem, current: Boolean, passed: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val track = TagDb.track(item.mediaId)
    val title = track?.title?.ifEmpty { null } ?: item.mediaMetadata.title?.toString() ?: item.mediaId.substringAfterLast('/')
    val artist = track?.artist ?: item.mediaMetadata.artist?.toString().orEmpty()
    val stars = if (track != null) Rater.stars(TagDb.statsOf(track.id).rating) else 0
    val say = rememberSay()
    val skippedLabel = tr(R.string.native_skipped)
    // At least ROW tall; taller with large text.
    Row(modifier.heightIn(min = ROW).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 6.dp)
        .graphicsLayer { alpha = if (passed) 0.38f else 1f }
        .semantics(mergeDescendants = true) { if (passed) stateDescription = skippedLabel },
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge,
                color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            if (artist.isNotEmpty()) Text(artist, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (stars > 0) Text("★".repeat(stars), Modifier.padding(start = 8.dp).semantics { contentDescription = say.stars(stars) },
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        if (current) { Spacer(Modifier.width(8.dp)); Icon(NIcons.EqBars, null, tint = MaterialTheme.colorScheme.primary) }
    }
}

/** What you can do with one track: from a list's menu button, a long press, or Now Playing's menu. */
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

    MenuSheet(onDismiss = { close() }) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            ItemCover(item, 56.dp, 8.dp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (artist.isNotEmpty()) Text(artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(4.dp))
        Column {
            // The database rating, as on Now Playing.
            if (track != null) Row(Modifier.padding(horizontal = 17.dp)) { Stars(item) }
            if (ref.queueIndex == null) {
                SheetRow(NIcons.Play, tr(R.string.native_play_now)) { close(); play(ctx, nnav, controller, listOf(item)) }
                SheetRow(NIcons.PlayNext, tr(R.string.native_play_next)) {
                    controller?.let { Queue.insertNext(it, listOf(item)) }; Splash.show(ctx, tr(R.string.native_added)); close()
                }
                SheetRow(NIcons.AddQueue, tr(R.string.native_add_to_queue)) {
                    controller?.let { Queue.insertLast(it, listOf(item)) }; Splash.show(ctx, tr(R.string.native_added)); close()
                }
                SheetRow(NIcons.Shuffle, tr(R.string.native_insert_shuffled)) {
                    controller?.let { insertShuffled(it, listOf(item)) }; Splash.show(ctx, tr(R.string.native_added)); close()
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
                // The queue sheet is a window of its own: it would cover the info screen.
                close(); nnav.queue = false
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
