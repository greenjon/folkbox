/*
 * Folkbox - https://github.com/greenjon/folkbox
 * Copyright (C) 2026 greenjon and the Folkbox contributors
 *
 * Derived from Rockbox (https://www.rockbox.org/):
 *   apps/tagcache.c - Copyright (C) 2005 by Miika Pekkarinen
 *   apps/tagtree.c - Copyright (C) 2005 by Miika Pekkarinen
 * and the other Rockbox contributors (third_party/rockbox/docs/CREDITS).
 *
 * This program is free software; you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by the Free
 * Software Foundation; either version 2 of the License, or (at your option)
 * any later version.
 *
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package llm.slop.folkbox.ui.db

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import llm.slop.folkbox.RockboxTagFile
import llm.slop.folkbox.ui.MusicTree
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File

/**
 * Folkbox, for Auto-Change Directory: if [tracks] are one album and everything the database ([all]) has in
 * the folder or folders they're in (one per disc, say), the first of them, whose folder playback goes on
 * from. Null for a single song out of a folder and for a mixed list, which stop at their end.
 */
fun wholeAlbumFolder(tracks: List<Track>, all: List<Track>): Track? {
    val first = tracks.firstOrNull() ?: return null
    if (first.album.isEmpty() || tracks.any { it.album != first.album }) return null
    val dirs = tracks.mapTo(HashSet()) { it.dir }
    val ids = tracks.mapTo(HashSet()) { it.id }
    return first.takeIf { all.none { it.dir in dirs && it.id !in ids } }
}

/** One file in the database: Rockbox's tagcache entry, give or take the runtime stats. */
class Track(
    val id: String,          // document id
    val dir: String,         // folder document id
    val dirName: String,
    val path: String,        // "/Artist/Album/01 x.flac" from the music root (Rockbox "filename")
    val title: String,
    val artist: String,
    val album: String,
    val albumArtist: String,
    val genre: String,
    val composer: String,
    val year: Int,
    val trackNum: Int,
    val discNum: Int,
    val lengthMs: Long,
    val bitrate: Int,
    val modified: Long,
    val size: Long,
    val commitId: Int,       // scan that added it
    val comment: String = "",
    val grouping: String = "",
    /** From a database older than comment and grouping: Update Now reads its tags again. */
    val stale: Boolean = false,
) {
    val name: String get() = path.substringAfterLast('/')
    /** Rockbox's database stores the title as the grouping of a file that has none (tagcache.c add_tagcache()). */
    val groupingOrTitle: String get() = grouping.ifEmpty { title }
}

/**
 * Rockbox's runtime statistics for one database entry (tagcache's numeric
 * tags playcount, rating, playtime, lastplayed). [dirty] is Rockbox's
 * FLAG_DIRTYNUM: changed since the database was built, so exported.
 */
class Stats(
    var playcount: Int = 0,
    var rating: Int = 0,
    var playtime: Long = 0,
    var lastplayed: Long = 0,
    var dirty: Boolean = false,
)

/**
 * The tag database, after Rockbox's: built by scanning the music folder
 * ("Initialize Now"), refreshed incrementally ("Update Now"), kept in a file.
 *
 * Tags come from Rockbox's own metadata parser (Engine.readTags), the same
 * one playback uses. A database built before that switch is re-read by
 * "Initialize Now".
 */
object TagDb {
    private const val FILE = "tagdb.bin"
    /** A scan's progress so far (Rockbox keeps its temp database until it commits). */
    private const val PARTIAL = "tagdb.partial.bin"
    private const val PARTIAL_FULL = "tagdb.partial.full"
    private const val CHECKPOINT = 250
    private const val VERSION = 3
    /** Rockbox's TAG_MAXLEN (two MAX_PATHs of 260), in bytes: a comment can be any length. */
    private const val TAG_MAXLEN = 520

