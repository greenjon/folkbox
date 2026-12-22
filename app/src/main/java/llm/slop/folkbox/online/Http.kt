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
package llm.slop.folkbox.online

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

/**
 * GET requests for Online Info (docs/online-info-plan.md): HTTPS only, a
 * User-Agent naming Folkbox, at most one MusicBrainz request a second, and
 * every answer kept in [cache] (a miss too, for less time). A failure to
 * reach a service throws [IOException] and is not cached.
 */
class Http(
    private val userAgent: String,
    private val cache: OnlineCache?,
    private val fetch: (String, String) -> Pair<Int, String> = ::fetchUrl,
    private val now: () -> Long = System::currentTimeMillis,
    private val sleep: (Long) -> Unit = Thread::sleep,
) {
    private val mbLock = Any()
    private var lastMb = Long.MIN_VALUE / 2

    /** The body, or null when the service has nothing (404, or a cached miss). */
    fun get(url: String): String? {
        require(url.startsWith("https://")) { "HTTPS only" }
        cache?.get(url)?.let { return it.body }
        val (code, body) = if (url.startsWith(MB)) synchronized(mbLock) {
            fun once(): Pair<Int, String> {
                val wait = lastMb + MB_GAP_MS - now()
                if (wait > 0) sleep(wait)
                return try { fetch(url, userAgent) } finally { lastMb = now() }
            }
            // 503 is MusicBrainz's "slow down" (and "busy"): one more try after a pause.
            once().let { if (it.first == 503) { sleep(MB_RETRY_MS); once() } else it }
        } else fetch(url, userAgent)
        return when (code) {
            in 200..299 -> body.also { cache?.put(url, it) }
            404 -> null.also { cache?.putMiss(url) }
            else -> throw IOException("HTTP $code")
        }
    }

    companion object {
        const val MB = "https://musicbrainz.org/"
        const val MB_GAP_MS = 1100L
        const val MB_RETRY_MS = 2000L
        private const val TIMEOUT_MS = 10_000

        fun enc(s: String): String = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

        fun fetchUrl(url: String, userAgent: String): Pair<Int, String> {
            val c = URL(url).openConnection() as HttpURLConnection
            try {
                c.connectTimeout = TIMEOUT_MS
                c.readTimeout = TIMEOUT_MS
                c.instanceFollowRedirects = true
                c.setRequestProperty("User-Agent", userAgent)
                c.setRequestProperty("Accept", "application/json")
                val code = c.responseCode
                val stream = if (code in 200..299) c.inputStream else c.errorStream
                val body = stream?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
                return code to body
            } finally {
                c.disconnect()
            }
        }
    }
}

/**
 * Answers kept on disk, one file per URL. Found answers last [okMs], misses
 * [missMs], and the whole cache stays under [maxBytes]. The first line of a file is "ok <time>" or "miss <time>".
 */
class OnlineCache(
    private val dir: File,
    private val now: () -> Long = System::currentTimeMillis,
    private val okMs: Long = 30L * DAY,
    private val missMs: Long = 7L * DAY,
    private val maxBytes: Long = 4L * 1024 * 1024,
) {
    class Hit(val body: String?)

    private fun fileOf(key: String): File {
        val d = MessageDigest.getInstance("SHA-1").digest(key.toByteArray())
        return File(dir, d.joinToString("") { "%02x".format(it) })
    }

    fun get(key: String): Hit? = synchronized(this) {
        val f = fileOf(key)
        val text = runCatching { f.readText() }.getOrNull() ?: return null
        val nl = text.indexOf('\n').let { if (it < 0) text.length else it }
        val head = text.substring(0, nl).split(' ')
        val time = head.getOrNull(1)?.toLongOrNull() ?: return null
        val ok = head[0] == "ok"
        if (now() - time > (if (ok) okMs else missMs)) { f.delete(); return null }
        Hit(if (ok) text.substring(minOf(nl + 1, text.length)) else null)
    }

    fun put(key: String, body: String) = write(key, "ok ${now()}\n$body")
    fun putMiss(key: String) = write(key, "miss ${now()}\n")

    private fun write(key: String, text: String) = synchronized(this) {
        runCatching {
            dir.mkdirs()
            val f = fileOf(key)
            val tmp = File(dir, f.name + ".tmp")
            tmp.writeText(text)
            if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
            trim()
        }
        Unit
    }

    /** Over [maxBytes], the oldest answers go first: entries are only read again for tracks opened again. */
    private fun trim() {
        val files = dir.listFiles() ?: return
        var total = files.sumOf { it.length() }
        if (total <= maxBytes) return
        for (f in files.sortedBy { it.lastModified() }) {
            if (total <= maxBytes * 3 / 4) break
            total -= f.length()
            f.delete()
        }
    }

    fun clear() = synchronized(this) { dir.listFiles()?.forEach { it.delete() }; Unit }

    /** Bytes on disk. */
    fun size(): Long = dir.listFiles()?.sumOf { it.length() } ?: 0L

    companion object { const val DAY = 24L * 60 * 60 * 1000 }
}
