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
package llm.slop.folkbox

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import llm.slop.folkbox.ui.Doc
import llm.slop.folkbox.ui.MusicTree
import llm.slop.folkbox.ui.db.SmartPlaylists
import llm.slop.folkbox.ui.db.TagDb
import llm.slop.folkbox.ui.db.Track
import llm.slop.folkbox.ui.nativeui.Album
import llm.slop.folkbox.ui.nativeui.LibraryIndex
import llm.slop.folkbox.ui.nativeui.SearchField
import llm.slop.folkbox.ui.nativeui.SmartStore
import llm.slop.folkbox.ui.nativeui.TrackList
import llm.slop.folkbox.ui.nativeui.foundBy
import llm.slop.folkbox.ui.nativeui.foundLine
import llm.slop.folkbox.ui.nativeui.nameKey
import llm.slop.folkbox.ui.nativeui.searchLibrary
import llm.slop.folkbox.ui.nativeui.toItems
import llm.slop.folkbox.ui.nativeui.toStartItems

/**
 * What Android Auto and other media browsers show of Folkbox: Home, Library, Playlists and Files, as
 * Native's tabs. Choosing a song queues its whole list from there, as in the app. [PlaybackService]
 * decides who may look.
 */
@UnstableApi
class MediaTree(private val ctx: Context) {
    /** A list that can be opened. [key] is what it's sorted by. */
    private class Node(val id: String, val title: String, val subtitle: String = "", val art: Track? = null, val letter: String? = null,
                       @DrawableRes val icon: Int = 0, val grid: Boolean = false, val key: String = title)

    /** [line] is shown in place of the artist. */
    private class Song(val docId: String, val title: String, val artist: String, val line: String = artist)

    /** A list's rows, folders first; [play] makes the queue of its [songs], in the same order. */
    private class Content(val nodes: List<Node> = emptyList(), val songs: List<Song> = emptyList(),
                          val byLetter: Boolean = false, val play: suspend () -> List<MediaItem> = { emptyList() })

    /** The lists opened last: a song plays from the list it was shown in (a random one is different each time). */
    private val opened = LruCache<String, Content>(8)
    private var library: LibraryIndex? = null

    private suspend fun library(): LibraryIndex {
        TagDb.load(ctx)
        withTimeoutOrNull(LOAD_TIMEOUT_MS) { while (!TagDb.loaded) delay(50) }
        val tracks = TagDb.tracks
        return library?.takeIf { it.tracks === tracks } ?: LibraryIndex(tracks).also { library = it }
    }

    fun root(): MediaItem = item(Node(ROOT, tr(R.string.app_name)))

    suspend fun children(id: String): List<MediaItem>? = withContext(Dispatchers.Default) {
        val at = BrowseId.parse(id)
        val c = content(at.base) ?: return@withContext null
        opened.put(at.base, c)
        var nodes = c.nodes
        if (at.letter != null) nodes = nodes.filter { BrowseId.letterOf(it.key) == at.letter }
        else if (at.page == null && c.byLetter && nodes.size > BrowseId.MAX_ROWS) {
            BrowseId.letters(nodes.map { it.key })?.let { l ->
                return@withContext l.map { item(Node(BrowseId.letter(at.base, it), it, letter = it, grid = true)) }
            }
        }
        val total = nodes.size + c.songs.size
        if (at.page == null && total > BrowseId.MAX_ROWS) {
            return@withContext BrowseId.pages(total).mapIndexed { i, (a, b) -> item(Node(BrowseId.page(id, i), "$a–$b")) }
        }
        val from = (at.page ?: 0) * BrowseId.MAX_ROWS
        (from until minOf(from + BrowseId.MAX_ROWS, total)).map { i ->
            if (i < nodes.size) item(nodes[i]) else (i - nodes.size).let { item(at.base, it, c.songs[it]) }
        }
    }

    /** The queue a chosen song starts, and its place in it. */
    suspend fun queueFor(songId: String): Pair<List<MediaItem>, Int>? = withContext(Dispatchers.Default) {
        val base = BrowseId.listOf(songId) ?: return@withContext null
        val c = opened[base] ?: content(base) ?: return@withContext null
        val i = BrowseId.find(songId, c.songs.map { it.docId })
        val items = if (i < 0) return@withContext null else c.play()
        // A song found by searching plays alone, as in Native's Search.
        if (BrowseId.parse(base).parts.first() == SEARCH) items.getOrNull(i)?.let { listOf(it) to 0 }
        else (items to i).takeIf { i in items.indices }
    }

