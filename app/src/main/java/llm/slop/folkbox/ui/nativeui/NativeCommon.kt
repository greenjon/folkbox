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

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import llm.slop.folkbox.R
import llm.slop.folkbox.ShuffleBy
import llm.slop.folkbox.tr
import llm.slop.folkbox.ui.Doc
import llm.slop.folkbox.ui.MusicTree
import llm.slop.folkbox.ui.Queue
import llm.slop.folkbox.ui.TagReader
import llm.slop.folkbox.ui.Tags
import llm.slop.folkbox.ui.db.Track
import java.io.File
import java.security.MessageDigest

/** What's playing, read from the controller a few times a second. */
data class PlayState(
    val item: MediaItem? = null,
    val index: Int = 0,
    val count: Int = 0,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val playing: Boolean = false,
    val shuffle: Boolean = false,
    /** The chapter or cue track being heard. */
    val cue: llm.slop.folkbox.Cuesheet.Track? = null,
) {
    val fraction: Float get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

@Composable
fun rememberPlayState(controller: MediaController?, periodMs: Long = 250): PlayState {
    var s by remember { mutableStateOf(PlayState()) }
    LaunchedEffect(controller) {
        while (true) {
            val c = controller
            s = if (c == null || c.mediaItemCount == 0) PlayState() else PlayState(
                item = c.currentMediaItem,
                index = c.currentMediaItemIndex,
                count = c.mediaItemCount,
                positionMs = c.currentPosition.coerceAtLeast(0),
                durationMs = c.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0,
                playing = c.isPlaying || (c.playWhenReady && c.playbackState == Player.STATE_READY),
                shuffle = c.shuffleModeEnabled,
                cue = llm.slop.folkbox.SlopPlayer.current?.cueNow,
            )
            delay(periodMs)
        }
    }
    return s
}

/** Tags and art of [item], read with Rockbox's parser (and the Album Art setting). */
@Composable
fun rememberTags(item: MediaItem?, withArt: Boolean = true): Tags {
    val ctx = LocalContext.current
    val key = item?.mediaId to withArt
    val tags by produceState(lastTags?.takeIf { it.first == key }?.second ?: Tags(), key) {
        // produceState keeps its old value when the key changes: take the cached tags over it.
        lastTags?.takeIf { it.first == key }?.let { value = it.second; return@produceState }
        value = if (item == null) Tags() else runCatching { TagReader.read(ctx, item, withArt) }.getOrDefault(Tags())
        if (item != null) lastTags = key to value
    }
    return tags
}

/** The last tags read, so Now Playing opens with its cover at once instead of reading it again. */
private var lastTags: Pair<Pair<String?, Boolean>, Tags>? = null

fun titleOf(item: MediaItem, tags: Tags): String =
    tags.title.ifEmpty { item.mediaMetadata.title?.toString().orEmpty() }.ifEmpty { item.mediaId.substringAfterLast('/').substringBeforeLast('.') }

fun artistOf(item: MediaItem, tags: Tags): String =
    item.mediaMetadata.artist?.toString().orEmpty().ifEmpty { tags.artist }.ifEmpty { tags.albumArtist }

/** What's playing by title and artist: the chapter's or cue track's own, else the file's. */
fun PlayState.titleOf(item: MediaItem, tags: Tags): String = cue?.title?.ifEmpty { null } ?: llm.slop.folkbox.ui.nativeui.titleOf(item, tags)

fun PlayState.artistOf(item: MediaItem, tags: Tags): String = cue?.performer?.ifEmpty { null } ?: llm.slop.folkbox.ui.nativeui.artistOf(item, tags)

fun formatTime(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, (s / 60) % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

fun formatLength(ms: Long): String {
    val m = (ms / 60000).toInt()
    return if (m >= 60) tr(R.string.native_hours_minutes, m / 60, m % 60) else tr(R.string.native_minutes, m)
}

/** A database track as something to play, as Classic's database browser makes it. */
fun Track.toItem(ctx: Context): MediaItem? {
    val tree = MusicTree.root(ctx) ?: return null
    val base = MusicTree.item(tree, Doc(id, name, false), Doc(dir, dirName, true))
    return base.buildUpon().setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(title.ifEmpty { name.substringBeforeLast('.') })
            .setArtist(artist.ifEmpty { null })
            .setAlbumTitle(album.ifEmpty { null })
            .build()
    ).build()
}

/**
 * Plays [items] from [start], asking first when Rockbox would (Warn When Erasing Dynamic Playlist).
 * [shuffle] (the Shuffle buttons) turns Shuffle on; a plain play leaves the setting as it is, as
 * Rockbox's browser does.
 */
fun play(ctx: Context, nnav: NativeNav, controller: MediaController?, items: List<MediaItem>, start: Int = 0, shuffle: Boolean = false, open: Boolean = true) {
    val c = controller ?: return
    if (items.isEmpty()) return
    val go = {
        if (shuffle) c.shuffleModeEnabled = true
        // The Shuffle buttons start at a random song, or with Shuffle By at the start of a random album or artist.
        val by = llm.slop.folkbox.SettingsStore.get(ctx).int(llm.slop.folkbox.FolkboxSettings.SHUFFLE_BY)
        Queue.play(c, items, when {
            !shuffle -> start
            by == ShuffleBy.ALBUMS || by == ShuffleBy.ARTISTS ->
                ShuffleBy.order(by, items, null, kotlin.random.Random.Default, ShuffleBy::keyOf).first().let { f -> items.indexOfFirst { it === f } }
            else -> items.indices.random()
        })
        if (open) songStarted(ctx, nnav)
    }
    if (Queue.warnOnErase(ctx)) nnav.confirm = ctx.let { llm.slop.folkbox.SettingsStore.get(it).catalog.str("LANG_WARN_ERASEDYNPLAYLIST_PROMPT") } to go
    else go()
}

/** A song you chose has started: Now Playing opens, unless Open Now Playing When a Song Starts is off. */
fun songStarted(ctx: Context, nnav: NativeNav) {
    if (llm.slop.folkbox.SettingsStore.get(ctx).int(llm.slop.folkbox.FolkboxSettings.OPEN_NOW_PLAYING) != 0) nnav.openNowPlaying()
}

/**
 * Small album covers for lists and grids: decoded once from the track (embedded art or the
 * folder's image, per the Album Art setting) and kept on disk, so a grid of covers doesn't read
 * every file again.
 */
object Thumbs {
    private const val PX = 320
    /** For a cover as wide as a phone (Album Cover Size: Large). */
    private const val LARGE_PX = 800
    fun largeKey(key: String) = "$key|large"
    private val memory = object : LruCache<String, ImageBitmap>(24 shl 20) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.asAndroidBitmap().allocationByteCount
    }
    private val none = java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap<String, Boolean>())
    /** Two reads at a time: a fast fling through a grid doesn't queue hundreds. */
    private val gate = Semaphore(2)

    fun cached(key: String): ImageBitmap? = memory[key]

    suspend fun load(ctx: Context, key: String, large: Boolean = false, item: () -> MediaItem?): ImageBitmap? = withContext(Dispatchers.IO) {
        memory[key]?.let { return@withContext it }
        if (key in none) return@withContext null
        val file = File(ctx.cacheDir, "thumbs/" + md5(key) + ".jpg")
        if (file.exists()) {
            BitmapFactory.decodeFile(file.path)?.asImageBitmap()?.let { memory.put(key, it); return@withContext it }
        }
        gate.withPermit {
            memory[key]?.let { return@withPermit it }   // another row or a car asked for it at the same time
            val it = item() ?: return@withPermit null
            val art = runCatching { TagReader.read(ctx, it, withArt = true).art }.getOrNull()
            if (art == null) { none += key; return@withPermit null }
            val src = art.asAndroidBitmap()
            val scale = (if (large) LARGE_PX else PX).toFloat() / maxOf(src.width, src.height)
            val bmp = if (scale < 1f) Bitmap.createScaledBitmap(src, (src.width * scale).toInt().coerceAtLeast(1), (src.height * scale).toInt().coerceAtLeast(1), true) else src
            save(file, bmp)
            bmp.asImageBitmap().also { b -> memory.put(key, b) }
        }
    }

    /** The cover as a file, made if it isn't there, for other apps (CoverProvider.kt). */
    suspend fun file(ctx: Context, key: String, item: () -> MediaItem?): File? = withContext(Dispatchers.IO) {
        val f = File(ctx.cacheDir, "thumbs/" + md5(key) + ".jpg")
        if (f.exists()) return@withContext f
        val bmp = load(ctx, key, item = item)?.asAndroidBitmap() ?: return@withContext null
        // In memory but no longer on disk (Android cleared the cache).
        if (!f.exists()) save(f, bmp)
        f.takeIf { it.exists() }
    }

    /** Through a temp file: a car asks for one album's cover once per song, and must never read a half-written one. */
    private fun save(f: File, bmp: Bitmap) {
        runCatching {
            f.parentFile?.mkdirs()
            val tmp = File.createTempFile("cover", null, f.parentFile)
            try {
                tmp.outputStream().use { o -> bmp.compress(Bitmap.CompressFormat.JPEG, 88, o) }
                tmp.renameTo(f)
            } finally {
                tmp.delete()
            }
        }
    }

    private fun md5(s: String) = MessageDigest.getInstance("MD5").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
}

