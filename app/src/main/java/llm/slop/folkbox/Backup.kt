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
import android.provider.DocumentsContract
import android.util.Log
import llm.slop.folkbox.ui.MusicTree
import llm.slop.folkbox.ui.db.SmartPlaylists
import llm.slop.folkbox.ui.db.TagDb
import llm.slop.folkbox.ui.nativeui.SmartStore
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Backup and restore in one step (docs/backup-plan.md): a ZIP of the files Folkbox keeps in
 * Rockbox's own formats, no format of its own. Restore replaces settings, bookmarks and
 * shortcuts, imports ratings and play counts as Rockbox's Import Modifications does, and only
 * adds playlists and playback logs that aren't there, so it never overwrites a playlist.
 */
object Backup {
    /** Files in the app's folder that go in the backup as they are. */
    private val FILES = Regex(
        """config\.cfg|sound-\w+\.cfg|theme-[\w-]+\.cfg|lastfm_scrobbler\.cfg|lrcplayer\.cfg|shortcuts\.txt|""" +
            """most-recent\.bmark"""
    )
    /** Playback logs: added on restore only where there's none, as they grow over time. */
    private val LOGS = Regex("""playback(_\d{4}|_old)?\.log""")
    private const val BOOKMARKS = "bookmarks/"
    private const val PLAYLISTS = "Playlists/"
    /** The playing queue, as a playlist; restored into the catalog under this name. */
    const val CURRENT = "current_playlist.m3u8"

    class Result(val changelog: Int, val playlists: Int, val noDatabase: Boolean)

    /** Writes the backup to [out]. */
    fun write(ctx: Context, out: OutputStream) {
        val dir = ctx.filesDir
        ZipOutputStream(out.buffered()).use { zip ->
            fun put(name: String, bytes: ByteArray) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
            dir.listFiles()?.sortedBy { it.name }?.forEach { f ->
                if (f.isFile && (FILES.matches(f.name) || LOGS.matches(f.name))) put(f.name, f.readBytes())
            }
            File(dir, "bookmarks").listFiles()?.sortedBy { it.name }?.forEach { f ->
                if (f.isFile && f.name.endsWith(".bmark")) put(BOOKMARKS + f.name, f.readBytes())
            }
            if (TagDb.tracks.isNotEmpty()) put(TagDb.CHANGELOG, TagDb.changelog(ctx).toByteArray())
            currentPlaylist(ctx)?.let { put(CURRENT, PlaylistFiles.content(CURRENT, it)) }
            val tree = MusicTree.root(ctx)
            val catalog = tree?.let { PlaylistFiles.catalogDir(ctx, it, create = false) }
            if (tree != null && catalog != null) playlists(ctx, tree, catalog, PLAYLISTS) { name, bytes -> put(name, bytes) }
            // The smart playlists, kept beside the music (only their block is restored: see [restoreSmart]).
            tree?.let { FileOps.readTopText(ctx, it, SmartPlaylists.FILE) }?.let { put(SmartPlaylists.FILE, it.toByteArray()) }
        }
    }

    /** The playing queue's tracks, in play order, as Rockbox paths. */
    private fun currentPlaylist(ctx: Context): List<String>? =
        PlaybackMemory(ctx).loadPlaylist()?.items?.mapNotNull { item ->
            (item.localConfiguration?.uri ?: item.requestMetadata.mediaUri)?.let(PlaybackMemory::pathOf)
        }?.takeIf { it.isNotEmpty() }

    private fun playlists(ctx: Context, tree: Uri, dirId: String, prefix: String, put: (String, ByteArray) -> Unit) {
        for (c in FileOps.children(ctx, tree, dirId)) {
            if (c.name.startsWith(".")) continue
            if (c.isDir) playlists(ctx, tree, c.id, prefix + c.name + "/", put)
            else if (PlaylistFiles.isPlaylist(c.name)) runCatching {
                ctx.contentResolver.openInputStream(MusicTree.docUri(tree, c.id))!!.use { it.readBytes() }
            }.getOrNull()?.let { put(prefix + c.name, it) }
        }
    }

