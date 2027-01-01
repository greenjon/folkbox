/*
 * Folkbox - https://github.com/greenjon/folkbox
 * Copyright (C) 2026 greenjon and the Folkbox contributors
 *
 * Derived from Rockbox (https://www.rockbox.org/):
 *   apps/playback.c - Copyright (C) 2005-2007 Miika Pekkarinen; 2007-2008 Nicolas Pennequin; 2011      Michael Sevakis
 *   apps/playlist.c - Copyright (C) 2002 by wavey@wavey.org
 * and the other Rockbox contributors (third_party/rockbox/docs/CREDITS).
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
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

/**
 * What playback remembers between runs, as Rockbox does:
 * - the current playlist and position (Rockbox's playlist control file and
 *   global_status resume info), so playback can be resumed;
 * - per-track resume points for Automatic Resume (Rockbox keeps these in the
 *   database as lastelapsed/lastoffset);
 * - the playback log (Rockbox's /.rockbox/playback.log).
 */
class PlaybackMemory(private val context: Context) {

    // ---- Playlist resume ----------------------------------------------------

    class Saved(
        val items: List<MediaItem>,
        /** Natural (unshuffled) order, as indices into [items]. */
        val original: List<Int>,
        val shuffled: Boolean,
        val index: Int,
        val positionMs: Long,
        /** Per item, as saved; empty in files from before these were kept. */
        val queued: List<Boolean> = emptyList(),
        val inserted: List<Boolean> = emptyList(),
        val lastInsertPos: Int = -1,
        val playlistModified: Boolean = false,
        /** Whether the file has the fields below; those from 1.14.0 and before don't. */
        val startKept: Boolean = false,
        /** The folder the playlist started from, for Auto-Change Directory. */
        val startFolder: FolderWalk.Start? = null,
        val addedSinceStart: Boolean = false,
        val droppedIds: List<String> = emptyList(),
    )

    private val playlistFile = File(context.filesDir, PLAYLIST_FILE)

    /**
     * Saves the queue on a background thread, in call order: it happens at
     * every track change, and a long playlist is a megabyte of JSON. The lists
     * must be the caller's own copies.
     */
    fun savePlaylist(
        items: List<MediaItem>, original: List<Int>, shuffled: Boolean, index: Int, positionMs: Long,
        queued: List<Boolean> = emptyList(), inserted: List<Boolean> = emptyList(),
        lastInsertPos: Int = -1, playlistModified: Boolean = false,
        startFolder: FolderWalk.Start? = null, addedSinceStart: Boolean = false, droppedIds: List<String> = emptyList(),
    ) = writer.execute {
        try {
            val rest = JSONObject()
                .put("original", JSONArray(original))
                .put("shuffled", shuffled)
                .put("index", index)
                .put("position", positionMs)
                .put("lastInsertPos", lastInsertPos)
                .put("modified", playlistModified)
                .put("startTree", startFolder?.tree.orEmpty())
                .put("startDir", startFolder?.dir.orEmpty())
                .put("addedSinceStart", addedSinceStart)
                .put("dropped", JSONArray(droppedIds))
                .toString()
            val json = "{\"items\":" + itemsJson(items, queued, inserted) + "," + rest.substring(1)
            FileOps.writeFileAtomic(playlistFile, json)
        } catch (e: Exception) {
            Log.w(TAG, "can't save resume info", e)
        }
    }

    // The "items" array of the last save, reused while the queue's tracks are the same (writer thread only).
    private var savedItems: List<MediaItem> = emptyList()
    private var savedQueued: List<Boolean> = emptyList()
    private var savedInserted: List<Boolean> = emptyList()
    private var savedJson: String? = null

    private fun itemsJson(items: List<MediaItem>, queued: List<Boolean>, inserted: List<Boolean>): String {
        savedJson?.let { json ->
            if (items.size == savedItems.size && items.indices.all { items[it] === savedItems[it] } &&
                queued == savedQueued && inserted == savedInserted) return json
        }
        val arr = JSONArray()
        for ((i, item) in items.withIndex()) {
            val o = JSONObject()
            if (queued.getOrNull(i) == true) o.put("queued", true)
            if (inserted.getOrNull(i) == true) o.put("inserted", true)
            o.put("id", item.mediaId)
            (item.localConfiguration?.uri ?: item.requestMetadata.mediaUri)?.let { o.put("uri", it.toString()) }
            item.mediaMetadata.title?.let { o.put("title", it.toString()) }
            item.mediaMetadata.artist?.let { o.put("artist", it.toString()) }
            item.requestMetadata.extras?.let { b ->
                val ex = JSONObject()
                for (k in b.keySet()) b.getString(k)?.let { ex.put(k, it) }
                o.put("extras", ex)
            }
            arr.put(o)
        }
        return arr.toString().also {
            savedItems = items
            savedQueued = queued
            savedInserted = inserted
            savedJson = it
        }
    }

    /** Waits until every save asked for so far is on disk. */
    fun flush() {
        writer.submit {}.get()
    }