/** An album's cover key: its folder (covers are per folder in Rockbox) or the album. */
fun Track.coverKey() = "$dir|$album"

// In the covers below produceState keeps the old picture when the key changes, so each key loads its own (from memory at once).

/** A cover from a database track, or a tinted square with a record when there's none. */
@Composable
fun Cover(track: Track?, size: Dp, radius: Dp = 12.dp, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val key = track?.coverKey()
    val art by produceState(key?.let { Thumbs.cached(it) }, key) {
        value = if (track == null || key == null) null else Thumbs.load(ctx, key) { track.toItem(ctx) }
    }
    CoverImage(art, size, radius, modifier)
}

/** A cover from any playable item (a file in a folder, a queue line). */
@Composable
fun ItemCover(item: MediaItem?, size: Dp, radius: Dp = 12.dp, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val key = item?.let { it.requestMetadata.extras?.getString(MusicTree.EXTRA_DIR) ?: it.mediaId }
    val art by produceState(key?.let { Thumbs.cached(it) }, key) {
        value = if (item == null || key == null) null else Thumbs.load(ctx, key) { item }
    }
    CoverImage(art, size, radius, modifier)
}

@Composable
fun CoverImage(art: ImageBitmap?, size: Dp, radius: Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(radius)
    if (art != null) {
        Image(art, null, modifier.size(size).clip(shape), contentScale = ContentScale.Crop)
    } else {
        Box(modifier.size(size).clip(shape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
            Icon(NIcons.Disc, null, Modifier.size(size * 0.45f), tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.6f))
        }
    }
}

/** Fills the space with a cover; used where the size comes from the layout. */
@Composable
fun FillCover(art: ImageBitmap?, radius: Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(radius)
    if (art != null) Image(art, null, modifier.fillMaxSize().clip(shape), contentScale = ContentScale.Crop)
    else Box(modifier.fillMaxSize().clip(shape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
        Icon(NIcons.Disc, null, Modifier.fillMaxSize(0.4f), tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.6f))
    }
}