    var tracks by mutableStateOf<List<Track>>(emptyList())
        private set
    /** Number of scans so far that added or changed files (Rockbox's commit id). */
    var commits by mutableIntStateOf(0)
        private set
    var loaded by mutableStateOf(false)
        private set
    /** Runtime statistics by document id (Rockbox keeps them in the master index). */
    private val stats = HashMap<String, Stats>()
    /** Rockbox's tagcache serial: what "lastplayed" counts in. */
    private var serial = 0L
    /** Bumped when statistics change, so database lists are worked out again. */
    var statsRevision by mutableIntStateOf(0)
        private set
    /** Called (on any thread) when statistics change: SlopPlayer picks the next track again. */
    @Volatile var onStatsChanged: (() -> Unit)? = null

    /** A copy of a track's statistics (zeros when it has none). */
    fun statsOf(id: String): Stats = synchronized(stats) {
        stats[id]?.let { Stats(it.playcount, it.rating, it.playtime, it.lastplayed, it.dirty) } ?: Stats()
    }

    fun contains(id: String) = track(id) != null

    private var index: Pair<List<Track>, Map<String, Track>>? = null

    /** The database entry for a document id, if the file is in the database. */
    fun track(id: String): Track? {
        val list = tracks
        val ix = index?.takeIf { it.first === list } ?: (list to list.associateBy { it.id }).also { index = it }
        return ix.second[id]
    }

    private val loadStarted = java.util.concurrent.atomic.AtomicBoolean()

    private val pathLock = Any()
    private var byPath: Pair<List<Track>, List<Track>>? = null

    /**
     * A track to take a folder's cover from (Native's Files tab): the first one in the folder
     * [dir] itself, else the first one below it, by [path] ("/Artist", from the music root).
     */
    fun coverTrack(dir: String, path: String): Track? {
        val list = tracks
        // One sort, however many folder rows ask at once. Sorting a big library is too slow for the main thread.
        val sorted = synchronized(pathLock) {
            byPath?.takeIf { it.first === list }?.second ?: list.sortedBy { it.path }.also { byPath = list to it }
        }
        val prefix = path.trimEnd('/') + "/"
        var lo = 0
        var hi = sorted.size
        while (lo < hi) { val mid = (lo + hi) ushr 1; if (sorted[mid].path < prefix) lo = mid + 1 else hi = mid }
        var first: Track? = null
        for (i in lo until sorted.size) {
            val t = sorted[i]
            if (!t.path.startsWith(prefix)) break
            if (t.dir == dir) return t
            if (first == null) first = t
            // Tracks right in the folder sort among its subfolders; looking a little further finds them.
            if (i - lo > 200) break
        }
        return first
    }

    /** Rockbox LANG_BUILDING_DATABASE, without the button hint. */
    private fun building(n: Int) = llm.slop.folkbox.tr(llm.slop.folkbox.R.string.browse_building_database, n)

    /** Non-null while a scan runs: "Building database... 120 found". */
    var progress by mutableStateOf<String?>(null)
        private set

    /** Set when the last scan stopped because a folder could not be read; cleared by the next scan. */
    var scanFailed by mutableStateOf(false)
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var scanJob: Job? = null

    fun load(ctx: Context) {
        // Once: a car asking for covers calls this dozens of times at once, and a late second read would undo
        // what was rated or played since the first.
        if (loaded || !loadStarted.compareAndSet(false, true)) return
        val app = ctx.applicationContext
        scope.launch {
            val f = File(app.filesDir, FILE)
            val bak = File(app.filesDir, "$FILE.bak")
            fun tryRead(file: File) = file.exists() && runCatching { read(file) }.onFailure { Log.w(TAG, "read ${file.name} failed", it) }.getOrDefault(false)
            if (!tryRead(f)) {
                if (f.exists()) {
                    // Damaged, or from a newer Folkbox: kept aside so the next save can't write over its ratings.
                    val kept = File(app.filesDir, "$FILE.damaged")
                    kept.delete()
                    f.renameTo(kept)
                    Log.w(TAG, "tagdb.bin unreadable, kept as ${kept.name}")
                }
                // Damaged, or missing because the app died between write()'s two renames: the previous
                // generation is used if it reads.
                if (bak.exists()) Log.w(TAG, "tagdb.bin not read; backup read: ${tryRead(bak)}")
            }
            loaded = true
            val tree = MusicTree.root(app) ?: return@launch
            val partial = File(app.filesDir, PARTIAL)
            when {
                // A scan was cut short (the app was closed): carry on from where it got to.
                partial.exists() -> scan(app, tree, full = File(app.filesDir, PARTIAL_FULL).exists())
                // Rockbox "Auto Update": update the database at start-up.
                llm.slop.folkbox.SettingsStore.get(app).int("tagcache_autoupdate") != 0 && tracks.isNotEmpty() ->
                    scan(app, tree, full = false)
            }
        }
    }

