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

import llm.slop.folkbox.ui.HoldSeek
import llm.slop.folkbox.ui.Tags
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.LocalIndication
import android.os.Bundle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.RadioButton
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import llm.slop.folkbox.FolkboxSettings
import llm.slop.folkbox.ui.Rater
import llm.slop.folkbox.ui.updateNow
import llm.slop.folkbox.ui.rememberHaptics
import llm.slop.folkbox.ui.rememberSay
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import kotlinx.coroutines.delay
import llm.slop.folkbox.PlaybackService
import llm.slop.folkbox.PowerMgmt
import llm.slop.folkbox.R
import llm.slop.folkbox.SettingsStore
import llm.slop.folkbox.plugins.Lrc
import llm.slop.folkbox.tr
import llm.slop.folkbox.ui.BrowserState
import llm.slop.folkbox.ui.LrcPrefs
import llm.slop.folkbox.ui.MusicTree
import llm.slop.folkbox.ui.db.TagDb
import llm.slop.folkbox.ui.findLyrics
import java.io.File

/**
 * Native's Now Playing: the cover (or the lyrics in its place), title, rating, seek bar and
 * transport, then Queue, Sound, Sleep, Lyrics and Bookmark. Its colours are the app's (the cover's
 * with Colours: Album, NativeTheme). Side by side in landscape.
 */
@Composable
fun NowPlayingScreen(controller: MediaController?, nnav: NativeNav, browser: BrowserState, ps: PlayState, slide: NowPlayingSlide) {
    val item = ps.item
    val tags = rememberTags(item)
    val lyrics = nnav.lyrics
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { nnav.lyrics = false; nnav.sleepSheet = false } }
    val ctx = LocalContext.current
    val onlineStore = remember { SettingsStore.get(ctx) }
    val onlineRev = rememberSettingsRevision(onlineStore)
    val from = remember(onlineRev) { onlineStore.int(FolkboxSettings.NP_FROM) != 0 }
    val online = remember(onlineRev) { llm.slop.folkbox.online.Online.enabled(ctx) }
    run {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            if (item == null) {
                Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                    IconButton(onClick = { nnav.nowPlaying = false }) { Icon(NIcons.Down, tr(R.string.native_close)) }
                    EmptyState(NIcons.Note, tr(R.string.native_nothing_playing))
                }
                return@Surface
            }
            val done = rememberDragDone()
            val closing = Modifier.drags(setOf(DragWay.DOWN), onMove = { _, d -> slide.drag(d.y) },
                onEnd = { _, d, v -> slide.release(done(d.y, v.y), v.y) }, onCancel = { slide.release(false) })
            val dirName = item.requestMetadata.extras?.getString(MusicTree.EXTRA_DIR_NAME).orEmpty()
            BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                val landscape = maxWidth > maxHeight && maxWidth >= 560.dp
                val art: @Composable (Modifier) -> Unit = { m ->
                    Box(m.aspectRatio(1f, matchHeightConstraintsFirst = landscape)) {
                        if (lyrics) LyricsPane(item, ps, controller)
                        else Box(Modifier.fillMaxSize().artGestures(controller, nnav, item, ps, slide, tags)) { FillCover(tags.art, 16.dp) }
                    }
                }
                val header: @Composable () -> Unit = {
                    Row(Modifier.fillMaxWidth().then(closing).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { nnav.nowPlaying = false }) { Icon(NIcons.Down, tr(R.string.native_close)) }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (!from) return@Column
                            Text(tr(R.string.native_playing_from), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(dirName.ifEmpty { tr(R.string.native_track_of, ps.index + 1, ps.count) }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelLarge)
                        }
                        if (online) IconButton(onClick = { nnav.info = llm.slop.folkbox.ui.InfoRequest.of(item) }) {
                            Icon(NIcons.Globe, tr(R.string.settings_online_info))
                        }
                        IconButton(onClick = { nnav.trackMenu = TrackRef(item, ps.index, fromNowPlaying = true) }) { Icon(NIcons.More, tr(R.string.native_more_options)) }
                    }
                }
                val controls: @Composable () -> Unit = {
                    Controls(controller, nnav, item, tags.title, ps.titleOf(item, tags), ps.artistOf(item, tags), ps, compact = landscape)
                }
                if (landscape) {
                    Column(Modifier.fillMaxSize()) {
                        header()
                        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                            art(Modifier.fillMaxHeight())
                            // Scrolls if a short screen can't fit it all (Rating Mode's keys, a large font).
                            BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
                                Column(Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight),
                                    verticalArrangement = Arrangement.Center) { controls() }
                            }
                        }
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        header()
                        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                            // No fillMaxWidth(): on a short screen the square takes its size from the height left.
                            art(Modifier.widthIn(max = 520.dp))
                        }
                        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 12.dp)) { controls() }
                    }
                }
            }
        }
        if (nnav.sleepSheet) SleepSheet { nnav.sleepSheet = false }
    }
}

