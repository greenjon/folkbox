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

import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.session.MediaController
import llm.slop.folkbox.R
import llm.slop.folkbox.tr
import llm.slop.folkbox.ui.Screen
import llm.slop.folkbox.ui.db.TagDb
import llm.slop.folkbox.ui.db.Track

/** One album in the library: its tracks in disc and track order. */
class Album(val artist: String, val name: String, val tracks: List<Track>) {
    val first: Track get() = tracks.first()
    val year: Int get() = tracks.maxOfOrNull { it.year } ?: 0
    val lengthMs: Long get() = tracks.sumOf { it.lengthMs }
}

private fun Track.albumArtistOrArtist() = albumArtist.ifEmpty { artist }
private val trackOrder = compareBy<Track>({ it.discNum }, { it.trackNum }, { it.name.lowercase() })

/** What albums and artists, and songs, are sorted by; the fast scroller's letters come from it too. */
internal fun nameKey(name: String) = name.lowercase().removePrefix("the ")
internal fun songKey(t: Track) = t.title.ifEmpty { t.name }.lowercase()

/** The library's lists, worked out once per database load. */
class LibraryIndex(val tracks: List<Track>) {
    val albums: List<Album> by lazy {
        tracks.filter { it.album.isNotEmpty() }
            .groupBy { it.albumArtistOrArtist().lowercase() to it.album.lowercase() }
            .map { (_, ts) -> Album(ts.first().albumArtistOrArtist(), ts.first().album, ts.sortedWith(trackOrder)) }
            .sortedBy { nameKey(it.name) }
    }
    val artists: List<Pair<String, Int>> by lazy {
        tracks.groupBy { it.albumArtistOrArtist() }.filterKeys { it.isNotEmpty() }
            .map { (k, v) -> k to v.size }.sortedBy { nameKey(it.first) }
    }
    val songs: List<Track> by lazy { tracks.sortedBy { songKey(it) } }

    /** An artist's songs (as album artist or artist), by album, disc and track. */
    fun artistTracks(name: String): List<Track> =
        tracks.filter { it.albumArtistOrArtist() == name || it.artist == name }
            .sortedWith(compareBy({ it.album.lowercase() }, { it.discNum }, { it.trackNum }))

    fun values(kind: TrackList): List<Pair<String, Int>> = when (kind) {
        TrackList.Genre -> tracks.groupBy { it.genre }.filterKeys { it.isNotEmpty() }.map { (k, v) -> k to v.size }.sortedBy { it.first.lowercase() }
        TrackList.Composer -> tracks.groupBy { it.composer }.filterKeys { it.isNotEmpty() }.map { (k, v) -> k to v.size }.sortedBy { it.first.lowercase() }
        TrackList.Year -> tracks.groupBy { it.year }.filterKeys { it > 0 }.map { (k, v) -> k.toString() to v.size }.sortedByDescending { it.first }
        else -> emptyList()
    }

    private val albumOrder = compareBy<Track>({ it.albumArtistOrArtist().lowercase() }, { it.album.lowercase() }, { it.discNum }, { it.trackNum })

    fun tracks(kind: TrackList, value: String): List<Track> = when (kind) {
        TrackList.Genre -> tracks.filter { it.genre == value }.sortedWith(albumOrder)
        TrackList.Composer -> tracks.filter { it.composer == value }.sortedWith(compareBy({ it.album.lowercase() }, { it.discNum }, { it.trackNum }))
        TrackList.Year -> tracks.filter { it.year.toString() == value }.sortedWith(albumOrder)
        TrackList.TopRated -> tracks.filter { TagDb.statsOf(it.id).rating > 0 }.sortedByDescending { TagDb.statsOf(it.id).rating }.take(200)
        // Every unrated track in album order (not capped like the others): what's left to rate.
        TrackList.Unrated -> tracks.filter { TagDb.statsOf(it.id).rating == 0 }.sortedWith(albumOrder)
        TrackList.MostPlayed -> tracks.filter { TagDb.statsOf(it.id).playcount > 0 }.sortedByDescending { TagDb.statsOf(it.id).playcount }.take(200)
        TrackList.RecentlyPlayed -> tracks.filter { TagDb.statsOf(it.id).lastplayed > 0 }.sortedByDescending { TagDb.statsOf(it.id).lastplayed }.take(200)
        TrackList.RecentlyAdded -> tracks.sortedByDescending { it.modified }.take(200)
    }

    fun album(artist: String, name: String): Album? =
        albums.firstOrNull { it.artist.equals(artist, true) && it.name.equals(name, true) }
            ?: albums.firstOrNull { it.name.equals(name, true) }
}

