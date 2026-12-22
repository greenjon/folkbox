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

import llm.slop.folkbox.R
import llm.slop.folkbox.ui.db.Track

/** What the Search tab searches: every field (Any) or one. */
enum class SearchField(val label: Int) {
    Any(R.string.search_field_any), Artist(R.string.search_field_artist), Album(R.string.search_field_album),
    Title(R.string.search_field_title), Composer(R.string.search_field_composer), Genre(R.string.search_field_genre),
    Year(R.string.search_field_year), Folder(R.string.search_field_folder), File(R.string.search_field_file),
}

/** A search's results. A one-field search fills one list; Any fills the sections. */
class SearchResults(
    val songs: List<Track> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Pair<String, Int>> = emptyList(),
    val folders: List<Pair<String, String>> = emptyList(),   // folder id to name
    /** Genres or composers with their song counts (a Genre or Composer search). */
    val values: List<Pair<String, Int>> = emptyList(),
) {
    val empty get() = songs.isEmpty() && albums.isEmpty() && artists.isEmpty() && folders.isEmpty() && values.isEmpty()
}

/** How many results a one-field search shows. */
const val SEARCH_ONE_FIELD_MAX = 500

/**
 * Searches [lib] for [query] (case ignored). Any matches songs on title, artist, album, album artist,
 * composer and genre, as Native always has but wider; one field matches that field only. Year matches the
 * start of the year ("199" finds the nineties), File anywhere in the path from the music folder.
 */
fun searchLibrary(lib: LibraryIndex, query: String, field: SearchField): SearchResults {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return SearchResults()
    fun has(s: String) = s.lowercase().contains(q)
    val max = SEARCH_ONE_FIELD_MAX
    fun folders(match: (Track) -> Boolean, n: Int) =
        lib.tracks.asSequence().filter(match).map { it.dir to it.dirName }.distinct().take(n).toList()
    fun values(pick: (Track) -> String) = lib.tracks.groupBy(pick).filterKeys { it.isNotEmpty() && has(it) }
        .map { (k, v) -> k to v.size }.sortedBy { it.first.lowercase() }.take(max)
    return when (field) {
        SearchField.Any -> SearchResults(
            songs = lib.songs.filter {
                has(it.title.ifEmpty { it.name }) || has(it.artist) || has(it.album) || has(it.albumArtist) || has(it.composer) || has(it.genre)
            }.take(50),
            albums = lib.albums.filter { a -> has(a.name) || has(a.artist) || a.tracks.any { has(it.artist) } }.take(30),
            artists = lib.artists.filter { has(it.first) }.take(20),
            folders = folders({ has(it.dirName) }, 20),
        )
        SearchField.Artist -> SearchResults(artists = lib.artists.filter { has(it.first) }.take(max))
        SearchField.Album -> SearchResults(albums = lib.albums.filter { has(it.name) }.take(max))
        SearchField.Title -> SearchResults(songs = lib.songs.filter { has(it.title.ifEmpty { it.name }) }.take(max))
        SearchField.Composer -> SearchResults(values = values { it.composer })
        SearchField.Genre -> SearchResults(values = values { it.genre })
        SearchField.Year -> SearchResults(songs = lib.tracks.filter { it.year > 0 && it.year.toString().startsWith(q) }
            .sortedWith(compareBy({ it.year }, { (it.albumArtist.ifEmpty { it.artist }).lowercase() }, { it.album.lowercase() },
                { it.discNum }, { it.trackNum }))
            .take(max))
        SearchField.Folder -> SearchResults(folders = folders({ has(it.dirName) }, max))
        SearchField.File -> SearchResults(songs = lib.tracks.filter { has(it.path) }.sortedBy { it.path.lowercase() }.take(max))
    }
}

/** How a one-field search's songs are sorted. Found keeps the search's own order. */
enum class SearchSort(val label: Int) {
    Found(R.string.search_sort_found), Title(R.string.search_field_title), Artist(R.string.search_field_artist),
    Album(R.string.search_field_album), Year(R.string.search_field_year), Length(R.string.song_right_length),
    Rating(R.string.song_right_rating), PlayCount(R.string.song_right_playcount),
}

/** [songs] sorted by [sort] ([descending] reverses it); ties keep the search's order. */
fun sortSongs(songs: List<Track>, sort: SearchSort, descending: Boolean,
              stats: (String) -> llm.slop.folkbox.ui.db.Stats = { llm.slop.folkbox.ui.db.TagDb.statsOf(it) }): List<Track> {
    val text = String.CASE_INSENSITIVE_ORDER
    val c: Comparator<Track> = when (sort) {
        SearchSort.Found -> return if (descending) songs.reversed() else songs
        SearchSort.Title -> compareBy(text) { it.title.ifEmpty { it.name } }
        SearchSort.Artist -> compareBy(text) { it.artist }
        SearchSort.Album -> compareBy<Track, String>(text) { it.album }.thenBy { it.discNum }.thenBy { it.trackNum }
        SearchSort.Year -> compareBy { it.year }
        SearchSort.Length -> compareBy { it.lengthMs }
        SearchSort.Rating -> compareBy { stats(it.id).rating }
        SearchSort.PlayCount -> compareBy { stats(it.id).playcount }
    }
    return songs.sortedWith(if (descending) c.reversed() else c)
}
