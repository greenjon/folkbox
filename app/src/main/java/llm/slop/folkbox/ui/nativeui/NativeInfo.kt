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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import llm.slop.folkbox.R
import llm.slop.folkbox.SettingsStore
import llm.slop.folkbox.online.Online
import llm.slop.folkbox.tr
import llm.slop.folkbox.ui.InfoPart
import llm.slop.folkbox.ui.InfoRequest
import llm.slop.folkbox.ui.InfoState
import llm.slop.folkbox.ui.Splash
import llm.slop.folkbox.ui.infoFactLabel
import llm.slop.folkbox.ui.infoPartLabel
import llm.slop.folkbox.ui.openLink
import llm.slop.folkbox.ui.rememberInfo
import llm.slop.folkbox.ui.turnOnOnlineInfo

/** A top bar's Online Info button, shown only while that setting is on. */
@Composable
fun OnlineInfoAction(onClick: () -> Unit) {
    val ctx = LocalContext.current
    val store = remember { SettingsStore.get(ctx) }
    val rev = rememberSettingsRevision(store)
    val on = remember(rev) { Online.enabled(ctx) }
    if (on) IconButton(onClick = onClick) { Icon(NIcons.Globe, tr(R.string.settings_online_info)) }
}

/**
 * Online Info in the Native interface: a tab each for the artist, album and song there are
 * names for, each with a few facts and the Wikipedia introduction, crediting its sources.
 */
@Composable
fun NativeInfoScreen(req: InfoRequest, nnav: NativeNav) {
    val ctx = LocalContext.current
    val store = remember { SettingsStore.get(ctx) }
    val rev = rememberSettingsRevision(store)
    val on = remember(rev) { Online.enabled(ctx) }
    // The tags fill in names the request lacks (a file's item knows only its name).
    var full by remember(req) { mutableStateOf<InfoRequest?>(null) }
    LaunchedEffect(req) { full = withContext(Dispatchers.IO) { req.withTags(ctx) } }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            NTopBar(tr(R.string.settings_online_info), onBack = { nnav.info = null })
            val r = full
            when {
                !on -> EmptyState(NIcons.Globe, tr(R.string.settings_online_info), tr(R.string.online_off),
                    button = tr(R.string.online_turn_on)) { turnOnOnlineInfo(ctx) }
                r == null -> Loading()
                r.parts.isEmpty() -> EmptyState(NIcons.Globe, tr(R.string.online_nothing))
                else -> InfoTabs(r)
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun InfoTabs(r: InfoRequest) {
    val parts = r.parts
    var tab by rememberSaveable(r) { mutableIntStateOf(0) }
    var retry by remember { mutableIntStateOf(0) }
    if (parts.size > 1) PrimaryTabRow(selectedTabIndex = tab.coerceAtMost(parts.lastIndex)) {
        parts.forEachIndexed { i, p -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(infoPartLabel(p)) }) }
    }
    val part = parts[tab.coerceAtMost(parts.lastIndex)]
    val state by rememberInfo(r, part, retry)
    val name = when (part) {
        InfoPart.ARTIST -> r.artist.ifBlank { r.albumArtist }
        InfoPart.ALBUM -> r.album
        InfoPart.SONG -> r.title
    }
    when (val s = state) {
        InfoState.Loading -> Loading()
        InfoState.Nothing, InfoState.Off -> EmptyState(NIcons.Globe, name, tr(R.string.online_nothing))
        InfoState.Failed -> EmptyState(NIcons.Globe, name, tr(R.string.online_failed), button = tr(R.string.online_retry)) { retry++ }
        is InfoState.Found -> InfoBody(s)
    }
}

@Composable
private fun InfoBody(s: InfoState.Found) {
    val ctx = LocalContext.current
    val e = s.entry
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
            Text(e.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            for ((f, v) in e.facts) {
                Row(Modifier.padding(vertical = 2.dp)) {
                    Text(infoFactLabel(f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(120.dp))
                    Text(v, style = MaterialTheme.typography.bodyMedium)
                }
            }
            e.article?.let { a ->
                Spacer(Modifier.height(16.dp))
                for (para in a.text.split('\n').filter { it.isNotBlank() }) {
                    Text(para, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 12.dp))
                }
                Text(tr(R.string.online_wikipedia_credit), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                e.article?.let { a -> FilledTonalButton(onClick = { openLink(ctx, a.url) }) { Text(tr(R.string.online_read_more)) } }
                TextButton(onClick = { openLink(ctx, e.musicBrainzUrl) }) { Text(tr(R.string.online_musicbrainz)) }
            }
            Spacer(Modifier.height(24.dp))
            TextButton(onClick = { Online.clearCache(ctx); Splash.show(ctx, tr(R.string.online_cache_cleared)) }) {
                Text(tr(R.string.online_clear_cache))
            }
        }
    }
}

@Composable
private fun Loading() {
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        CircularProgressIndicator()
        Spacer(Modifier.height(16.dp))
        Text(tr(R.string.online_loading), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