    fun loadPlaylist(): Saved? = try {
        flush()   // the service can be recreated while a save is still queued
        if (!playlistFile.exists()) null else {
            val root = JSONObject(playlistFile.readText())
            val arr = root.getJSONArray("items")
            val queued = ArrayList<Boolean>()
            val inserted = ArrayList<Boolean>()
            val items = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                queued += o.optBoolean("queued")
                inserted += o.optBoolean("inserted")
                val uri = o.optString("uri").takeIf { it.isNotEmpty() }?.let(Uri::parse)
                val extras = o.optJSONObject("extras")?.let { ex ->
                    Bundle().apply { ex.keys().forEach { k -> putString(k, ex.getString(k)) } }
                }
                MediaItem.Builder()
                    .setMediaId(o.optString("id").ifEmpty { o.optString("uri") })  // "Open with" saved none up to 1.13
                    .setUri(uri)
                    .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).setExtras(extras).build())
                    .setMediaMetadata(MediaMetadata.Builder()
                        .setTitle(o.optString("title").takeIf { it.isNotEmpty() })
                        .setArtist(o.optString("artist").takeIf { it.isNotEmpty() })
                        .build())
                    .build()
            }
            val orig = root.optJSONArray("original")?.let { a -> (0 until a.length()).map { a.getInt(it) } }
                ?: items.indices.toList()
            if (items.isEmpty()) null
            else Saved(items, orig, root.optBoolean("shuffled"), root.optInt("index"), root.optLong("position"),
                queued, inserted, root.optInt("lastInsertPos", -1), root.optBoolean("modified"),
                startKept = root.has("startDir"),
                startFolder = root.optString("startDir").takeIf { it.isNotEmpty() }
                    ?.let { FolderWalk.Start(root.optString("startTree"), it) },
                addedSinceStart = root.optBoolean("addedSinceStart"),
                droppedIds = root.optJSONArray("dropped")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty())
        }
    } catch (e: Exception) {
        Log.w(TAG, "can't read resume info", e)
        null
    }

    fun clearPlaylist() = writer.execute { playlistFile.delete() }

    // ---- Automatic Resume (per track) ---------------------------------------

    private val points = context.getSharedPreferences("autoresume", Context.MODE_PRIVATE)

    fun resumePoint(key: String): Long = points.getLong(key, 0L)

    fun setResumePoint(key: String, ms: Long) {
        if (ms > 0) points.edit().putLong(key, ms).apply() else points.edit().remove(key).apply()
    }

    // ---- Playback log ---------------------------------------------------------

    private val logFile = File(context.filesDir, "playback.log")

    /** Rockbox allocate_playback_log(): rotate past 512 KB, mark the start. */
    fun startLog() {
        // Once per process: the service is recreated whenever the app is reopened.
        if (logStarted) return
        logStarted = true
        try {
            if (logFile.exists() && logFile.length() > LOG_MAX_BYTES) {
                var n = 1
                while (File(context.filesDir, "playback_%04d.log".format(n)).exists()) n++
                logFile.renameTo(File(context.filesDir, "playback_%04d.log".format(n)))
            }
            val stamp = java.text.SimpleDateFormat("yyyyMMdd' Time 'HHmmss", java.util.Locale.US)
                .format(java.util.Date())
            logFile.appendText("# Started Ver. Folkbox $stamp\n")
        } catch (e: Exception) {
            Log.w(TAG, "playback log", e)
        }
    }

    /** Rockbox add_playbacklog(): "timestamp:elapsed:length:path" for tracks played > 0.5 s. */
    fun log(path: String, elapsedMs: Long, lengthMs: Long) {
        if (elapsedMs <= LOG_MIN_ELAPSED_MS) return
        try {
            // Rockbox: mktime(get_time()), the clock's local time as if it were UTC.
            val now = System.currentTimeMillis()
            val local = (now + java.util.TimeZone.getDefault().getOffset(now)) / 1000
            logFile.appendText("$local:$elapsedMs:$lengthMs:$path\n")
        } catch (e: Exception) {
            Log.w(TAG, "playback log", e)
        }
    }

    companion object {
        private const val TAG = "PlaybackMemory"
        private const val PLAYLIST_FILE = "resume_playlist.json"

        /** Is there a saved queue to go on with? */
        fun hasPlaylist(context: Context) = File(context.filesDir, PLAYLIST_FILE).length() > 0

        @Volatile private var logStarted = false
        /** One per process, so saves stay in order across service restarts. */
        private val writer = Executors.newSingleThreadExecutor { Thread(it, "resume-writer") }
        private const val LOG_MAX_BYTES = 511L shl 10
        private const val LOG_MIN_ELAPSED_MS = 500L

        /** A Rockbox-style path for a track: "/Music/Album/01.flac" for storage URIs. */
        fun pathOf(uri: Uri): String {
            if (uri.scheme == "file") return uri.path ?: uri.toString()
            val doc = runCatching { android.provider.DocumentsContract.getDocumentId(uri) }.getOrNull()
                ?: return uri.toString()
            return "/" + doc.substringAfter(':')
        }
    }
}