/** The group menu for an artist's songs. */
fun artistGroup(lib: LibraryIndex, name: String): GroupRef {
    val ts = lib.artistTracks(name)
    return GroupRef.of(ts, name, "", NIcons.Person)
}

/** The group menu for a genre's, composer's or year's songs. */
fun valueGroup(lib: LibraryIndex, kind: TrackList, value: String): GroupRef =
    GroupRef.of(lib.tracks(kind, value), value, "", when (kind) { TrackList.Year -> NIcons.Clock; TrackList.Composer -> NIcons.Note; else -> NIcons.EqBars })

/** A menu button for a page's top bar. */
@Composable
fun MoreAction(onClick: () -> Unit) {
    androidx.compose.material3.IconButton(onClick = onClick) { androidx.compose.material3.Icon(NIcons.More, tr(R.string.native_more_options)) }
}

@Composable
fun rememberLibrary(): LibraryIndex {
    val tracks = TagDb.tracks
    return remember(tracks) { LibraryIndex(tracks) }
}

/** The Library's lists; [cfg] names one in Library Lists (Customize). */
internal enum class Chip(val cfg: String, val label: Int) {
    Albums("albums", R.string.native_albums), Artists("artists", R.string.native_artists), Songs("songs", R.string.native_songs),
    Genres("genres", R.string.native_genres), Composers("composers", R.string.native_composers), Years("years", R.string.native_years),
    Playlists("playlists", R.string.native_playlists), TopRated("top rated", R.string.native_top_rated), Unrated("unrated", R.string.native_unrated),
    MostPlayed("most played", R.string.native_most_played), Smart("smart", R.string.native_smart),
}

/** The Library tab: chips choose the list (Albums, Artists, Songs, ...). Built from the database. */
@Composable
fun LibraryScreen(controller: MediaController?, nnav: NativeNav, pickRoot: () -> Unit) {
    val lib = rememberLibrary()
    val store = llm.slop.folkbox.SettingsStore.get(LocalContext.current)
    val rev = rememberSettingsRevision(store)
    val chips = remember(rev) { Customize.Library.shown(store).mapNotNull { n -> Chip.entries.firstOrNull { it.cfg == n } } }
    // The open list may have been hidden; Playlists isn't a list here but opens a Classic screen.
    val chip = chips.firstOrNull { it.cfg == nnav.libraryChip } ?: chips.firstOrNull { it != Chip.Playlists } ?: Chip.Albums
    Column(Modifier.fillMaxSize()) {
        NTopBar(tr(R.string.native_tab_library)) { SettingsAction(nnav) }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (c in chips) FilterChip(
                modifier = Modifier.onHold { nnav.customize = Customize.Library },
                selected = c == chip,
                onClick = {
                    if (c == Chip.Playlists) nnav.classic = ClassicRequest(Screen.Playlists)
                    else nnav.libraryChip = c.cfg
                },
                label = { Text(tr(c.label)) },
            )
        }
        if (lib.tracks.isEmpty()) { NoDatabase(pickRoot); return@Column }
        @Suppress("UNUSED_VARIABLE") val statsRev = TagDb.statsRevision
        // Each list keeps its own place while another is shown.
        rememberSaveableStateHolder().SaveableStateProvider(chip.name) { when (chip) {
            Chip.Albums -> AlbumGrid(lib.albums, nnav)
            Chip.Artists -> LetterList({ i -> lib.artists.getOrNull(i)?.let { nameKey(it.first) } }) {
                items(lib.artists, key = { it.first }) { (name, n) ->
                    IconRow(NIcons.Person, name, llm.slop.folkbox.SlopText.plural(R.plurals.native_song_count, n), onClick = { nnav.push(NPage.Artist(name)) },
                        onLongClick = { nnav.groupMenu = artistGroup(lib, name) })
                }
            }
            Chip.Songs -> TrackList(lib.songs, controller, nnav, header = null, letters = true)
            Chip.Genres, Chip.Composers, Chip.Years -> {
                val kind = when (chip) { Chip.Genres -> TrackList.Genre; Chip.Composers -> TrackList.Composer; else -> TrackList.Year }
                val values = remember(lib, kind) { lib.values(kind) }
                LetterList({ i -> values.getOrNull(i)?.first?.lowercase()?.takeIf { kind != TrackList.Year } }) {
                    items(values, key = { it.first }) { (v, n) ->
                        IconRow(when (kind) { TrackList.Year -> NIcons.Clock; TrackList.Composer -> NIcons.Note; else -> NIcons.EqBars },
                            v, llm.slop.folkbox.SlopText.plural(R.plurals.native_song_count, n), onClick = { nnav.push(NPage.Tracks(kind, v)) },
                            onLongClick = { nnav.groupMenu = valueGroup(lib, kind, v) })
                    }
                }
            }
            Chip.TopRated -> TrackList(remember(lib, statsRev) { lib.tracks(TrackList.TopRated, "") }, controller, nnav, header = null)
            Chip.Unrated -> {
                val unrated = remember(lib, statsRev) { lib.tracks(TrackList.Unrated, "") }
                TrackList(unrated, controller, nnav, header = if (unrated.isEmpty()) null else ({
                    Text(llm.slop.folkbox.SlopText.plural(R.plurals.native_song_count, unrated.size), Modifier.padding(start = 16.dp, top = 12.dp),
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }))
            }
            Chip.MostPlayed -> TrackList(remember(lib, statsRev) { lib.tracks(TrackList.MostPlayed, "") }, controller, nnav, header = null,
                trailing = { llm.slop.folkbox.SlopText.plural(R.plurals.native_plays, TagDb.statsOf(it.id).playcount) })
            Chip.Smart -> SmartList(nnav)
            Chip.Playlists -> {}
        } }
    }
}

