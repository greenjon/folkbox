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
 * Any lists what has [query] at the start of a word first ("au" finds Autechre before "Beautiful"), and
 * among those a match in the title before one in the artist, and so on ([matchRank]).
 */
fun searchLibrary(lib: LibraryIndex, query: String, field: SearchField): SearchResults {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return SearchResults()
    fun has(s: String) = s.lowercase().contains(q)
    /** The [n] that match best; equally good ones keep their order. */
    fun <T> List<T>.best(n: Int, fields: (T) -> List<String>): List<T> =
        mapNotNull { t -> matchRank(fields(t), q)?.let { it to t } }.sortedBy { it.first }.take(n).map { it.second }
    val max = SEARCH_ONE_FIELD_MAX
    fun folders(match: (Track) -> Boolean, n: Int) =
        lib.tracks.asSequence().filter(match).map { it.dir to it.dirName }.distinct().take(n).toList()
    fun values(pick: (Track) -> String) = lib.tracks.groupBy(pick).filterKeys { it.isNotEmpty() && has(it) }
        .map { (k, v) -> k to v.size }.sortedBy { it.first.lowercase() }.take(max)
    return when (field) {
        SearchField.Any -> SearchResults(
            songs = lib.songs.best(50, ::anyFields),
            albums = lib.albums.best(30) { a -> listOf(a.name, a.artist, a.tracks.joinToString("\n") { it.artist }) },
            artists = lib.artists.best(20) { listOf(it.first) },
            folders = folders({ has(it.dirName) }, Int.MAX_VALUE).best(20) { listOf(it.second) },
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

/** What Any searches of a song, the most telling first. */
private fun anyFields(t: Track) = listOf(t.title.ifEmpty { t.name }, t.artist, t.album, t.albumArtist, t.composer, t.genre)

private const val INSIDE = 1_000_000

/** How well [fields] match [q] (lower case), 0 the best: the first field with a word that starts with it, then the first that contains it. */
internal fun matchRank(fields: List<String>, q: String): Int? {
    val low = fields.map { it.lowercase() }
    low.indexOfFirst { startsWord(it, q) }.let { if (it >= 0) return it }
    return low.indexOfFirst { q in it }.takeIf { it >= 0 }?.let { it + INSIDE }
}

/** The field an Any search for [query] found [t] by, and its text, if that isn't the title or artist (which its row shows). */
fun foundBy(t: Track, query: String): Pair<SearchField, String>? {
    val fields = anyFields(t)
    val i = (matchRank(fields, query.trim().lowercase()) ?: return null) % INSIDE
    val field = when (i) { 0, 1 -> return null; 2 -> SearchField.Album; 3 -> SearchField.Artist; 4 -> SearchField.Composer; else -> SearchField.Genre }
    return field to fields[i]
}

/** As [foundBy], for an album found by one of its songs' artists: that artist. */
fun foundBy(a: Album, query: String): String? {
    val fields = listOf(a.name, a.artist) + a.tracks.map { it.artist }
    return matchRank(fields, query.trim().lowercase())?.let { it % INSIDE }?.takeIf { it > 1 }?.let { fields[it] }
}

/** The second line of a song an Any search found: the artist and what matched, or null to show the usual line. */
fun foundLine(t: Track, query: String): String? = foundBy(t, query)?.let { (field, text) ->
    val what = if (field == SearchField.Composer || field == SearchField.Genre) "${llm.slop.folkbox.tr(field.label)}: $text" else text
    listOf(t.artist, what).filter { it.isNotEmpty() }.joinToString(" · ")
}

/** Whether a word in [s] starts with [q]. */
internal fun startsWord(s: String, q: String): Boolean {
    var i = s.indexOf(q)
    while (i >= 0) {
        if (i == 0 || !s[i - 1].isLetterOrDigit()) return true
        i = s.indexOf(q, i + 1)
    }
    return false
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