    /** The entries of a backup Folkbox can restore, by name; null if [input] isn't a ZIP with any. */
    fun read(input: InputStream): Map<String, ByteArray>? {
        val out = LinkedHashMap<String, ByteArray>()
        runCatching {
            ZipInputStream(input.buffered()).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    if (!e.isDirectory && restorable(e.name)) out[e.name] = zip.readBytes()
                }
            }
        }.onFailure { Log.w("Folkbox", "can't read backup", it) }
        return out.takeIf { it.isNotEmpty() }
    }

    /** Only names Folkbox writes: nothing reaches outside its folders. */
    fun restorable(name: String): Boolean {
        if (name.split('/').any { it.isEmpty() || it == "." || it == ".." || it.startsWith(".") }) return false
        return FILES.matches(name) || LOGS.matches(name) || name == TagDb.CHANGELOG || name == CURRENT || name == SmartPlaylists.FILE ||
            (name.startsWith(BOOKMARKS) && name.count { it == '/' } == 1 && name.endsWith(".bmark")) ||
            (name.startsWith(PLAYLISTS) && PlaylistFiles.isPlaylist(name.substringAfterLast('/')))
    }

    /**
     * The file part of a restore, off the main thread: settings files, bookmarks and shortcuts
     * replaced, playback logs and playlists added where missing. Returns how many playlists
     * were added. [config.cfg] and the ratings are for [finish], on the main thread.
     */
    fun restoreFiles(ctx: Context, entries: Map<String, ByteArray>): Int {
        val dir = ctx.filesDir
        for ((name, bytes) in entries) {
            when {
                name == "config.cfg" -> {}
                FILES.matches(name) -> FileOps.writeFileAtomic(File(dir, name), bytes)
                LOGS.matches(name) -> File(dir, name).let { if (!it.exists()) FileOps.writeFileAtomic(it, bytes) }
                name.startsWith(BOOKMARKS) -> File(dir, "bookmarks").let { it.mkdirs(); FileOps.writeFileAtomic(File(it, name.removePrefix(BOOKMARKS)), bytes) }
            }
        }
        val tree = MusicTree.root(ctx) ?: return 0
        if (!PlaylistFiles.writable(ctx, tree)) return 0
        val catalog = PlaylistFiles.catalogDir(ctx, tree, create = true) ?: return 0
        var added = 0
        for ((name, bytes) in entries) {
            val rel = when {
                name.startsWith(PLAYLISTS) -> name.removePrefix(PLAYLISTS)
                name == CURRENT -> CURRENT
                else -> continue
            }
            if (addPlaylist(ctx, tree, catalog, rel, bytes)) added++
        }
        return added
    }

    /**
     * Smart playlists from the backup's tagnavi_custom.config that the music folder's file doesn't
     * have (by name) are added to it, as playlists are; the file's other lines are the user's own and
     * stay as they are. Returns how many were added.
     */
    suspend fun restoreSmart(ctx: Context, entries: Map<String, ByteArray>): Int {
        val saved = entries[SmartPlaylists.FILE]?.let { SmartPlaylists.read(String(it, Charsets.UTF_8)) }.orEmpty()
        if (saved.isEmpty()) return 0
        var added = 0
        val ok = SmartStore.save(ctx) { now ->
            val names = now.map { it.name }.toSet()
            val more = saved.filter { it.name !in names }.take((SmartPlaylists.MAX_LISTS - now.size).coerceAtLeast(0))
            added = more.size
            if (more.isEmpty()) null else now + more
        }
        return if (ok) added else 0
    }

    /** Writes the playlist at [rel] in the catalog, making its folders, unless one is there already. */
    private fun addPlaylist(ctx: Context, tree: Uri, catalog: String, rel: String, bytes: ByteArray): Boolean = runCatching {
        var parent = catalog
        val parts = rel.split('/')
        for (folder in parts.dropLast(1)) {
            parent = FileOps.children(ctx, tree, parent).firstOrNull { it.isDir && it.name == folder }?.id
                ?: DocumentsContract.getDocumentId(DocumentsContract.createDocument(ctx.contentResolver,
                    MusicTree.docUri(tree, parent), DocumentsContract.Document.MIME_TYPE_DIR, folder)!!)
        }
        val name = parts.last()
        if (FileOps.children(ctx, tree, parent).any { it.name == name }) return false
        val uri = DocumentsContract.createDocument(ctx.contentResolver, MusicTree.docUri(tree, parent), "audio/x-mpegurl", name)!!
        ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(bytes) }
        true
    }.getOrDefault(false)

    /** The rest of a restore, on the main thread: ratings and play counts, then the settings. */
    fun finish(ctx: Context, entries: Map<String, ByteArray>, playlists: Int): Result {
        val changelog = entries[TagDb.CHANGELOG]?.let { String(it, Charsets.UTF_8) }
        val noDatabase = changelog != null && TagDb.tracks.isEmpty()
        val n = if (changelog != null && !noDatabase) TagDb.importChangelog(ctx, changelog) else 0
        entries["config.cfg"]?.let { bytes ->
            // The per-output sets and This Device were restored as files: keep their listeners from
            // treating the new settings as a change made by hand, then bring them in step.
            OutputSets.quiet = true
            BluetoothAutoplay.quiet = true
            try {
                SettingsStore.get(ctx).replaceAll(String(bytes, Charsets.UTF_8))
            } finally {
                OutputSets.quiet = false
                BluetoothAutoplay.quiet = false
                OutputSets.afterRestore(ctx)
                BluetoothAutoplay.afterRestore(ctx)
            }
        }
        return Result(n, playlists, noDatabase)
    }

    /** "folkbox-backup-2026-12-22.zip". */
    fun fileName(): String =
        "folkbox-backup-" + java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date()) + ".zip"
}