/** A list with a fast scroller; [key] is what the item at an index is sorted by, or null for a list not by name. */
@Composable
private fun LetterList(key: (Int) -> String?, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    val state = rememberLazyListState()
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state = state, content = content)
        if (key(0) != null) FastScroller(state) { scrollLetter(key(it).orEmpty()) }
    }
}

/** Album Cover Size's choices, as the narrowest a cover may be: about three, two and one across on a phone. */
private val GRID_CELLS = listOf(104.dp, 150.dp, 240.dp)

@Composable
private fun AlbumGrid(albums: List<Album>, nnav: NativeNav) {
    if (albums.isEmpty()) { EmptyState(NIcons.Disc, tr(R.string.native_nothing_here)); return }
    val store = llm.slop.folkbox.SettingsStore.get(LocalContext.current)
    val rev = rememberSettingsRevision(store)
    val size = remember(rev) { store.int(llm.slop.folkbox.FolkboxSettings.GRID_SIZE).coerceIn(GRID_CELLS.indices) }
    val haptics = llm.slop.folkbox.ui.rememberHaptics()
    val state = rememberLazyGridState()
    Box(Modifier.fillMaxSize()) {
    LazyVerticalGrid(
        state = state,
        columns = GridCells.Adaptive(GRID_CELLS[size]),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize().pinchSize(size, GRID_CELLS.size) { to ->
            haptics.tick()
            store.catalog.byCfg[llm.slop.folkbox.FolkboxSettings.GRID_SIZE]?.let { store.set(it, to) }
        },
    ) {
        items(albums, key = { it.artist + "\u0000" + it.name }) { a ->
            AlbumTile(a, null, { nnav.groupMenu = GroupRef.album(a) }, large = size == GRID_CELLS.lastIndex) { nnav.push(NPage.Album(a.artist, a.name)) }
        }
    }
    FastScroller(state) { i -> scrollLetter(albums.getOrNull(i)?.let { nameKey(it.name) }.orEmpty()) }
    }
}

