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

import androidx.compose.ui.graphics.graphicsLayer
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.session.MediaController
import llm.slop.folkbox.R
import llm.slop.folkbox.tr
import llm.slop.folkbox.ui.BrowserState
import llm.slop.folkbox.ui.DatabaseState

private val Tab.icon: ImageVector get() = when (this) {
    Tab.Home -> NIcons.Home
    Tab.Library -> NIcons.Library
    Tab.Files -> NIcons.Folder
    Tab.Search -> NIcons.Search
}

private val Tab.label: String get() = tr(when (this) {
    Tab.Home -> R.string.native_tab_home
    Tab.Library -> R.string.native_tab_library
    Tab.Files -> R.string.native_tab_files
    Tab.Search -> R.string.native_tab_search
})

/**
 * The Native interface: four tabs (a bottom bar on phones, a rail on wide screens), the
 * mini-player above them, and Now Playing, Settings and Classic screens over them.
 * See docs/native-ui-plan.md.
 */
@Composable
fun NativeApp(
    controller: MediaController?,
    nnav: NativeNav,
    browser: BrowserState,
    database: DatabaseState,
    pickRoot: () -> Unit,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val ps = rememberPlayState(controller)
    val themeStore = androidx.compose.runtime.remember { llm.slop.folkbox.SettingsStore.get(ctx) }
    val albumColours = rememberSettingsRevision(themeStore).let { themeStore.int(llm.slop.folkbox.FolkboxSettings.COLOURS) == NativeColours.ALBUM }
    // Colours: Album follows the playing cover everywhere, so read it here (Now Playing shares the read).
    val cover = rememberTags(if (albumColours) ps.item else null).art
    val slide = rememberNowPlayingSlide(nnav)
    val swipesOn = rememberSettingsRevision(themeStore).let { themeStore.int(llm.slop.folkbox.FolkboxSettings.SWIPE_SONGS) != 0 }
    val songSwipes = remember(swipesOn, controller) {
        SongSwipes(swipesOn) { item, next -> controller?.let { queueSong(it, nnav, item, next) } }
    }
    val songRows = rememberSettingsRevision(themeStore).let {
        SongRows(themeStore.int(llm.slop.folkbox.FolkboxSettings.SONG_LINE), themeStore.int(llm.slop.folkbox.FolkboxSettings.SONG_RIGHT),
            compact = themeStore.int(llm.slop.folkbox.FolkboxSettings.LIST_ROWS) != 0)
    }
    // Back ends up at the start tab, also once it's changed; MainActivity opens the app there.
    nnav.startTab = startTab(themeStore)
    NativeTheme(cover, tracksArt = true) {
      androidx.compose.runtime.CompositionLocalProvider(LocalSongRows provides songRows, LocalSongSwipes provides songSwipes) {
        BackHandler(nnav.canBack) { nnav.back() }
        // Inside Files, Back goes up a folder before it leaves the tab.
        val noLayer = !nnav.nowPlaying && nnav.settings == null && nnav.customize == null && nnav.classic == null && nnav.trackMenu == null && nnav.groupMenu == null && nnav.info == null &&
            nnav.confirm == null && !nnav.queue && nnav.page == null
        BackHandler(noLayer && nnav.tab == Tab.Files && browser.path.size > 1) { browser.path.removeAt(browser.path.lastIndex) }

        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val wide = maxWidth >= 600.dp
                if (wide) {
                    Row(Modifier.fillMaxSize()) {
                        NavigationRail(
                            header = {
                                IconButton(onClick = { nnav.openSettings() }) { Icon(NIcons.Gear, tr(R.string.native_settings)) }
                            },
                            windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical),
                        ) {
                            Spacer(Modifier.weight(1f))
                            for (t in Tab.entries) NavigationRailItem(
                                selected = nnav.tab == t,
                                onClick = { nnav.select(t) },
                                icon = { Icon(t.icon, null) },
                                label = { Text(t.label) },
                            )
                            Spacer(Modifier.weight(1f))
                        }
                        Column(Modifier.weight(1f).fillMaxHeight()) {
                            Box(Modifier.weight(1f).fillMaxWidth()
                                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End))) {
                                TabContent(controller, nnav, browser, database, pickRoot, ps)
                                nnav.undo?.let { UndoBar(it, Modifier.align(Alignment.BottomCenter)) { nnav.undo = null } }
                            }
                            MiniPlayer(controller, nnav, ps, slide)
                            Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)))
                        }
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f).fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
                            TabContent(controller, nnav, browser, database, pickRoot, ps)
                            nnav.undo?.let { UndoBar(it, Modifier.align(Alignment.BottomCenter)) { nnav.undo = null } }
                        }
                        MiniPlayer(controller, nnav, ps, slide)
                        NavigationBar {
                            for (t in Tab.entries) NavigationBarItem(
                                selected = nnav.tab == t,
                                onClick = { nnav.select(t) },
                                icon = { Icon(t.icon, null) },
                                label = { Text(t.label) },
                            )
                        }
                    }
                }
            }

            if (nnav.nowPlaying || slide.visible) Box(Modifier.fillMaxSize().graphicsLayer {
                slide.height = size.height.coerceAtLeast(1f)
                translationY = (1f - slide.position) * size.height
                // Its edge shows against tabs of the same colour while it moves.
                shadowElevation = if (slide.position < 1f) 12.dp.toPx() else 0f
            }) { NowPlayingScreen(controller, nnav, browser, ps, slide) }
            if (nnav.settings != null) NativeSettingsScreen(nnav, pickRoot)
            nnav.customize?.let { CustomizeScreen(nnav, it) }
            nnav.classic?.let { ClassicHost(it, controller, nnav, browser, database, pickRoot) }
            nnav.info?.let { NativeInfoScreen(it, nnav) }
            if (nnav.queue) QueueSheet(controller, nnav, ps)
            nnav.trackMenu?.let { TrackMenuSheet(it, controller, nnav, browser) }
            nnav.groupMenu?.let { GroupMenuSheet(it, controller, nnav, browser) }
            nnav.confirm?.let { (text, yes) ->
                AlertDialog(
                    onDismissRequest = { nnav.confirm = null },
                    text = { Text(text) },
                    confirmButton = { TextButton(onClick = { nnav.confirm = null; yes() }) { Text(tr(R.string.native_ok)) } },
                    dismissButton = { TextButton(onClick = { nnav.confirm = null }) { Text(tr(R.string.native_cancel)) } },
                )
            }
        }
      }
    }
}