    val scanning: Boolean get() = scanJob?.isActive == true

    /** [full]: forget everything and re-read every file (Initialize Now). */
    private var scanFull = false

    /**
     * Rockbox tagcache_rebuild() / tagcache_update(): a scan in the
     * background. An update while one runs is already covered; Initialize
     * while an update runs starts again as a full rebuild (Rockbox queues it).
     */
    fun scan(ctx: Context, tree: Uri, full: Boolean) {
        val running = scanJob
        if (running?.isActive == true) {
            if (!full || scanFull) return
            running.cancel()
        }
        val app = ctx.applicationContext
        scanFull = full
        scanJob = scope.launch {
            running?.join()
            progress = building(0)
            scanFailed = false
            try {
                val rootId = MusicTree.rootId(tree)
                scanCore(app.filesDir, full, rootId, onProgress = { progress = building(it) },
                    list = { dirId -> children(app, tree, dirId) },
                    read = { e, dirId, dirName, path, commit -> readTags(app, tree, e, dirId, dirName, path, commit) })
                onStatsChanged?.invoke()
            } catch (e: Exception) {
                // A failed listing lands here too: the old database and its statistics are untouched.
                warn("scan failed", e)
                if (e is ListingFailed) scanFailed = true
            } finally {
                progress = null
            }
        }
    }

    /** A folder could not be listed (card unmounted, grant lost): the scan is abandoned, nothing is committed. */
    internal class ListingFailed(dirId: String) : Exception("could not list $dirId")