    suspend fun search(query: String): List<MediaItem> = withContext(Dispatchers.Default) {
        val base = BrowseId.of(SEARCH, query)
        val c = content(base) ?: return@withContext emptyList()
        opened.put(base, c)
        c.songs.mapIndexed { i, s -> item(base, i, s, group = tr(R.string.native_songs)) }.take(20) +
            c.nodes.map { item(it, group = tr(if (it.id.startsWith("$ARTIST/")) R.string.native_artists else R.string.native_albums)) }
    }

    /** What to play for a spoken request: an artist, album, playlist or song of that name, else what matches best. */
    suspend fun spoken(query: String): Pair<List<MediaItem>, Int>? = withContext(Dispatchers.Default) {
        val lib = library()
        val q = query.trim()
        fun start(t: List<Track>) = t.toStartItems(ctx).takeIf { it.isNotEmpty() }?.let { it to 0 }
        if (q.isEmpty()) return@withContext start(lib.songs)
        lib.artists.firstOrNull { it.first.equals(q, true) }?.let { return@withContext start(lib.artistTracks(it.first)) }
        lib.albums.firstOrNull { it.name.equals(q, true) }?.let { return@withContext start(it.tracks) }
        content(PLAYLISTS)?.nodes?.firstOrNull { it.title.equals(q, true) }?.let { n ->
            content(n.id)?.play?.invoke()?.takeIf { it.isNotEmpty() }?.let { return@withContext it to 0 }
        }
        lib.songs.firstOrNull { it.title.equals(q, true) }?.let { return@withContext start(listOf(it)) }
        val r = searchLibrary(lib, q, SearchField.Any)
        r.artists.firstOrNull()?.let { return@withContext start(lib.artistTracks(it.first)) }
        r.albums.firstOrNull()?.let { return@withContext start(it.tracks) }
        if (r.songs.isNotEmpty()) return@withContext start(r.songs)
        // "Song by artist" and the like: songs with every word somewhere.
        val words = q.lowercase().split(' ').filter { it.length > 2 }
        start(if (words.isEmpty()) emptyList() else lib.songs.filter { t ->
            val all = "${t.title} ${t.artist} ${t.album}".lowercase()
            words.all { it in all }
        })
    }

    /** The saved queue with its song and position, for Android's media card after a restart; null if there is none. */
    suspend fun saved(): Triple<List<MediaItem>, Int, Long>? = withContext(Dispatchers.IO) {
        val s = PlaybackMemory(ctx).loadPlaylist() ?: return@withContext null
        val i = s.index.coerceIn(s.items.indices)
        library()
        val t = TagDb.track(s.items[i].mediaId)
        val item = s.items[i]
        val meta = item.mediaMetadata.buildUpon().setIsBrowsable(false).setIsPlayable(true)
            .setTitle(t?.title?.ifEmpty { null } ?: item.mediaMetadata.title ?: item.mediaId.substringAfterLast('/'))
            .setArtist(t?.artist?.ifEmpty { null } ?: item.mediaMetadata.artist)
        SessionArt.load(ctx, item)?.let { meta.setArtworkData(it, MediaMetadata.PICTURE_TYPE_FRONT_COVER) }
        Triple(s.items.toMutableList().also { it[i] = item.buildUpon().setMediaMetadata(meta.build()).build() }, i, s.positionMs)
    }

    // ---- The lists ------------------------------------------------------------------

