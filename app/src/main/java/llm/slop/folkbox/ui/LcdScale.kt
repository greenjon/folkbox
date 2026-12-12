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
package llm.slop.folkbox.ui

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

/** Fill keeps a whole-number scale when the fractional one is at most this much bigger. */
private const val FILL_SNAP = 1.04f

/**
 * An LCD of [lw] x [lh] in [w] x [h] pixels: the scale and the top-left corner, centred. Pixel
 * Perfect ([fill] false) scales by a whole number when the LCD fits at least once; Fill by the
 * largest factor that fits, unless a whole number is within [FILL_SNAP] of it.
 */
internal fun fit(lw: Int, lh: Int, w: Float, h: Float, fill: Boolean): Pair<Float, Offset> {
    val f = min(w / lw, h / lh)
    val whole = floor(f)
    val k = if (f < 1f || (fill && f > whole * FILL_SNAP)) f else whole
    return k to Offset((w - lw * k) / 2f, (h - lh * k) / 2f)
}

/** Folkbox's Theme Scaling is Fill. */
internal val fillScaling: Boolean get() = Cabbie.chosen.themeFill

/**
 * Draws an LCD's pixels scaled by a factor: exactly by a whole number, otherwise "sharp bilinear",
 * scaled up by nearest neighbour to the next whole number and then filtered down, so only about
 * one screen pixel at each LCD pixel's edge is blended. Keeps its upscaled bitmap for the next draw.
 */
internal class LcdImage {
    // No FILTER_BITMAP_FLAG (which Paint() sets from Android 9): nearest neighbour.
    private val nearest = Paint().apply { isFilterBitmap = false }
    private var up: Bitmap? = null
    private var upImage: ImageBitmap? = null

    /** [src] with its top-left corner at [at], [k] screen pixels per LCD pixel. */
    fun draw(scope: DrawScope, src: Bitmap, at: IntOffset, k: Float) {
        val dst = IntSize((src.width * k).roundToInt(), (src.height * k).roundToInt())
        if (k == floor(k)) {
            scope.drawImage(src.asImageBitmap(), IntOffset.Zero, IntSize(src.width, src.height), at, dst,
                filterQuality = FilterQuality.None)
            return
        }
        val m = ceil(k).toInt().coerceAtLeast(1)
        val image = if (m == 1) src.asImageBitmap() else {
            val w = src.width * m; val h = src.height * m
            val b = up?.takeIf { it.width == w && it.height == h }
                ?: Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { up = it; upImage = it.asImageBitmap() }
            android.graphics.Canvas(b).drawBitmap(src, null, Rect(0, 0, w, h), nearest)
            upImage!!
        }
        scope.drawImage(image, IntOffset.Zero, IntSize(image.width, image.height), at, dst,
            filterQuality = FilterQuality.Low)
    }
}
