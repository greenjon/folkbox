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

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import llm.slop.folkbox.R
import llm.slop.folkbox.tr
import llm.slop.folkbox.ui.db.TagDb
import llm.slop.folkbox.ui.rememberHaptics
import llm.slop.folkbox.ui.db.Track
import llm.slop.folkbox.ui.startingFrom

/** A screen's title bar inside a tab (the tab's box already keeps clear of the status bar). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NTopBar(title: String, onBack: (() -> Unit)? = null, actions: @Composable () -> Unit = {}) {
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            if (onBack != null) IconButton(onClick = onBack) { Icon(NIcons.Back, tr(R.string.native_back)) }
        },
        actions = { actions() },
        windowInsets = WindowInsets(0),
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
    )
}

/** A bottom sheet of rows. It scrolls, so the last row can be reached in landscape or with large text. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp), content = content)
    }
}

/** [onLongClick] with Haptic Feedback's buzz (Compose's own long press has none); null stays null. */
@Composable
fun buzzing(onLongClick: (() -> Unit)?): (() -> Unit)? {
    val haptics = rememberHaptics()
    return onLongClick?.let { { haptics.press(); it() } }
}

/** A list section's heading, with an optional action at its end ("Edit", "All"), and something for holding it. */
@Composable
fun SectionTitle(text: String, action: String? = null, onHold: (() -> Unit)? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().then(if (onHold != null) Modifier.onHold(onHold) else Modifier).padding(start = 16.dp, end = 8.dp, top = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (action != null) TextButton(onClick = onAction) { Text(action) }
    }
}

/** A line for a song: small cover, title, artist (and a note), and a menu button. With [song] it can be swiped into the queue. */
@Composable
fun SongRow(
    title: String,
    subtitle: String,
    cover: @Composable () -> Unit,
    onClick: () -> Unit,
    onMore: (() -> Unit)?,
    trailing: String = "",
    highlight: Boolean = false,
    song: (() -> MediaItem?)? = null,
) {
    if (song != null) {
        // With the setting off a swipe only gives a little: it mustn't end as a tap, which plays the song.
        val on = LocalSongSwipes.current.swipe
        val add by rememberUpdatedState(LocalSongSwipes.current.add)
        val item by rememberUpdatedState(song)
        val c = MaterialTheme.colorScheme
        SwipeRow(
            right = if (!on) null else SwipeAction(NIcons.PlayNext, c.primaryContainer, c.onPrimaryContainer) { item()?.let { add(it, true) } },
            left = if (!on) null else SwipeAction(NIcons.AddQueue, c.tertiaryContainer, c.onTertiaryContainer) { item()?.let { add(it, false) } },
            ground = c.surface,
        ) { SongRowLine(title, subtitle, cover, onClick, onMore, trailing, highlight, song) }
    } else SongRowLine(title, subtitle, cover, onClick, onMore, trailing, highlight, song)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SongRowLine(title: String, subtitle: String, cover: @Composable () -> Unit, onClick: () -> Unit, onMore: (() -> Unit)?,
    trailing: String, highlight: Boolean, song: (() -> MediaItem?)?) {
    // What the swipes do, for TalkBack.
    val swipes = LocalSongSwipes.current
    val actions = if (song == null) emptyList() else listOf(
        CustomAccessibilityAction(tr(R.string.native_play_next)) { song()?.let { swipes.add(it, true) }; true },
        CustomAccessibilityAction(tr(R.string.native_add_to_queue)) { song()?.let { swipes.add(it, false) }; true },
    )
    Row(
        Modifier.fillMaxWidth()
            .then(if (actions.isEmpty()) Modifier else Modifier.semantics { customActions = actions })
            .combinedClickable(onClick = onClick, onLongClick = buzzing(onMore))
            .padding(start = 16.dp, end = 4.dp, top = LocalSongRows.current.pad, bottom = LocalSongRows.current.pad),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        cover()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge,
                color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            if (subtitle.isNotEmpty()) Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (trailing.isNotEmpty()) Text(trailing, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp))
        if (onMore != null) IconButton(onClick = onMore) { Icon(NIcons.More, tr(R.string.native_more_options)) }
        else Spacer(Modifier.width(12.dp))
    }
}

/** Song Rows (Native settings): the second line's choice, the right side's, and [compact] rows (FolkboxSettings.SONG_LINE, SONG_RIGHT, LIST_ROWS). */
data class SongRows(val line: Int = 0, val right: Int = 0, val compact: Boolean = false) {
    /** A row's cover or icon box, and the space above and below (List Rows). */
    val cover get() = if (compact) 40.dp else 48.dp
    val pad get() = if (compact) 2.dp else 6.dp
}

val LocalSongRows = androidx.compose.runtime.compositionLocalOf { SongRows() }

