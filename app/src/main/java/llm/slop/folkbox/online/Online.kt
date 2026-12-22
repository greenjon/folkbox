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

import android.content.Context
import llm.slop.folkbox.FolkboxSettings
import llm.slop.folkbox.Languages
import llm.slop.folkbox.SettingsStore
import java.io.File

/**
 * Online Info on Android: the setting (off by default; nothing goes online
 * while it's off), the cache in Folkbox's own cache folder, and the clients.
 */
object Online {
    @Volatile private var http: Http? = null

    fun enabled(ctx: Context): Boolean = SettingsStore.get(ctx).int(FolkboxSettings.ONLINE_INFO) != 0

    // cacheDir: Android may clear it when space runs low, and it stays out of Auto Backup.
    fun cache(ctx: Context) = OnlineCache(File(ctx.applicationContext.cacheDir, "online"))

    private fun http(ctx: Context): Http = http ?: synchronized(this) {
        http ?: run {
            val v = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "0"
            Http("Folkbox/$v ( https://folkbox.greenjon.com )", cache(ctx)).also { http = it }
        }
    }

    /** Null while Online Info is off. */
    fun lrclib(ctx: Context): Lrclib? = if (enabled(ctx)) Lrclib(http(ctx)) else null

    /** Null while Online Info is off. */
    fun musicInfo(ctx: Context): MusicInfo? = if (enabled(ctx)) MusicInfo(http(ctx), wikiLanguage(ctx)) else null

    /** The Wikipedia for the language Folkbox shows: "de" for German, "pt" for Brazilian Portuguese. */
    fun wikiLanguage(ctx: Context): String {
        val store = SettingsStore.get(ctx)
        val file = Languages.effective(ctx, store.catalog.byCfg["lang"]?.let { store.text(it) } ?: "")
        val locale = Languages.all(ctx).firstOrNull { it.file == file }?.locale ?: "en"
        return when (val l = locale.substringBefore('_').lowercase()) {
            "iw" -> "he"; "nb" -> "no"; "" -> "en"
            else -> l
        }
    }

    fun clearCache(ctx: Context) = cache(ctx).clear()
}