/** A cover with the album and artist under it. [width] null fills the grid cell. A long press opens [onLongClick] (the group menu). */
@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun AlbumTile(a: Album, width: Dp?, onLongClick: (() -> Unit)? = null, large: Boolean = false, onClick: () -> Unit) {
    val m = if (width != null) Modifier.width(width) else Modifier.fillMaxWidth()
    Column(m.clip(RoundedCornerShape(12.dp)).combinedClickable(onClick = onClick, onLongClick = buzzing(onLongClick))) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
            CoverFill(a.first, large)
        }
        Spacer(Modifier.height(6.dp))
        Text(a.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(a.artist.ifEmpty { tr(R.string.native_unknown_artist) }, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A database track's cover filling its box; [large] reads it sharp enough for a phone's whole width. */
@Composable
fun CoverFill(track: Track, large: Boolean = false) {
    val ctx = LocalContext.current
    val key = track.coverKey().let { if (large) Thumbs.largeKey(it) else it }
    val art = androidx.compose.runtime.produceState(Thumbs.cached(key), key) {
        value = Thumbs.load(ctx, key, large) { track.toItem(ctx) }
    }
    FillCover(art.value, 12.dp)
}

/** A list of tracks with Play and Shuffle above it; tapping one plays the list from there. [letters]: sorted by title, with a fast scroller. */
@Composable
internal fun TrackList(
    tracks: List<Track>,
    controller: MediaController?,
    nnav: NativeNav,
    header: (@Composable () -> Unit)?,
    numbered: Boolean = false,
    trailing: ((Track) -> String)? = null,
    letters: Boolean = false,
) {
    val ctx = LocalContext.current
    if (tracks.isEmpty() && header == null) { EmptyState(NIcons.Note, tr(R.string.native_nothing_here)); return }
    val state = rememberLazyListState()
    Box(Modifier.fillMaxSize()) {
    LazyColumn(Modifier.fillMaxSize(), state = state) {
        if (header != null) item { header() }
        item { PlayShuffle(onPlay = { play(ctx, nnav, controller, tracks.toStartItems(ctx)) }, onShuffle = { play(ctx, nnav, controller, tracks.toStartItems(ctx), shuffle = true) }) }
        itemsIndexed(tracks, key = { _, t -> t.id }) { i, t ->
            TrackRow(t, onClick = { play(ctx, nnav, controller, tracks.toStartItems(ctx), start = i) },
                onMore = { t.toItem(ctx)?.let { nnav.trackMenu = TrackRef(it) } },
                showCover = !numbered, number = numbered, trailing = trailing?.invoke(t).orEmpty())
        }
    }
    // By title: the buttons above the songs are one item more.
    if (letters) FastScroller(state) { i -> scrollLetter(tracks.getOrNull((i - 1).coerceAtLeast(0))?.let { songKey(it) }.orEmpty()) }
    }
}

/** A page pushed over a tab: an album, an artist, or a list of tracks. */
@Composable
fun LibraryPage(page: NPage, controller: MediaController?, nnav: NativeNav) {
    val lib = rememberLibrary()
    Column(Modifier.fillMaxSize()) {
        when (page) {
            is NPage.Album -> {
                val a = remember(lib, page) { lib.album(page.artist, page.album) }
                NTopBar("", onBack = { nnav.back() }) {
                    if (a != null) OnlineInfoAction { nnav.info = llm.slop.folkbox.ui.InfoRequest(artist = a.artist, album = a.name, albumArtist = a.artist) }
                    if (a != null) MoreAction { nnav.groupMenu = GroupRef.album(a) }
                }
                if (a == null) { EmptyState(NIcons.Disc, tr(R.string.native_nothing_here)); return@Column }
                TrackList(a.tracks, controller, nnav, numbered = true, header = {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                        Box(Modifier.fillMaxWidth(0.62f).aspectRatio(1f)) { CoverFill(a.first) }
                        Spacer(Modifier.height(16.dp))
                        Text(a.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(a.artist, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { nnav.push(NPage.Artist(a.artist)) })
                        Text(llm.slop.folkbox.SlopText.plural(R.plurals.native_album_meta, a.tracks.size, if (a.year > 0) a.year.toString() else tr(R.string.native_unknown_year), a.tracks.size, formatLength(a.lengthMs)),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                })
            }
            is NPage.Artist -> {
                val sorted = remember(lib, page) { lib.artistTracks(page.name) }
                val albums = remember(lib, page) { lib.albums.filter { it.artist == page.name }.sortedByDescending { it.year } }
                NTopBar(page.name, onBack = { nnav.back() }) {
                    OnlineInfoAction { nnav.info = llm.slop.folkbox.ui.InfoRequest(artist = page.name) }
                    MoreAction { nnav.groupMenu = artistGroup(lib, page.name) }
                }
                TrackList(sorted, controller, nnav, header = {
                    if (albums.isNotEmpty()) {
                        SectionTitle(tr(R.string.native_albums))
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(albums, key = { it.name }) { a -> AlbumTile(a, 140.dp, { nnav.groupMenu = GroupRef.album(a) }) { nnav.push(NPage.Album(a.artist, a.name)) } }
                        }
                    }
                    SectionTitle(tr(R.string.native_songs))
                })
            }
            is NPage.Tracks -> {
                @Suppress("UNUSED_VARIABLE") val statsRev = TagDb.statsRevision
                val tracks = remember(lib, page, statsRev) { lib.tracks(page.kind, page.value) }
                val title = when (page.kind) {
                    TrackList.TopRated -> tr(R.string.native_top_rated)
                    TrackList.Unrated -> tr(R.string.native_unrated)
                    TrackList.MostPlayed -> tr(R.string.native_most_played)
                    TrackList.RecentlyPlayed -> tr(R.string.native_recently_played)
                    TrackList.RecentlyAdded -> tr(R.string.native_recently_added)
                    else -> page.value
                }
                NTopBar(title, onBack = { nnav.back() })
                TrackList(tracks, controller, nnav, header = null)
            }
            is NPage.Smart -> SmartPage(page.name, controller, nnav)
            is NPage.SmartEdit -> SmartEditor(page.name, nnav)
        }
    }
}
