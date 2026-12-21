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
import llm.slop.folkbox.ui.db.Track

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

/** A list section's heading, with an optional action at its end ("Edit", "All"). */
@Composable
fun SectionTitle(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (action != null) TextButton(onClick = onAction) { Text(action) }
    }
}

/** A line for a song: small cover, title, artist (and a note), and a menu button. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongRow(
    title: String,
    subtitle: String,
    cover: @Composable () -> Unit,
    onClick: () -> Unit,
    onMore: (() -> Unit)?,
    trailing: String = "",
    highlight: Boolean = false,
) {
    Row(
        Modifier.fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onMore)
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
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

/** A database track as a [SongRow]. */
@Composable
fun TrackRow(track: Track, onClick: () -> Unit, onMore: (() -> Unit)?, showCover: Boolean = true, number: Boolean = false, trailing: String = "") {
    SongRow(
        title = track.title.ifEmpty { track.name.substringBeforeLast('.') },
        subtitle = listOf(track.artist, if (number) "" else track.album).filter { it.isNotEmpty() }.joinToString(" · "),
        cover = {
            if (showCover) Cover(track, 48.dp, 8.dp)
            else Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                Text(if (track.trackNum > 0) track.trackNum.toString() else "–", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        onClick = onClick,
        onMore = onMore,
        trailing = trailing.ifEmpty { if (number && track.lengthMs > 0) formatTime(track.lengthMs) else "" },
    )
}

/** A plain line with an icon: for folders, artists, genres. */
@Composable
fun IconRow(icon: ImageVector, title: String, subtitle: String = "", onClick: () -> Unit, onLongClick: (() -> Unit)? = null) {
    SongRow(title, subtitle, cover = {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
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