@Composable
private fun TabContent(
    controller: MediaController?,
    nnav: NativeNav,
    browser: BrowserState,
    database: DatabaseState,
    pickRoot: () -> Unit,
    ps: PlayState,
) {
    @Suppress("UNUSED_PARAMETER") val unused = database
    // Tabs and the pages under the open one keep their scroll places; a closed page's is dropped.
    val places = rememberSaveableStateHolder()
    val open = Tab.entries.flatMap { nnav.placeKeys(it) }
    val kept = remember { mutableSetOf<String>() }
    LaunchedEffect(open) {
        (kept - open.toSet()).forEach { places.removeState(it) }
        kept.retainAll(open.toSet())
        kept += open
    }
    places.SaveableStateProvider(nnav.placeKeys(nnav.tab).last()) {
        val page = nnav.page
        if (page != null) LibraryPage(page, controller, nnav)
        else when (nnav.tab) {
            Tab.Home -> HomeScreen(controller, nnav, browser, pickRoot, ps)
            Tab.Library -> LibraryScreen(controller, nnav, pickRoot)
            Tab.Files -> FilesScreen(controller, nnav, browser, pickRoot)
            Tab.Search -> SearchScreen(controller, nnav, browser, pickRoot)
        }
    }
}

/** What's playing, above the tabs: tap or swipe up for Now Playing, swipe sideways to change track (Swipe Art). */
@Composable
private fun MiniPlayer(controller: MediaController?, nnav: NativeNav, ps: PlayState, slide: NowPlayingSlide) {
    val item = ps.item ?: return
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val tags = rememberTags(item, withArt = false)
    val store = remember { llm.slop.folkbox.SettingsStore.get(ctx) }
    val swipeTracks = rememberSettingsRevision(store).let { store.int(llm.slop.folkbox.FolkboxSettings.SWIPE_TRACKS) != 0 }
    val skip = rememberSkipSwipe(controller, item.mediaId to ps.index, tags)
    val done = rememberDragDone()
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().drags(
        // Sideways is taken with the setting off too, so it doesn't end as a tap.
        setOf(DragWay.UP, DragWay.SIDE),
        onMove = { way, d -> if (way == DragWay.UP) slide.drag(d.y) else if (swipeTracks) skip.drag(d.x) },
        onEnd = { way, d, v -> if (way == DragWay.SIDE) { if (swipeTracks) skip.release(d.x, v.x) } else slide.release(done(-d.y, -v.y), v.y) },
        onCancel = { way -> if (way == DragWay.SIDE) skip.back() else slide.release(false) },
    )) {
        Column {
            Row(
                Modifier.fillMaxWidth().clickable { nnav.openNowPlaying() }.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(Modifier.weight(1f).skipping(skip), verticalAlignment = Alignment.CenterVertically) {
                ItemCover(item, 44.dp, 8.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(ps.titleOf(item, tags), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                    val artist = ps.artistOf(item, tags)
                    if (artist.isNotEmpty()) Text(artist, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                }
                IconButton(onClick = { controller?.let { if (ps.playing) it.pause() else it.play() } }) {
                    Icon(if (ps.playing) NIcons.Pause else NIcons.Play, tr(if (ps.playing) R.string.native_pause else R.string.native_play))
                }
                IconButton(onClick = { controller?.let { NativeSkip.go(ctx, it, forward = true) } }) {
                    Icon(NIcons.Next, tr(R.string.native_next))
                }
            }
            LinearProgressIndicator(
                progress = { ps.fraction },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                drawStopIndicator = {},
            )
        }
    }
}

/** Start Tab, as a tab. */
fun startTab(store: llm.slop.folkbox.SettingsStore): Tab = Tab.entries.getOrElse(store.int(llm.slop.folkbox.FolkboxSettings.START_TAB)) { Tab.Home }

/** The way to Settings on each tab's own bar; wide screens have it on the rail. */
@Composable
fun SettingsAction(nnav: NativeNav) {
    if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 600)
        IconButton(onClick = { nnav.openSettings() }) { Icon(NIcons.Gear, tr(R.string.native_settings)) }
}

/** A thin rule under a header. */
@Composable
fun Rule(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
}