    /**
     * The scan itself. [list] gives a folder's children, or null when it could
     * not be read (never an empty list for that: an empty folder is empty);
     * [read] reads one file's tags. Throws [ListingFailed] (leaving the
     * database, the statistics and the partial file as they are) when any
     * folder, the root included, cannot be listed.
     */
    internal suspend fun scanCore(
        filesDir: File, full: Boolean, rootId: String,
        list: (String) -> List<Child>?,
        read: (Child, String, String, String, Int) -> Track,
        onProgress: (Int) -> Unit = {},
    ) {
        // Rockbox "Initialize Now" starts a new database (statistics too);
        // "Update Now" keeps what it can.
        val old = if (full) emptyMap() else tracks.associateBy { it.id }
        val commit = if (full) 1 else commits + 1
        val out = ArrayList<Track>(old.size)
        var seen = 0
        // Tags already read by a scan that was cut short.
        val partialFile = File(filesDir, PARTIAL)
        val fullMarker = File(filesDir, PARTIAL_FULL)
        val cached = if (partialFile.exists()) runCatching { parse(partialFile)?.tracks }.getOrNull()
            .orEmpty().associateBy { it.id } else emptyMap()
        if (full) fullMarker.writeText("") else fullMarker.delete()
        var freshReads = 0
        // A file that's new or changed, whether read now or by a scan that was cut short.
        var anyNew = false
        suspend fun walk(dirId: String, dirName: String, path: String) {
            for (e in list(dirId) ?: throw ListingFailed(dirId)) {
                if (!currentCoroutineContext().isActive) return
                if (e.isDir) {
                    walk(e.id, e.name, "$path/${e.name}")
                    continue
                }
                seen++
                if (seen % 10 == 0) onProgress(seen)
                val prev = old[e.id]
                val done = cached[e.id]
                var fresh = false
                val unchanged = prev != null && prev.modified == e.modified && prev.size == e.size
                if (!unchanged) anyNew = true
                out += when {
                    unchanged && !prev!!.stale -> prev
                    done != null && !done.stale && done.modified == e.modified && done.size == e.size -> done
                    else -> {
                        fresh = true
                        freshReads++
                        val t = read(e, dirId, dirName, "$path/${e.name}", prev?.commitId ?: commit)
                        // Reread only for the tags an old database lacks: a file that can't be read now keeps the rest.
                        if (unchanged && t.lengthMs == 0L && prev!!.lengthMs != 0L) prev else t
                    }
                }
                // Save progress now and then, so closing the app doesn't lose it.
                if (fresh && freshReads % CHECKPOINT == 0) {
                    val ids = out.mapTo(HashSet()) { it.id }
                    runCatching { write(partialFile, out + cached.values.filter { it.id !in ids }, commit) }
                }
            }
        }
        walk(rootId, "", "")
        if (!currentCoroutineContext().isActive) return
        synchronized(stats) {
            if (full) { stats.clear(); serial = 0 }
            else resurrect(old, out)
            stats.keys.retainAll(out.mapTo(HashSet()) { it.id })
        }
        tracks = out
        // Rockbox commit(): with nothing new, commitid stays, so Recently Added doesn't age.
        if (full || anyNew) commits = commit
        write(File(filesDir, FILE))
        partialFile.delete()
        fullMarker.delete()
        statsRevision++
    }

    private fun warn(msg: String, e: Throwable) {
        // android.util.Log is not there in plain JVM tests.
        runCatching { Log.w(TAG, msg, e) }
    }

    /** For tests: replace the database and its statistics as if loaded from the file. */
    internal fun seed(list: List<Track>, st: Map<String, Stats>, commitsValue: Int = 1) {
        synchronized(stats) { stats.clear(); stats.putAll(st) }
        tracks = list
        commits = commitsValue
        loaded = true
    }

    /**
     * Rockbox build_index(): statistics of files that disappeared go to new
     * entries that match them: same length, and the same file name or the
     * same artist, album and title. Each old entry is used once.
     */
    private fun resurrect(old: Map<String, Track>, out: MutableList<Track>) {
        val seen = out.mapTo(HashSet()) { it.id }
        val deleted = old.values.filter { it.id !in seen && stats.containsKey(it.id) }.toMutableList()
        if (deleted.isEmpty()) return
        for ((i, t) in out.withIndex()) {
            if (t.id in old) continue
            val m = deleted.firstOrNull { d ->
                d.lengthMs == t.lengthMs &&
                    (d.path == t.path || (d.artist == t.artist && d.album == t.album && d.title == t.title))
            } ?: continue
            deleted.remove(m)
            stats[m.id]?.let { stats[t.id] = it }
            out[i] = t.copyWithCommit(m.commitId)
        }
    }

    private fun Track.copyWithCommit(c: Int) = Track(id, dir, dirName, path, title, artist, album, albumArtist,
        genre, composer, year, trackNum, discNum, lengthMs, bitrate, modified, size, c, comment, grouping, stale)

    private fun Track.with(comment: String, grouping: String, stale: Boolean) = Track(id, dir, dirName, path, title, artist, album,
        albumArtist, genre, composer, year, trackNum, discNum, lengthMs, bitrate, modified, size, commitId, comment, grouping, stale)

    // ---- Runtime data (Rockbox tagtree.c tagtree_track_finish_event()) ----------

