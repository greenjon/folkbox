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

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import llm.slop.folkbox.ui.db.TagDb
import llm.slop.folkbox.ui.nativeui.Thumbs
import llm.slop.folkbox.ui.nativeui.coverKey
import llm.slop.folkbox.ui.nativeui.toItem
import java.io.File
import java.io.FileNotFoundException

/**
 * Small album covers for [MediaTree]'s lists, by a song's document ID, and its letters as pictures
 * ([CoverTile]); a song without a cover gets a record. Not exported: only the apps
 * [PlaybackService] lets browse the library are granted it ([grant]).
 */
class CoverProvider : ContentProvider() {
    override fun onCreate() = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val ctx = context ?: throw FileNotFoundException()
        val p = uri.pathSegments
        if (mode != "r" || p.firstOrNull() != PATH) throw FileNotFoundException(uri.toString())
        val file = when {
            p.size == 2 -> cover(ctx, p[1])
            p.size == 3 && p[1] == LETTER && p[2].length in 1..3 -> CoverTile.letter(ctx, p[2])
            else -> null
        } ?: throw FileNotFoundException(uri.toString())
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    /** The cover of the song [id], a record if it has none; null if the library has no such song. */
    private fun cover(ctx: Context, id: String): File? = runBlocking {
        TagDb.load(ctx)
        withTimeoutOrNull(5_000) { while (!TagDb.loaded) delay(50) }
        TagDb.track(id)?.let { t -> Thumbs.file(ctx, t.coverKey()) { t.toItem(ctx) } ?: CoverTile.record(ctx) }
    }

    override fun getType(uri: Uri) = "image/jpeg"
    override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, order: String?) = null
    override fun insert(uri: Uri, values: ContentValues?) = null
    override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?) = 0

    companion object {
        private const val PATH = "cover"
        private const val LETTER = "letter"
        private fun base(ctx: Context) = Uri.Builder().scheme("content").authority(ctx.packageName + ".covers").appendPath(PATH)

        fun uri(ctx: Context, docId: String): Uri = base(ctx).appendPath(docId).build()
        fun letterUri(ctx: Context, letter: String): Uri = base(ctx).appendPath(LETTER).appendPath(letter).build()

        /** Lets the app [pkg] read covers (and nothing else). */
        fun grant(ctx: Context, pkg: String) {
            runCatching {
                ctx.grantUriPermission(pkg, base(ctx).build(),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION)
            }
        }
    }
}
