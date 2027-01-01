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
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.media3.common.MediaItem
import java.io.ByteArrayOutputStream

/**
 * Album art for the media session (notification, lock screen, head units): the
 * art the playing screen resolves ([llm.slop.folkbox.ui.TagReader], honouring
 * "Album Art") or a record if there is none (a head unit would keep the last
 * song's cover for a while, then show nothing), scaled to at most [MAX_PX] and encoded as JPEG. Blocking: call
 * off the main thread.
 */
object SessionArt {
    const val MAX_PX = 512

    /** Size that fits [w] x [h] inside [max] x [max], unchanged if it already fits. */
    fun fit(w: Int, h: Int, max: Int = MAX_PX): Pair<Int, Int> {
        if (w <= max && h <= max) return w to h
        val f = max.toFloat() / maxOf(w, h)
        return maxOf(1, Math.round(w * f)) to maxOf(1, Math.round(h * f))
    }

    suspend fun load(ctx: Context, item: MediaItem): ByteArray? = try {
        val art = llm.slop.folkbox.ui.TagReader.read(ctx, item, withArt = true).art ?: return CoverTile.record(ctx).readBytes()
        var bmp = art.asAndroidBitmap()
        val (w, h) = fit(bmp.width, bmp.height)
        if (w != bmp.width || h != bmp.height) bmp = Bitmap.createScaledBitmap(bmp, w, h, true)
        ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
    } catch (e: Exception) {
        null
    }
}