    /**
     * A track stopped playing. With "Gather Runtime Data" on and the track in
     * the database: unless it never played or was left within 15 s by hand,
     * one more play, the time played (all but the last 15 s, up to its length)
     * and the new last-played serial.
     */
    fun trackFinished(ctx: Context, id: String, elapsedMs: Long, lengthMs: Long, autoSkip: Boolean) {
        if (!loaded) return
        if (llm.slop.folkbox.SettingsStore.get(ctx).int("gather runtime data") == 0) return
        if (elapsedMs == 0L || (elapsedMs < 15_000 && !autoSkip)) return
        if (!contains(id)) return
        synchronized(stats) {
            val st = stats.getOrPut(id) { Stats() }
            st.playcount++
            st.playtime += minOf(lengthMs, elapsedMs + 15_000)
            st.lastplayed = serial++
            st.dirty = true
        }
        changed(ctx)
    }

    /** Rockbox set_rating_inline(): 0 to 10. */
    fun setRating(ctx: Context, id: String, rating: Int) {
        if (!contains(id)) return
        synchronized(stats) {
            val st = stats.getOrPut(id) { Stats() }
            st.rating = rating.coerceIn(0, 10)
            st.dirty = true
        }
        changed(ctx)
    }

    private fun changed(ctx: Context) {
        statsRevision++
        onStatsChanged?.invoke()
        val app = ctx.applicationContext
        scope.launch { runCatching { write(File(app.filesDir, FILE)) } }
    }

    /**
     * Rockbox tagcache_create_changelog() ("Export Modifications"): every
     * entry with changed statistics, one line each, all tags as name="value".
     */
    fun changelog(ctx: Context): String {
        val sb = StringBuilder("## Changelog version 1\n")
        val memory = llm.slop.folkbox.PlaybackMemory(ctx)
        val tree = MusicTree.root(ctx)
        val volumePath = { id: String -> "/" + id.substringAfter(':') }
        synchronized(stats) {
            for (t in tracks) {
                val st = stats[t.id] ?: continue
                if (!st.dirty) continue
                fun tag(n: String, v: String) {
                    sb.append(n).append("=\"")
                    for (c in v) when (c) {
                        '"', '\\' -> sb.append('\\').append(c)
                        '\n' -> sb.append("\\n")
                        else -> sb.append(c)
                    }
                    sb.append("\" ")
                }
                val lastElapsed = tree?.let { memory.resumePoint(MusicTree.docUri(it, t.id).toString()) } ?: 0L
                tag("artist", t.artist); tag("album", t.album); tag("genre", t.genre); tag("title", t.title)
                tag("filename", volumePath(t.id)); tag("composer", t.composer); tag("comment", t.comment)
                tag("albumartist", t.albumArtist); tag("grouping", t.groupingOrTitle); tag("year", t.year.toString())
                tag("discnumber", t.discNum.toString()); tag("tracknumber", t.trackNum.toString())
                tag("canonicalartist", t.artist.ifEmpty { t.albumArtist }); tag("bitrate", t.bitrate.toString())
                tag("length", t.lengthMs.toString()); tag("playcount", st.playcount.toString())
                tag("rating", st.rating.toString()); tag("playtime", st.playtime.toString())
                tag("lastplayed", st.lastplayed.toString()); tag("commitid", t.commitId.toString())
                tag("mtime", fatTime(t.modified).toString()); tag("lastelapsed", lastElapsed.toString())
                tag("lastoffset", "0")
                sb.append('\n')
            }
        }
        return sb.toString()
    }

    /**
     * Export Modifications: write [changelog] to database_changelog.txt at the
     * top of the music folder (Folkbox has no database directory on the
     * card). False if there's no music folder or it can't be written.
     */
    fun exportChangelog(ctx: Context): Boolean = runCatching {
        val tree = MusicTree.root(ctx) ?: return false
        val text = changelog(ctx)
        val root = MusicTree.rootId(tree)
        val existing = llm.slop.folkbox.FileOps.children(ctx, tree, root).firstOrNull { it.name == CHANGELOG }
        if (existing != null) {
            // Through a temp file and a rename: a card error part way leaves the old changelog whole.
            check(llm.slop.folkbox.FileOps.replaceDocument(ctx, tree, existing.id, text.toByteArray()) != null)
        } else {
            val uri = android.provider.DocumentsContract.createDocument(
                ctx.contentResolver, MusicTree.docUri(tree, root), "text/plain", CHANGELOG)!!
            ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
        }
    }.isSuccess

