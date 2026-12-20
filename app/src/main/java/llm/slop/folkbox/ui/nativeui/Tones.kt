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

import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * A tonal palette from one seed colour, after Material's: the same hue at any
 * lightness ("tone", CIE L* from 0 black to 100 white), with its colourfulness
 * capped so the colours stay calm. Pure Kotlin (CIELAB, D65), so it's unit-tested.
 */
class Tones(seed: Int, private val maxChroma: Double, hueShift: Double = 0.0) {
    private val hue: Double
    private val chroma: Double

    init {
        val (_, a, b) = toLab(seed)
        hue = atan2(b, a) + Math.toRadians(hueShift)
        chroma = hypot(a, b)
    }

    /** The colour at [tone] (0 to 100) as 0xAARRGGBB. */
    fun tone(tone: Int): Int {
        if (tone >= 100) return 0xFFFFFFFF.toInt()
        if (tone <= 0) return 0xFF000000.toInt()
        // Very light and very dark tones can't hold much colour inside sRGB: shrink it until it fits.
        var c = minOf(chroma, maxChroma)
        while (true) {
            val rgb = fromLab(tone.toDouble(), c * cos(hue), c * sin(hue))
            if (rgb != null || c < 0.5) return rgb ?: grey(tone)
            c *= 0.85
        }
    }

    private fun grey(tone: Int) = fromLab(tone.toDouble(), 0.0, 0.0) ?: 0xFF808080.toInt()

    companion object {
        /** The relative luminance of [argb] (WCAG). */
        fun luminance(argb: Int): Double {
            fun ch(v: Int): Double = linear(v / 255.0)
            return 0.2126 * ch((argb shr 16) and 0xFF) + 0.7152 * ch((argb shr 8) and 0xFF) + 0.0722 * ch(argb and 0xFF)
        }

        /** WCAG contrast ratio between two colours, 1 to 21. */
        fun contrast(a: Int, b: Int): Double {
            val la = luminance(a); val lb = luminance(b)
            return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
        }

        private fun linear(c: Double) = if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        private fun gamma(c: Double) = if (c <= 0.0031308) c * 12.92 else 1.055 * c.pow(1 / 2.4) - 0.055

        private const val XN = 0.95047
        private const val YN = 1.0
        private const val ZN = 1.08883

        fun toLab(argb: Int): Triple<Double, Double, Double> {
            val r = linear(((argb shr 16) and 0xFF) / 255.0)
            val g = linear(((argb shr 8) and 0xFF) / 255.0)
            val b = linear((argb and 0xFF) / 255.0)
            val x = (0.4124 * r + 0.3576 * g + 0.1805 * b) / XN
            val y = (0.2126 * r + 0.7152 * g + 0.0722 * b) / YN
            val z = (0.0193 * r + 0.1192 * g + 0.9505 * b) / ZN
            fun f(t: Double) = if (t > 216.0 / 24389) cbrt(t) else (24389.0 / 27 * t + 16) / 116
            val fx = f(x); val fy = f(y); val fz = f(z)
            return Triple(116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz))
        }

        /** The sRGB colour for a Lab value, or null when it's outside sRGB. */
        fun fromLab(l: Double, a: Double, b: Double): Int? {
            val fy = (l + 16) / 116
            val fx = fy + a / 500
            val fz = fy - b / 200
            fun inv(t: Double) = if (t * t * t > 216.0 / 24389) t * t * t else (116 * t - 16) / (24389.0 / 27)
            val x = inv(fx) * XN; val y = inv(fy) * YN; val z = inv(fz) * ZN
            val r = 3.2406 * x - 1.5372 * y - 0.4986 * z
            val g = -0.9689 * x + 1.8758 * y + 0.0415 * z
            val bl = 0.0557 * x - 0.2040 * y + 1.0570 * z
            val eps = 0.001
            if (r < -eps || g < -eps || bl < -eps || r > 1 + eps || g > 1 + eps || bl > 1 + eps) return null
            fun ch(v: Double) = (gamma(v.coerceIn(0.0, 1.0)) * 255).roundToInt().coerceIn(0, 255)
            return (0xFF shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(bl)
        }
    }
}

/** The roles of a Material colour scheme, as ARGB ints (turned into a ColorScheme in NativeTheme). */
data class SchemeRoles(
    val primary: Int, val onPrimary: Int, val primaryContainer: Int, val onPrimaryContainer: Int,
    val secondary: Int, val onSecondary: Int, val secondaryContainer: Int, val onSecondaryContainer: Int,
    val tertiary: Int, val onTertiary: Int, val tertiaryContainer: Int, val onTertiaryContainer: Int,
    val background: Int, val onBackground: Int, val surface: Int, val onSurface: Int,
    val surfaceVariant: Int, val onSurfaceVariant: Int, val outline: Int, val outlineVariant: Int,
    val surfaceContainerLowest: Int, val surfaceContainerLow: Int, val surfaceContainer: Int,
    val surfaceContainerHigh: Int, val surfaceContainerHighest: Int,
    val inverseSurface: Int, val inverseOnSurface: Int, val inversePrimary: Int,
    val error: Int, val onError: Int, val errorContainer: Int, val onErrorContainer: Int,
) {
    companion object {
        /** Material's tone mapping from one [seed]; [black] makes dark surfaces pure black. */
        fun from(seed: Int, dark: Boolean, black: Boolean = false): SchemeRoles {
            val p = Tones(seed, 48.0)
            val s = Tones(seed, 16.0)
            val t = Tones(seed, 24.0, hueShift = 60.0)
            val n = Tones(seed, 4.0)
            val nv = Tones(seed, 8.0)
            val e = Tones(0xFFB3261E.toInt(), 60.0)
            return if (!dark) SchemeRoles(
                p.tone(40), p.tone(100), p.tone(90), p.tone(10),
                s.tone(40), s.tone(100), s.tone(90), s.tone(10),
                t.tone(40), t.tone(100), t.tone(90), t.tone(10),
                n.tone(98), n.tone(10), n.tone(98), n.tone(10),
                nv.tone(90), nv.tone(30), nv.tone(50), nv.tone(80),
                n.tone(100), n.tone(96), n.tone(94), n.tone(92), n.tone(90),
                n.tone(20), n.tone(95), p.tone(80),
                e.tone(40), e.tone(100), e.tone(90), e.tone(10),
            ) else {
                val bg = if (black) 0xFF000000.toInt() else n.tone(6)
                SchemeRoles(
                    p.tone(80), p.tone(20), p.tone(30), p.tone(90),
                    s.tone(80), s.tone(20), s.tone(30), s.tone(90),
                    t.tone(80), t.tone(20), t.tone(30), t.tone(90),
                    bg, n.tone(90), bg, n.tone(90),
                    nv.tone(30), nv.tone(80), nv.tone(60), nv.tone(30),
                    if (black) bg else n.tone(4),
                    if (black) n.tone(4) else n.tone(10),
                    if (black) n.tone(8) else n.tone(12),
                    if (black) n.tone(12) else n.tone(17),
                    if (black) n.tone(17) else n.tone(22),
                    n.tone(90), n.tone(20), p.tone(40),
                    e.tone(80), e.tone(20), e.tone(30), e.tone(90),
                )
            }
        }
    }
}