@Composable
private fun Controls(
    controller: MediaController?,
    nnav: NativeNav,
    item: MediaItem,
    @Suppress("UNUSED_PARAMETER") tagTitle: String,
    title: String,
    artist: String,
    ps: PlayState,
    compact: Boolean = false,
) {
    val ctx = LocalContext.current
    val store = remember { SettingsStore.get(ctx) }
    val rev = rememberSettingsRevision(store)
    // Tapping the title opens the album, and the artist their page, as the track menu's rows do.
    val track = TagDb.track(item.mediaId)
    val by = track?.let { it.albumArtist.ifEmpty { it.artist } }.orEmpty()
    fun Modifier.opens(label: String, page: NPage?) =
        if (page == null) this else clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = label, role = Role.Button) { nnav.open(Tab.Library, page) }
    Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.opens(tr(R.string.native_go_to_album), track?.album?.ifEmpty { null }?.let { NPage.Album(by, it) }))
    if (artist.isNotEmpty()) Text(artist, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.opens(tr(R.string.native_go_to_artist), by.ifEmpty { null }?.let { NPage.Artist(it) }))
    val rating = remember(rev) { Rater.ratingMode(store) }
    val stars = remember(rev) { store.int(FolkboxSettings.NP_STARS) != 0 }
    val format = remember(rev) { store.int(FolkboxSettings.NP_FORMAT) != 0 }
    // Landscape has little height: the format goes beside the stars, and the controls sit closer.
    if (compact && !rating) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { if (format) FormatLine(item, ps.playing) }
        if (stars) Stars(item)
    } else {
        if (format) FormatLine(item, ps.playing)
        // Rating Mode is for rating: its keys show with the stars off too.
        if (rating) RatingKeys(controller, item, compact) else if (stars) Stars(item)
    }

    // Seek bar: dragging moves the thumb; letting go seeks.
    var dragging by remember { mutableStateOf<Float?>(null) }
    val say = rememberSay()
    val progressLabel = say.progress
    val haptics = rememberHaptics()
    // Holding Previous or Next seeks: the bar shows where to, and letting go goes there.
    val seek = remember { HoldSeek(store) }
    LaunchedEffect(item.mediaId) { seek.target = null }
    fun hold(dir: Int) { haptics.tick(); seek.hold(dir, ps.positionMs, ps.durationMs) }
    fun letGo() { seek.release()?.let { controller?.seekTo(it) } }
    val shownMs = dragging?.let { (it * ps.durationMs).toLong() } ?: seek.target ?: ps.positionMs
    Slider(
        value = dragging ?: if (ps.durationMs > 0) (shownMs.toFloat() / ps.durationMs).coerceIn(0f, 1f) else 0f,
        onValueChange = { dragging = it },
        onValueChangeFinished = {
            dragging?.let { f -> controller?.seekTo((f * ps.durationMs).toLong()) }
            dragging = null
        },
        enabled = ps.durationMs > 0,
        modifier = Modifier.semantics {
            contentDescription = progressLabel
            stateDescription = say.of(formatTime(shownMs), formatTime(ps.durationMs))
        },
    )
    Row(Modifier.fillMaxWidth()) {
        Text(formatTime(shownMs), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        Text("-" + formatTime(ps.durationMs - shownMs), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    // Transport.
    val repeat = remember(rev) { store.int("repeat") }
    Row(Modifier.fillMaxWidth().padding(vertical = if (compact) 0.dp else 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Toggle(NIcons.Shuffle, tr(if (ps.shuffle) R.string.native_shuffle_on else R.string.native_shuffle_off), ps.shuffle,
            // Holding picks what Shuffle mixes, and turns it on. By the setting, not the controller: a
            // command sent while the reshuffled queue is on its way here left the old order showing.
            store, FolkboxSettings.SHUFFLE_BY, picked = {
                if (store.int("shuffle") == 0) store.catalog.byCfg["shuffle"]?.let { store.set(it, 1) }
            }) {
            controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
        }
        SkipButton(NIcons.Prev, tr(R.string.native_previous), onHold = { hold(-1) }, onRelease = { letGo() }) {
            controller?.let { NativeSkip.go(ctx, it, forward = false) }
        }
        FilledIconButton(
            onClick = { controller?.let { if (ps.playing) it.pause() else it.play() } },
            modifier = Modifier.size(if (compact) 60.dp else 72.dp),
            colors = IconButtonDefaults.filledIconButtonColors(),
        ) {
            Icon(if (ps.playing) NIcons.Pause else NIcons.Play, tr(if (ps.playing) R.string.native_pause else R.string.native_play), Modifier.size(36.dp))
        }
        SkipButton(NIcons.Next, tr(R.string.native_next), onHold = { hold(1) }, onRelease = { letGo() }) {
            controller?.let { NativeSkip.go(ctx, it, forward = true) }
        }
        val repeatLabel = tr(when (repeat) {
            1 -> R.string.native_repeat_all; 2 -> R.string.native_repeat_one; 3 -> R.string.native_repeat_shuffle
            4 -> R.string.native_repeat_ab; else -> R.string.native_repeat_off
        })
        Toggle(if (repeat == 2) NIcons.RepeatOne else NIcons.Repeat, repeatLabel, repeat != 0, store, "repeat") {
            // Off, all, one; holding offers the shuffle and A-B modes too, and those go back to off.
            store.catalog.byCfg["repeat"]?.let { r -> store.set(r, if (repeat in 0..1) repeat + 1 else 0) }
        }
    }

    // The row of extras.
    val all = nowPlayingExtras(controller, nnav)
    val extras = remember(rev) { Customize.NowPlaying.shown(store) }.mapNotNull { n -> all.firstOrNull { it.name == n } }
    if (extras.isNotEmpty())
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = if (compact) 0.dp else 4.dp)) {
        // With large text or long words the labels don't fit side by side: icons alone then, all of them.
        val measurer = rememberTextMeasurer()
        val style = MaterialTheme.typography.labelSmall
        val room = with(LocalDensity.current) { (maxWidth - EXTRA_PAD * 2 * extras.size).toPx() }
        val labels = extras.sumOf { measurer.measure(it.label, style, maxLines = 1).size.width } <= room
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { for (e in extras) ExtraButton(e, labels) { nnav.customize = Customize.NowPlaying } }
    }
}

@Composable
private fun produceSleep(): androidx.compose.runtime.State<Int> {
    val s = remember { mutableIntStateOf(PowerMgmt.sleepTimerSeconds) }
    LaunchedEffect(Unit) { while (true) { s.intValue = PowerMgmt.sleepTimerSeconds; delay(1000) } }
    return s
}

/** Previous or Next: a tap skips; holding calls [onHold] again and again, then [onRelease]. TalkBack only taps: it seeks with the bar. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SkipButton(icon: ImageVector, label: String, onHold: () -> Unit, onRelease: () -> Unit, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    var holding by remember { mutableStateOf(false) }
    val hold by rememberUpdatedState(onHold)
    val release by rememberUpdatedState(onRelease)
    LaunchedEffect(holding, pressed) {
        if (!holding) return@LaunchedEffect
        if (!pressed) { holding = false; release(); return@LaunchedEffect }
        while (true) { hold(); delay(HoldSeek.REPEAT_MS) }
    }
    Box(
        Modifier.clearAndSetSemantics { role = Role.Button; contentDescription = label; onClick { onClick(); true } }
            .size(56.dp).clip(CircleShape)
            .combinedClickable(source, LocalIndication.current, onLongClick = { holding = true }, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(32.dp)) }
}

/** Shuffle or Repeat: a tap steps it; holding it offers every value of the setting [cfg], then calls [picked]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Toggle(icon: ImageVector, label: String, on: Boolean, store: SettingsStore, cfg: String, picked: () -> Unit = {}, onClick: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val setting = store.catalog.byCfg[cfg]
    Box(
        Modifier.size(48.dp).clip(CircleShape)
            .combinedClickable(role = Role.Button, onLongClickLabel = setting?.title, onLongClick = buzzing { menu = true }, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (menu && setting != null) MenuSheet({ menu = false }) {
        Text(setting.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 8.dp))
        val current = store.int(setting)
        for ((value, name) in setting.labels) Row(
            Modifier.fillMaxWidth().selectable(value == current, role = Role.RadioButton) { menu = false; store.set(setting, value); picked() }
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(value == current, null)
            Spacer(Modifier.size(16.dp))
            Text(name.trim(), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** One of Now Playing's bottom buttons, by its [name] in Now Playing Buttons (Customize); [on] is null for one that isn't a switch. */
class Extra(val name: String, val icon: ImageVector, val label: String, val on: Boolean? = null, val onClick: () -> Unit)

/** All of Now Playing's bottom buttons, shown or not: the ones hidden are in its ⋮ menu (TrackMenuSheet). */
@Composable
fun nowPlayingExtras(controller: MediaController?, nnav: NativeNav): List<Extra> {
    val ctx = LocalContext.current
    val store = remember { SettingsStore.get(ctx) }
    val rating = rememberSettingsRevision(store).let { Rater.ratingMode(store) }
    val sleepLeft by produceSleep()
    return listOf(
        Extra("queue", NIcons.Queue, tr(R.string.native_queue)) { nnav.queue = true },
        Extra("sound", NIcons.Sound, tr(R.string.native_sound)) { nnav.openSettings("sound") },
        Extra("sleep", NIcons.Moon, if (sleepLeft > 0) formatTime(sleepLeft * 1000L) else tr(R.string.native_sleep),
            sleepLeft > 0 || PowerMgmt.stopAfterTrack) { nnav.sleepSheet = true },
        Extra("lyrics", NIcons.Lyrics, tr(R.string.native_lyrics), nnav.lyrics) { nnav.lyrics = !nnav.lyrics },
        Extra("rate", NIcons.Star, tr(R.string.native_rate_mode), rating) {
            store.catalog.byCfg[FolkboxSettings.RATING_MODE]?.let { store.set(it, if (rating) 0 else 1) }
        },
        Extra("bookmark", NIcons.Bookmark, tr(R.string.native_bookmark)) {
            controller?.sendCustomCommand(SessionCommand(PlaybackService.CMD_BOOKMARK_CREATE, Bundle.EMPTY), Bundle.EMPTY)
        },
    )
}

private val EXTRA_PAD = 6.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExtraButton(e: Extra, showLabel: Boolean, onHold: () -> Unit) {
    val say = rememberSay()
    val state = e.on?.let { if (it) say.on else say.off }
    Column(
        Modifier.clip(RoundedCornerShape(12.dp)).combinedClickable(role = Role.Button, onLongClickLabel = tr(R.string.native_customize), onLongClick = buzzing(onHold), onClick = e.onClick)
            .semantics { if (state != null) stateDescription = state }
            .padding(horizontal = EXTRA_PAD, vertical = if (showLabel) 6.dp else 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val tint = if (e.on == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        Icon(e.icon, if (showLabel) null else e.label, tint = tint)
        if (showLabel) Text(e.label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
    }
}

/** "FLAC · 44.1 kHz · 912 kbps", from the engine for the playing track. */
@Composable
private fun FormatLine(item: MediaItem, playing: Boolean) {
    var text by remember(item.mediaId) { mutableStateOf("") }
    // Paused since the app started, the engine has no track to ask about until play is pressed.
    LaunchedEffect(item.mediaId, playing) {
        repeat(5) {
            val info = runCatching { llm.slop.folkbox.Engine.trackInfo() }.getOrNull()
            if (info != null && info.codec.isNotEmpty()) {
                text = listOfNotNull(
                    info.codec.uppercase(),
                    info.frequency.takeIf { it > 0 }?.let { "%.1f kHz".format(it / 1000.0).replace(".0 ", " ") },
                    info.bitrate.takeIf { it > 0 }?.let { "$it kbps" },
                ).joinToString(" · ")
                return@LaunchedEffect
            }
            delay(400)
        }
    }
    if (text.isNotEmpty()) Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp))
}

/** Five stars: the database rating (Rockbox's 0-10, two per star). Tap the lit star again to clear. */
@Composable
internal fun Stars(item: MediaItem) {
    val ctx = LocalContext.current
    @Suppress("UNUSED_VARIABLE") val rev = TagDb.statsRevision
    val track = TagDb.track(item.mediaId)
    if (track == null) return
    val stars = (TagDb.statsOf(track.id).rating + 1) / 2
    Row(Modifier.padding(top = 4.dp)) {
        for (n in 1..5) {
            IconButton(onClick = { TagDb.setRating(ctx, track.id, if (n == stars) 0 else n * 2) }, modifier = Modifier.size(36.dp).semantics { selected = n == stars }) {
                Icon(if (n <= stars) NIcons.StarFilled else NIcons.Star, tr(R.string.native_rate, n), Modifier.size(22.dp),
                    tint = if (n <= stars) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * Rating Mode's keys, in the stars' place: one per rating from 1 to 5 stars in the Rater
 * layout's colours, and Undo. They rate through [Rater], so Next Track After Rating, Skip
 * Rated Tracks, Undo and the changelog export work as on the Rater layout. Tapping the lit
 * key keeps the rating (the stars' tap-again-to-clear would be easy to hit going fast).
 */
@Composable
private fun RatingKeys(controller: MediaController?, item: MediaItem, compact: Boolean) {
    val ctx = LocalContext.current
    @Suppress("UNUSED_VARIABLE") val rev = TagDb.statsRevision
    LaunchedEffect(item.mediaId) { Rater.message = null }
    val inDb = TagDb.track(item.mediaId) != null
    val stars = Rater.stars(TagDb.statsOf(item.mediaId).rating)
    val undo: @Composable (Modifier) -> Unit = { m ->
        TextButton(onClick = { controller?.let { Rater.undoLast(ctx, it) } }, enabled = Rater.undoCount > 0, modifier = m) {
            Text(tr(R.string.plugins_rater_undo), maxLines = 1)
        }
    }
    // Landscape: shorter keys with Undo beside them, and a line under them only for a note.
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            for (n in 1..5) {
                val word = Rater.StarWords[n - 1].let { if (it == 0) "" else tr(it) }
                val label = tr(R.string.native_rate, n)
                Surface(
                    onClick = { controller?.let { Rater.rate(ctx, it, n) } },
                    enabled = inDb,
                    modifier = Modifier.weight(1f).height(if (compact) 52.dp else 60.dp).semantics { selected = stars == n; contentDescription = label },
                    shape = RoundedCornerShape(12.dp),
                    color = if (inDb) Rater.StarColors[n - 1] else MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = if (inDb) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    border = if (stars == n) BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface) else null,
                ) {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$n", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        if (word.isNotEmpty()) Text(word, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }
            if (compact) undo(Modifier)
        }
        val note = when {
            Rater.exportFailed -> tr(R.string.plugins_rater_export_failed, TagDb.CHANGELOG)
            !inDb -> tr(R.string.plugins_rater_cant_rate, updateNow(ctx))
            else -> Rater.message?.let { tr(it, updateNow(ctx)) }
        }
        val line = note ?: if (stars == 0 && !compact) tr(R.string.plugins_rater_unrated) else null
        if (line != null || !compact) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(line.orEmpty(), Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.labelMedium,
                color = if (note != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            if (!compact) undo(Modifier)
        }
    }
}

/** The lyrics, in the cover's place: the .lrc or tag lyrics lrcplayer would find, the current line lit. */
@Composable
private fun LyricsPane(item: MediaItem, ps: PlayState, controller: MediaController?) {
    val ctx = LocalContext.current
    var lyrics by remember(item.mediaId) { mutableStateOf<Lrc.Lyrics?>(null) }
    var loaded by remember(item.mediaId) { mutableStateOf(false) }
    LaunchedEffect(item.mediaId) {
        val uri = item.requestMetadata.mediaUri
        lyrics = if (uri == null) null else runCatching {
            findLyrics(ctx, uri, item.mediaMetadata.title?.toString(), LrcPrefs(File(ctx.filesDir, "lrcplayer.cfg")))
        }.getOrNull()
        loaded = true
    }
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainer), contentAlignment = Alignment.Center) {
        val l = lyrics
        when {
            !loaded -> {}
            l == null || l.lines.isEmpty() -> Text(tr(R.string.native_no_lyrics), color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> {
                val current = if (!l.synced) -1 else l.lines.indices.lastOrNull { l.timeOf(it, ps.durationMs) <= ps.positionMs } ?: -1
                val list = rememberLazyListState()
                LaunchedEffect(current) { if (current >= 0) list.animateScrollToItem((current - 2).coerceAtLeast(0)) }
                LazyColumn(state = list, modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
                    itemsIndexed(l.lines) { i, line ->
                        val on = i == current
                        Text(
                            line.text.ifBlank { "♪" },
                            style = if (on) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                            fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                            color = if (on || !l.synced) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                                .clickable(enabled = l.synced) { controller?.seekTo(l.timeOf(i, ps.durationMs)) }
                                .padding(vertical = 6.dp),
                        )
                    }
                    // Online lyrics name their source (Online Info).
                    if (l.source != null) item {
                        Text(tr(R.string.online_lyrics_lrclib), style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp))
                    }
                }
            }
        }
    }
}

/** The sleep timer: off, a number of minutes, or the end of this track (Folkbox's Stop After This Track). */
@Composable
private fun SleepSheet(onDismiss: () -> Unit) {
    val left by produceSleep()
    MenuSheet(onDismiss) {
        Column {
            Text(tr(R.string.native_sleep_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp))
            if (left > 0) Text(tr(R.string.native_sleep_left, formatTime(left * 1000L)), color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
            Spacer(Modifier.height(8.dp))
            val endOfTrack = PowerMgmt.stopAfterTrack
            if (left > 0 || endOfTrack) SheetRow(NIcons.Close, tr(R.string.native_sleep_off)) { PowerMgmt.setSleepTimer(0); onDismiss() }
            SheetRow(if (endOfTrack) NIcons.Check else NIcons.Moon, tr(R.string.native_sleep_end_of_track)) {
                PowerMgmt.setStopAfterTrack(true); onDismiss()
            }
            for (m in listOf(5, 10, 15, 30, 45, 60, 90, 120)) {
                SheetRow(NIcons.Moon, tr(R.string.native_sleep_minutes, m)) { PowerMgmt.setSleepTimer(m); onDismiss() }
            }
        }
    }
}

@Composable
fun SheetRow(icon: ImageVector, text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val c = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        Icon(icon, null, tint = c)
        Spacer(Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = c)
    }
}

/**
 * The cover's gestures, as on Classic's While Playing Screen and switched by the same settings:
 * swipe sideways for the next or previous track, up for the queue, double-tap to play or pause,
 * hold for the track menu. Swiping down closes Now Playing. The cover follows the finger.
 */
@Composable
private fun Modifier.artGestures(controller: MediaController?, nnav: NativeNav, item: MediaItem, ps: PlayState, slide: NowPlayingSlide, tags: Tags): Modifier {
    val ctx = LocalContext.current
    val store = remember { SettingsStore.get(ctx) }
    val rev = rememberSettingsRevision(store)
    fun on(cfg: String) = store.int(cfg) != 0
    val ways = remember(rev) {
        setOfNotNull(DragWay.DOWN, DragWay.SIDE.takeIf { on(FolkboxSettings.SWIPE_TRACKS) }, DragWay.UP.takeIf { on(FolkboxSettings.SWIPE_PLAYLIST) })
    }
    val doubleTap = remember(rev) { on(FolkboxSettings.DOUBLE_TAP) }
    val longPress = remember(rev) { on(FolkboxSettings.LONG_PRESS) }
    val haptics = rememberHaptics()
    val playing = ps.playing
    val index = ps.index
    val skip = rememberSkipSwipe(controller, item.mediaId to index, tags)
    val done = rememberDragDone()
    // Outside the taps, so a press held long enough for the track menu isn't dragged as well.
    return this
        .drags(ways,
            onMove = { way, d -> when (way) { DragWay.SIDE -> skip.drag(d.x); DragWay.DOWN -> slide.drag(d.y); DragWay.UP -> {} } },
            onEnd = { way, d, v ->
                when (way) {
                    DragWay.SIDE -> skip.release(d.x, v.x)
                    DragWay.DOWN -> slide.release(done(d.y, v.y), v.y)
                    DragWay.UP -> if (done(-d.y, -v.y)) { haptics.press(); nnav.queue = true }
                }
            },
            onCancel = { way -> when (way) { DragWay.SIDE -> skip.back(); DragWay.DOWN -> slide.release(false); DragWay.UP -> {} } })
        .pointerInput(doubleTap, longPress, playing, item.mediaId, index, controller) {
            detectTapGestures(
                onDoubleTap = if (doubleTap) ({ haptics.press(); controller?.let { if (playing) it.pause() else it.play() } }) else null,
                onLongPress = if (longPress) ({ haptics.press(); nnav.trackMenu = TrackRef(item, index) }) else null,
            )
        }
        .skipping(skip)
}