    const val CHANGELOG = "database_changelog.txt"

    /**
     * Import Modifications: [importChangelog] on database_changelog.txt from the top of the music
     * folder. How many tracks it updated, or null if there is no such file or it can't be read.
     */
    suspend fun importChangelogFile(ctx: Context, tree: Uri): Int? = withContext(Dispatchers.IO) {
        llm.slop.folkbox.FileOps.readTopText(ctx, tree, CHANGELOG)?.let { importChangelog(ctx, it) }
    }

    /** What to say after [importChangelogFile]: "Import Modifications: 12 songs". Rockbox says nothing. */
    fun importMessage(cat: llm.slop.folkbox.RbCatalog, n: Int?): String =
        if (n == null) cat.str("LANG_FAILED")
        else cat.str("LANG_TAGCACHE_IMPORT") + ": " + llm.slop.folkbox.SlopText.plural(llm.slop.folkbox.R.plurals.native_song_count, n)

    /** FAT date/time (Rockbox's mtime): date in the high 16 bits, time in the low. */
    private fun fatTime(ms: Long): Long {
        if (ms <= 0) return 0
        val c = java.util.Calendar.getInstance().apply { timeInMillis = ms }
        val y = c.get(java.util.Calendar.YEAR) - 1980
        if (y < 0) return 0
        val date = (y shl 9) or ((c.get(java.util.Calendar.MONTH) + 1) shl 5) or c.get(java.util.Calendar.DAY_OF_MONTH)
        val time = (c.get(java.util.Calendar.HOUR_OF_DAY) shl 11) or (c.get(java.util.Calendar.MINUTE) shl 5) or
            (c.get(java.util.Calendar.SECOND) / 2)
        return (date.toLong() shl 16) or time.toLong()
    }

    /**
     * Rockbox tagcache_import_changelog() ("Import Modifications"): for each
     * line whose filename is in the database and not changed here yet, take
     * its playcount, rating, playtime, lastplayed, commitid and lastelapsed.
     * Returns how many entries were updated.
     */
    fun importChangelog(ctx: Context, text: String): Int {
        val byPath = tracks.associateBy { "/" + it.id.substringAfter(':') }
        val memory = llm.slop.folkbox.PlaybackMemory(ctx)
        val tree = MusicTree.root(ctx)
        var n = 0
        val newCommits = HashMap<String, Int>()
        synchronized(stats) {
            for (line in text.lineSequence()) {
                if (line.startsWith("#") || line.isBlank()) continue
                val tags = parseChangelogLine(line)
                val t = byPath[tags["filename"] ?: continue] ?: continue
                val st = stats.getOrPut(t.id) { Stats() }
                if (st.dirty) continue
                st.dirty = true
                fun num(k: String) = tags[k]?.trim()?.toLongOrNull()?.takeIf { it >= 0 }
                num("playcount")?.let { st.playcount = it.coerceAtMost(Int.MAX_VALUE.toLong()).toInt() }
                // Rockbox ratings go 0..10 (setRating clamps the same way).
                num("rating")?.let { st.rating = it.coerceAtMost(10L).toInt() }
                num("playtime")?.let { st.playtime = it }
                num("lastplayed")?.let { st.lastplayed = it; if (it >= serial) serial = it + 1 }
                num("commitid")?.let { newCommits[t.id] = it.toInt() }
                num("lastelapsed")?.let { e -> tree?.let { memory.setResumePoint(MusicTree.docUri(it, t.id).toString(), e) } }
                n++
            }
        }
        if (newCommits.isNotEmpty()) {
            tracks = tracks.map { t -> newCommits[t.id]?.let { t.copyWithCommit(it) } ?: t }
            val maxCommit = newCommits.values.max()
            if (maxCommit >= commits) commits = maxCommit + 1
        }
        changed(ctx)
        return n
    }