    private suspend fun content(base: String): Content? {
        val p = BrowseId.parse(base).parts
        val arg = p.getOrElse(1) { "" }
        val tree = MusicTree.root(ctx)
        return when (p[0]) {
            ROOT -> Content(listOfNotNull(
                Node(HOME, tr(R.string.native_tab_home), icon = R.drawable.ic_browse_home).takeIf { library().tracks.isNotEmpty() },
                Node(LIBRARY, tr(R.string.native_tab_library), icon = R.drawable.ic_browse_library).takeIf { library().tracks.isNotEmpty() },
                Node(PLAYLISTS, tr(R.string.native_playlists), icon = R.drawable.ic_browse_playlists),
                Node(BrowseId.of(FOLDER, tree?.let { MusicTree.rootId(it) } ?: ""), tr(R.string.native_tab_files), icon = R.drawable.ic_browse_files),
            ).takeIf { tree != null }.orEmpty())
            HOME -> library().let { lib ->
                Content(HOME_LISTS.filter { (k, _) -> lib.tracks(k, "").isNotEmpty() }
                    .map { (k, label) -> Node(BrowseId.of(LIST, k.name), tr(label), art = lib.tracks(k, "").first()) })
            }
            LIBRARY -> Content(listOf(
                Node(ALBUMS, tr(R.string.native_albums), grid = true), Node(ARTISTS, tr(R.string.native_artists)),
                Node(BrowseId.of(VALUES, TrackList.Genre.name), tr(R.string.native_genres)),
                Node(BrowseId.of(VALUES, TrackList.Composer.name), tr(R.string.native_composers)),
                Node(BrowseId.of(VALUES, TrackList.Year.name), tr(R.string.native_years)),
            ))
            ALBUMS -> Content(library().albums.map { albumNode(it) }, byLetter = true)
            ARTISTS -> Content(library().artists.map { (name, n) -> artistNode(name, n) }, byLetter = true)
            ALBUM -> library().album(arg, p.getOrElse(2) { "" })?.let { tracks(it.tracks) }
            ARTIST -> library().let { lib ->
                val songs = lib.artistTracks(arg)
                val albums = lib.albums.filter { it.artist == arg }
                if (albums.size < 2 && albums.sumOf { it.tracks.size } == (if (albums.isEmpty()) 0 else songs.size)) tracks(songs)
                else Content(listOf(Node(BrowseId.of(ARTIST_SONGS, arg), tr(R.string.native_songs), count(songs.size))) + albums.map { albumNode(it) })
            }
            ARTIST_SONGS -> tracks(library().artistTracks(arg))
            VALUES -> kind(arg)?.let { k ->
                Content(library().values(k).map { (v, n) -> Node(BrowseId.of(LIST, k.name, v), v, count(n)) }, byLetter = k != TrackList.Year)
            }
            LIST -> kind(arg)?.let { tracks(library().tracks(it, p.getOrElse(2) { "" })) }
            PLAYLISTS -> if (tree == null) Content() else withContext(Dispatchers.IO) {
                SmartStore.load(ctx)
                val dir = PlaylistFiles.catalogDir(ctx, tree, create = false)
                Content(dir?.let { d -> PlaylistFiles.catalogFolder(ctx, tree, d).map(::docNode) }.orEmpty() +
                    SmartStore.lists.map { Node(BrowseId.of(SMART, it.name), it.name, tr(R.string.native_smart)) })
            }
            SMART -> {
                val lib = library()
                if (SmartStore.lists.isEmpty()) SmartStore.load(ctx)
                SmartStore.lists.firstOrNull { it.name == arg }?.let {
                    tracks(SmartPlaylists.tracks(it, lib.tracks, TagDb.commits, natural = llm.slop.folkbox.ui.interpretNumbers(ctx)))
                }
            }
            PLAYLIST -> if (tree == null || !inTree(tree, arg)) null else {
                library()
                val items = PlaylistFiles.load(ctx, tree, arg, arg.substringAfterLast('/'))
                Content(songs = items.map { song(it.mediaId, it.mediaMetadata.title?.toString() ?: "") }) { items }
            }
            FOLDER -> if (tree == null || !inTree(tree, arg)) null else {
                library()
                val dir = Doc(arg, arg.substringAfterLast('/').substringAfterLast(':'), true)
                val docs = MusicTree.list(ctx, tree, arg)
                val files = docs.filter { it.isTrack }
                Content(docs.filter { it.isDir || it.isPlaylist }.map(::docNode), files.map { song(it.id, it.name.substringBeforeLast('.')) }) {
                    MusicTree.fromFolder(files.map { MusicTree.item(tree, it, dir) }, dir)
                }
            }
            SEARCH -> library().let { lib ->
                val r = searchLibrary(lib, arg, SearchField.Any)
                Content(r.artists.map { (name, n) -> artistNode(name, n) } + r.albums.map { albumNode(it, foundBy(it, arg)) },
                    r.songs.map { t -> song(t).let { Song(it.docId, it.title, it.artist, foundLine(t, arg) ?: it.artist) } }) { r.songs.toItems(ctx) }
            }
            else -> null
        }
    }