/** A song's second line for Songs: Second Line's choice [line] (its order in FolkboxSettings.SONG_LINE). */
fun songLine(t: Track, line: Int): String {
    val year = if (t.year > 0) t.year.toString() else ""
    val parts = when (line) {
        1 -> listOf(t.artist)
        2 -> listOf(t.artist, year)
        3 -> listOf(t.album, year)
        4 -> listOf(t.albumArtist.ifEmpty { t.artist }, t.album)
        5 -> listOf(t.composer, t.album)
        6 -> listOf(t.genre, year)
        7 -> listOf(t.artist, t.album, year)
        else -> listOf(t.artist, t.album)
    }
    return parts.filter { it.isNotEmpty() }.joinToString(" · ")
}

/** What Songs: Right Side ([right], its order in FolkboxSettings.SONG_RIGHT) shows for [t]; "" for nothing. */
fun songRight(t: Track, right: Int, stats: (String) -> llm.slop.folkbox.ui.db.Stats = { TagDb.statsOf(it) }): String = when (right) {
    1 -> if (t.lengthMs > 0) formatTime(t.lengthMs) else ""
    2 -> if (t.trackNum > 0) t.trackNum.toString() else ""
    3 -> stats(t.id).rating.let { if (it > 0) "★".repeat((it + 1) / 2) else "" }
    4 -> stats(t.id).playcount.let { if (it > 0) it.toString() else "" }
    5 -> if (t.year > 0) t.year.toString() else ""
    6 -> if (t.bitrate > 0) "${t.bitrate} kbps" else ""
    else -> ""
}

/**
 * A database track as a [SongRow]. A [number]ed row (an album's page) shows the track number and
 * length; any other follows Song Rows. A [trailing] text given here wins over the right side's,
 * and a [line] over the second line.
 */
@Composable
fun TrackRow(track: Track, onClick: () -> Unit, onMore: (() -> Unit)?, showCover: Boolean = true, number: Boolean = false, trailing: String = "", line: String? = null) {
    val rows = LocalSongRows.current
    val ctx = LocalContext.current
    // Rating and play count change while the list is shown: read the revision so the row follows.
    if (!number && rows.right in 3..4) TagDb.statsRevision
    SongRow(
        title = track.title.ifEmpty { track.name.substringBeforeLast('.') },
        subtitle = line ?: if (number) track.artist else songLine(track, rows.line),
        cover = {
            if (showCover) Cover(track, rows.cover, 8.dp)
            else Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                Text(if (track.trackNum > 0) track.trackNum.toString() else "–", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        onClick = onClick,
        onMore = onMore,
        trailing = trailing.ifEmpty {
            if (number) { if (track.lengthMs > 0) formatTime(track.lengthMs) else "" } else songRight(track, rows.right)
        },
        song = { track.toItem(ctx) },
    )
}

/** A plain line with an icon: for folders, artists, genres. */
@Composable
fun IconRow(icon: ImageVector, title: String, subtitle: String = "", onClick: () -> Unit, onLongClick: (() -> Unit)? = null) {
    SongRow(title, subtitle, cover = {
        Box(Modifier.size(LocalSongRows.current.cover), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(26.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }, onClick = onClick, onMore = onLongClick)
}

/** Play and Shuffle side by side, above a list. */
@Composable
fun PlayShuffle(onPlay: () -> Unit, onShuffle: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = onPlay, modifier = Modifier.weight(1f), contentPadding = PaddingValues(12.dp)) {
            Icon(NIcons.Play, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(tr(R.string.native_play))
        }
        FilledTonalButton(onClick = onShuffle, modifier = Modifier.weight(1f), contentPadding = PaddingValues(12.dp)) {
            Icon(NIcons.Shuffle, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(tr(R.string.native_shuffle))
        }
    }
}

/** A centred message with an optional button, for empty lists. */
@Composable
fun EmptyState(icon: ImageVector, title: String, body: String = "", button: String? = null, onButton: () -> Unit = {}) {
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        if (body.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (button != null) {
            Spacer(Modifier.height(20.dp))
            Button(onClick = onButton) { Text(button) }
        }
    }
}

/** Database tracks as playable items, in order, leaving out any that can't be made. */
fun List<Track>.toItems(ctx: android.content.Context): List<MediaItem> = mapNotNull { it.toItem(ctx) }

/** [toItems] for playing: a whole album also starts from its folder ([wholeAlbumFolder]). */
fun List<Track>.toStartItems(ctx: android.content.Context): List<MediaItem> = toItems(ctx).startingFrom(this)

/** The empty Library / Search state: the database isn't built (or is building). */
@Composable
fun NoDatabase(pickRoot: () -> Unit) {
    val ctx = LocalContext.current
    val progress = TagDb.progress
    // Still reading the database file: don't offer a full scan, which would erase the statistics.
    if (!TagDb.loaded) return
    if (TagDb.scanning || progress != null) {
        EmptyState(NIcons.Refresh, tr(R.string.native_building), progress.orEmpty())
        return
    }
    EmptyState(NIcons.Library, tr(R.string.native_no_database), button = tr(R.string.native_build_database)) {
        val tree = llm.slop.folkbox.ui.MusicTree.root(ctx)
        if (tree == null) pickRoot() else TagDb.scan(ctx, tree, full = true)
    }
}