    /** Rockbox read_tag(): name="value" pairs, with \" \\ and \n escapes. */
    fun parseChangelogLine(line: String): Map<String, String> {
        val out = HashMap<String, String>()
        var i = 0
        while (i < line.length) {
            while (i < line.length && line[i] == ' ') i++
            if (i >= line.length) break
            val start = i
            while (i < line.length && line[i] != '=' && line[i] != ' ') i++
            val name = line.substring(start, i).lowercase()
            while (i < line.length && line[i] != '"') i++
            if (i >= line.length - 1) break
            i++
            val v = StringBuilder()
            while (i < line.length) {
                val c = line[i]
                if (c == '\\' && i + 1 < line.length) {
                    v.append(if (line[i + 1] == 'n') '\n' else line[i + 1]); i += 2; continue
                }
                i++
                if (c == '"') break
                v.append(c)
            }
            out[name] = v.toString()
        }
        return out
    }

    internal class Child(val id: String, val name: String, val isDir: Boolean, val modified: Long, val size: Long)

    /** A folder's audio files and subfolders, or null when it cannot be listed (not the same as empty). */
    private fun children(ctx: Context, tree: Uri, dirId: String): List<Child>? {
        val out = mutableListOf<Child>()
        val cols = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_SIZE,
        )
        try {
            val cursor = ctx.contentResolver.query(
                DocumentsContract.buildChildDocumentsUriUsingTree(tree, dirId), cols, null, null, null,
            ) ?: return null
            cursor.use { c ->
                while (c.moveToNext()) {
                    val name = c.getString(1) ?: continue
                    if (name.startsWith(".")) continue
                    val mime = c.getString(2) ?: ""
                    val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    if (!isDir && !MusicTree.isAudio(name, mime)) continue
                    out += Child(c.getString(0), name, isDir, c.getLong(3), c.getLong(4))
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "list $dirId failed", e)
            return null
        }
        out.sortWith(compareBy<Child>({ !it.isDir }, { it.name.lowercase() }))
        return out
    }

    /** Tags via Rockbox's own parser (the same one playback uses). */
    private fun readTags(
        ctx: Context, tree: Uri, e: Child, dirId: String, dirName: String, path: String, commit: Int,
    ): Track {
        val t = RockboxTagFile.read(ctx, MusicTree.docUri(tree, e.id), name = e.name)?.tags
            // Untagged or unreadable: still listed, by file name (as Rockbox does).
            ?: return Track(e.id, dirId, dirName, path, "", "", "", "", "", "", 0, 0, 0, 0, 0, e.modified, e.size, commit)
        return Track(
            id = e.id, dir = dirId, dirName = dirName, path = path,
            title = t.title.trim(), artist = t.artist.trim(), album = t.album.trim(),
            albumArtist = t.albumArtist.trim(), genre = t.genre.trim(), composer = t.composer.trim(),
            // Rockbox uses -1 for "none"; the database uses 0.
            year = t.yearNum.coerceAtLeast(0), trackNum = t.trackNum.coerceAtLeast(0),
            discNum = t.discNum.coerceAtLeast(0),
            lengthMs = t.lengthMs, bitrate = t.bitrate,
            modified = e.modified, size = e.size, commitId = commit,
            comment = fit(t.comment.trim()), grouping = fit(t.grouping.trim()),
        )
    }

    /** [s] cut to [TAG_MAXLEN] bytes, as Rockbox's check_if_empty() cuts tags, without splitting a character. */
    internal fun fit(s: String): String {
        if (s.length * 3 <= TAG_MAXLEN) return s
        val b = s.toByteArray()
        if (b.size <= TAG_MAXLEN) return s
        var end = TAG_MAXLEN
        while (b[end].toInt() and 0xC0 == 0x80) end--
        return String(b, 0, end)
    }

