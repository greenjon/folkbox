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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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

/**
 * The most space a theme's LCD can have, in pixels, zero until laid out ([PanelFrame]: the screen
 * less the smallest panel, as the While Playing Screen has it); the whole [screen]; whether that
 * was in landscape; and whether there's a [panel], whose room the theme's size sets (all change together).
 */
internal object ThemeArea {
    var size by androidx.compose.runtime.mutableStateOf(IntSize.Zero)
    var screen by androidx.compose.runtime.mutableStateOf(IntSize.Zero)
    var landscape by androidx.compose.runtime.mutableStateOf(false)
    var panel by androidx.compose.runtime.mutableStateOf(false)
}

/** How much of [w] x [h] an [lw] x [lh] LCD covers, 0..1, at the scale [fit] gives it. */
internal fun coverage(lw: Int, lh: Int, w: Float, h: Float, fill: Boolean): Float {
    val k = fit(lw, lh, w, h, fill).first
    return (lw * k) * (lh * k) / (w * h)
}

/**
 * Of LCD [sizes], the index of the one that covers the most of [w] x [h] (the first, on a tie),
 * among those that fit without shrinking when any does; -1 for none.
 */
internal fun bestFit(sizes: List<Pair<Int, Int>>, w: Float, h: Float, fill: Boolean): Int {
    val whole = sizes.indices.filter { i -> fit(sizes[i].first, sizes[i].second, w, h, fill).first >= 1f }
    return whole.ifEmpty { sizes.indices.toList() }.maxByOrNull { i -> coverage(sizes[i].first, sizes[i].second, w, h, fill) } ?: -1
}

/**
 * Of a theme's LCD [sizes], the index of the one to use: with a [panel], the user's [chosen] size, else 320x240 (the iPod Video's, the size most themes are made for);
 * otherwise, or when the theme has neither, the one that suits [w] x [h] best ([bestFit]).
 */
internal fun pickSize(sizes: List<Pair<Int, Int>>, chosen: Pair<Int, Int>?, panel: Boolean, w: Float, h: Float, fill: Boolean): Int {
    if (panel) {
        chosen?.let { sizes.indexOf(it) }?.takeIf { it >= 0 }?.let { return it }
        sizes.indexOf(320 to 240).takeIf { it >= 0 }?.let { return it }
    }
    return bestFit(sizes, w, h, fill)
}

/**
 * Whether an [lw] x [lh] theme leaves a large panel: at least half of the long side of the whole
 * [screen], when the theme can have [area] of it ([ThemeArea]).
 */
internal fun largePanel(lw: Int, lh: Int, area: IntSize, screen: IntSize, fill: Boolean): Boolean {
    val k = fit(lw, lh, area.width.toFloat(), area.height.toFloat(), fill).first
    return if (screen.width > screen.height) lw * k * 2 <= screen.width else lh * k * 2 <= screen.height
}

/** "3× · 84%", "1.79× · 79%": an [lw] x [lh] LCD's scale and coverage in [w] x [h]. */
internal fun fitLabel(lw: Int, lh: Int, w: Float, h: Float, fill: Boolean): String {
    val k = fit(lw, lh, w, h, fill).first
    val scale = if (k == floor(k)) k.toInt().toString() else "%.2f".format(java.util.Locale.ROOT, k)
    return "$scale× · ${(coverage(lw, lh, w, h, fill) * 100).roundToInt()}%"
}