    /** Only what's in the music folder: an ID comes back from another app. */
    private fun inTree(tree: Uri, docId: String): Boolean {
        val root = MusicTree.rootId(tree)
        return (docId == root || docId.startsWith(if (root.endsWith(":")) root else "$root/")) && ".." !in docId.split('/')
    }

    private fun kind(name: String) = TrackList.entries.firstOrNull { it.name == name }
    private fun count(n: Int) = SlopText.plural(R.plurals.native_song_count, n)
    private fun tracks(t: List<Track>) = Content(songs = t.map(::song)) { t.toStartItems(ctx) }
    private fun song(t: Track) = Song(t.id, t.title.ifEmpty { t.name.substringBeforeLast('.') }, t.artist)
    private fun song(docId: String, name: String) = TagDb.track(docId)?.let(::song) ?: Song(docId, name, "")
    private fun albumNode(a: Album, also: String? = null) =
        Node(BrowseId.of(ALBUM, a.artist, a.name), a.name, listOfNotNull(a.artist.ifEmpty { null }, also).joinToString(" · "), a.first, key = nameKey(a.name))
    private fun artistNode(name: String, songs: Int) = Node(BrowseId.of(ARTIST, name), name, count(songs), key = nameKey(name))
    private fun docNode(d: Doc) =
        if (d.isDir) Node(BrowseId.of(FOLDER, d.id), d.name, icon = R.drawable.ic_browse_files)
        else Node(BrowseId.of(PLAYLIST, d.id), d.name.substringBeforeLast('.'), icon = R.drawable.ic_browse_playlists)

    // ---- As media items -------------------------------------------------------------

    private fun item(n: Node, group: String? = null): MediaItem = MediaItem.Builder().setMediaId(n.id).setMediaMetadata(
        // Older browsers get the subtitle only beside a display title.
        MediaMetadata.Builder().setTitle(n.title).setDisplayTitle(n.title).setSubtitle(n.subtitle.ifEmpty { null })
            .setIsBrowsable(true).setIsPlayable(false)
            .setArtworkUri(n.art?.let { CoverProvider.uri(ctx, it.id) }
                ?: n.letter?.let { CoverProvider.letterUri(ctx, it) }
                ?: n.icon.takeIf { it != 0 }?.let { Uri.parse("android.resource://${ctx.packageName}/drawable/${ctx.resources.getResourceEntryName(it)}") })
            .setExtras(Bundle().apply {
                if (n.grid) putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE, MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM)
                group?.let { putString(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_GROUP_TITLE, it) }
            }).build()).build()

    private fun item(base: String, index: Int, s: Song, group: String? = null): MediaItem =
        MediaItem.Builder().setMediaId(BrowseId.song(base, index, s.docId)).setMediaMetadata(
            MediaMetadata.Builder().setTitle(s.title).setDisplayTitle(s.title).setArtist(s.artist.ifEmpty { null }).setSubtitle(s.line.ifEmpty { null })
                .setIsBrowsable(false).setIsPlayable(true)
                .setArtworkUri(if (TagDb.contains(s.docId)) CoverProvider.uri(ctx, s.docId) else null)
                .setExtras(Bundle().apply { group?.let { putString(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_GROUP_TITLE, it) } })
                .build()).build()

    private companion object {
        const val LOAD_TIMEOUT_MS = 10_000L
        const val ROOT = "root"
        const val HOME = "home"
        const val LIBRARY = "library"
        const val ALBUMS = "albums"
        const val ARTISTS = "artists"
        const val ALBUM = "album"
        const val ARTIST = "artist"
        const val ARTIST_SONGS = "artistsongs"
        /** The genres, composers or years. */
        const val VALUES = "values"
        /** The songs of a [TrackList], for one genre, composer or year if it has those. */
        const val LIST = "list"
        const val PLAYLISTS = "playlists"
        const val PLAYLIST = "playlist"
        const val SMART = "smart"
        const val FOLDER = "folder"
        const val SEARCH = "search"
        val HOME_LISTS = listOf(TrackList.RecentlyPlayed to R.string.native_recently_played, TrackList.RecentlyAdded to R.string.native_recently_added,
            TrackList.MostPlayed to R.string.native_most_played, TrackList.TopRated to R.string.native_top_rated)
    }
}