    @Synchronized
    private fun write(f: File, list: List<Track> = tracks, commitsValue: Int = commits) {
        val tmp = File(f.path + ".tmp")
        val fos = java.io.FileOutputStream(tmp)
        DataOutputStream(fos.buffered()).use { o ->
            o.writeInt(VERSION)
            o.writeInt(commitsValue)
            o.writeLong(serial)
            o.writeInt(list.size)
            for (t in list) {
                for (s in listOf(t.id, t.dir, t.dirName, t.path, t.title, t.artist, t.album, t.albumArtist, t.genre, t.composer)) {
                    o.writeUTF(s.take(16000))
                }
                o.writeInt(t.year); o.writeInt(t.trackNum); o.writeInt(t.discNum)
                o.writeLong(t.lengthMs); o.writeInt(t.bitrate)
                o.writeLong(t.modified); o.writeLong(t.size); o.writeInt(t.commitId)
                val st = synchronized(stats) { stats[t.id] } ?: Stats()
                o.writeInt(st.playcount); o.writeInt(st.rating); o.writeLong(st.playtime)
                o.writeLong(st.lastplayed); o.writeBoolean(st.dirty)
                o.writeUTF(t.comment); o.writeUTF(t.grouping); o.writeBoolean(t.stale)
            }
            o.flush()
            fos.fd.sync() // on flash before the rename, so a power cut can't leave an empty file
        }
        // The previous file stays as tagdb.bin.bak, read if the new one turns out damaged.
        // A scan's checkpoint file needs no copy: a lost checkpoint only means rereading some tags.
        if (f.name == FILE && f.exists()) {
            val bak = File(f.path + ".bak")
            bak.delete()
            if (!f.renameTo(bak)) Log.w(TAG, "keeping ${bak.name} failed")
        }
        if (!tmp.renameTo(f)) Log.w(TAG, "saving ${f.name} failed")
    }

    private class Parsed(val commits: Int, val serial: Long, val tracks: List<Track>, val stats: Map<String, Stats>)

    /** False if [f] isn't a database this version can read. */
    private fun read(f: File): Boolean {
        val p = parse(f) ?: return false
        synchronized(stats) { stats.clear(); stats.putAll(p.stats); serial = p.serial }
        commits = p.commits
        tracks = p.tracks
        return true
    }

    private fun parse(f: File): Parsed? {
        DataInputStream(f.inputStream().buffered()).use { i ->
            val version = i.readInt()
            if (version !in 1..VERSION) return null
            val c = i.readInt()
            val ser = if (version >= 2) i.readLong() else 0L
            val n = i.readInt()
            val list = ArrayList<Track>(n)
            val st = HashMap<String, Stats>()
            repeat(n) {
                val s = Array(10) { i.readUTF() }
                val old = Track(
                    s[0], s[1], s[2], s[3], s[4], s[5], s[6], s[7], s[8], s[9],
                    i.readInt(), i.readInt(), i.readInt(), i.readLong(), i.readInt(),
                    i.readLong(), i.readLong(), i.readInt(),
                )
                if (version >= 2) {
                    val x = Stats(i.readInt(), i.readInt(), i.readLong(), i.readLong(), i.readBoolean())
                    if (x.playcount != 0 || x.rating != 0 || x.playtime != 0L || x.dirty) st[old.id] = x
                }
                list += if (version >= 3) old.with(i.readUTF(), i.readUTF(), i.readBoolean()) else old.with("", "", stale = true)
            }
            return Parsed(c, ser, list, st)
        }
    }

    suspend fun clear(ctx: Context) = withContext(Dispatchers.IO) {
        scanJob?.cancel()
        File(ctx.filesDir, FILE).delete()
        File(ctx.filesDir, PARTIAL).delete()
        File(ctx.filesDir, PARTIAL_FULL).delete()
        tracks = emptyList()
        commits = 0
        synchronized(stats) { stats.clear(); serial = 0 }
    }

    private const val TAG = "TagDb"
}
