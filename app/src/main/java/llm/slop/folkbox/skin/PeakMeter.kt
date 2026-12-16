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
package llm.slop.folkbox.skin

/**
 * Rockbox's peak meter (apps/recorder/peakmeter.c) for skins: the scale a level is shown on
 * (%pL, %pR and their bars), and [PeakMeterDraw] for %pm. Levels are 0 until [MAX_PEAK],
 * the loudest sample of a channel since the last frame (Engine.peaks()).
 */
data class PeakScale(
    /** "peak meter dbfs": a dB scale, else linear. */
    val dbfs: Boolean = true,
    /** "peak meter min" / "max": -dB (dbfs) or percent; the defaults are -60 dB to 0 dB. */
    val min: Int = 60, val max: Int = 0,
    /** "peak meter release": how far %pm falls per 10 ms, in pixels. */
    val release: Int = 8,
    /** "peak meter hold", ms: how long %pm's peak mark stays (0, off). */
    val holdMs: Int = 500,
    /** "peak meter clip hold", s: how long %pm shows a clip (0, for ever). */
    val clipHoldS: Int = 60,
) {
    // settings_apply_pm_range(), peak_meter_set_min(), peak_meter_set_max().
    /** The range in samples, 0..[MAX_PEAK]. */
    val rangeMin: Int
    val rangeMax: Int
    private val range: Int
    private val dbMin: Int
    private val dbRange: Int

    init {
        rangeMin = if (dbfs) db2sample(-min * 100) else min * MAX_PEAK / 100
        rangeMax = if (dbfs) db2sample(-max * 100)
            else if (max * MAX_PEAK / 100 > rangeMin) max * MAX_PEAK / 100 else MAX_PEAK
        range = (rangeMax - rangeMin).let { if (it == 0) 1 else it }
        dbMin = calcDb(rangeMin)
        dbRange = calcDb(rangeMax) - dbMin
    }

    /** peak_meter_scale_value(): [v] on a meter [width] long, 0..[width]. */
    fun scale(v: Int, width: Long): Long = when {
        v <= rangeMin -> 0
        v >= rangeMax -> width
        dbfs -> (calcDb(v) - dbMin) * width / (if (dbRange == 0) 1 else dbRange)
        else -> (v - rangeMin) * width / range
    }

    /**
     * peak_meter_scale(): "peak meter min" and "max" for the other scale ([toDbfs]), as Rockbox
     * converts them when Scale changes: -dB at most 89, or percent with 0 dBfs as 100.
     */
    fun convertedRange(toDbfs: Boolean): Pair<Int, Int> {
        val full = calcDb(MAX_PEAK - 1)
        return if (toDbfs) (-(calcDb(rangeMin) - full) / 100).coerceAtMost(89) to -(calcDb(rangeMax) - full) / 100
        else (rangeMin * 100 / MAX_PEAK) to (rangeMax * 100 / MAX_PEAK).let { if (it < 99) it else 100 }
    }

    /** The scale's marks on a meter [width] long: dB steps, or every 10 %. */
    fun marks(width: Int): List<Int> =
        if (dbfs) DB_MARKS.map { scale(it, width - 1L).toInt() }
        else (0 until 10).map { ((it * (MAX_PEAK / 10) - rangeMin).toLong() * width / range).toInt() }

    companion object {
        const val MAX_PEAK = 0x8000
        private val DB_MARKS = intArrayOf(32736, 22752, 16640, 11648, 8320, 4364, 2064, 1194, 363, 101, 34, 0)

        private val KEYS = intArrayOf(0, 2308, 115, 12932, 24, 534, 6394, 22450, 5)
        private const val FRAC = 20
        private fun fixed(m: Int) = ((m.toLong() shl FRAC) / 100)
        private val ISTART = intArrayOf(24, 114, 588, 2608, 7000, 13000, 22636, 1, 5)
        private val N = intArrayOf(2858, 4207, 5583, 6832, 7682, 8219, 8697, 98, 1496)
        private val M = longArrayOf(fixed(1498), fixed(319), fixed(69), fixed(21), fixed(9), fixed(5), fixed(3),
            fixed(34950), fixed(7168))

        /** calc_db(): a pseudo dB value of a sample, in 1/100 dB above silence. */
        fun calcDb(sample: Int): Int {
            var i = 1
            while (i < 9) i = 2 * i + (if (sample >= KEYS[i]) 1 else 0)
            i -= 9
            return (N[i] + (M[i] * (sample - ISTART[i]) shr FRAC)).toInt()
        }

        /** peak_meter_db2sample(): the sample for [db] dBfs × 100. */
        fun db2sample(db: Int): Int {
            val maxDb = calcDb(MAX_PEAK - 1)
            return when {
                maxDb + db < 0 -> 0
                maxDb + db >= maxDb -> MAX_PEAK - 1
                else -> search(0, MAX_PEAK, maxDb + db)
            }
        }

        private fun search(min: Int, max: Int, db: Int): Int {
            var lo = min; var hi = max
            while (true) {
                val test = lo + (hi - lo) / 2
                if (lo >= hi) return test
                if (calcDb(test) < db) { if (test == lo) return test; lo = test }
                else if (calcDb(test - 1) > db) { if (test == hi) return test; hi = test }
                else return test
            }
        }
    }
}

/**
 * peak_meter_draw() for one %pm: the two channels' bars (left above right) with release, the
 * held peak marks, clip marks at the right end and the scale's dots. Keeps what Rockbox keeps
 * per screen between frames.
 */
class PeakMeterDraw {
    private var lastLeft = 0
    private var lastRight = 0
    private var lastMs = 0L
    private var peakLeft = 0
    private var peakRight = 0
    private var peakUntilL = 0L
    private var peakUntilR = 0L
    private var clipLeft = false
    private var clipRight = false
    private var clipUntilL = 0L
    private var clipUntilR = 0L

    /**
     * Draws with [fill] (x, y, w, h, foreground?) a meter [width] x [height] at [x], [y] for the
     * levels [l], [r] at [nowMs]. Rockbox's tick is 10 ms.
     */
    fun draw(scale: PeakScale, l: Int, r: Int, nowMs: Long, x: Int, y: Int, width: Int, height: Int,
             fill: (Int, Int, Int, Int, Boolean) -> Unit) {
        val meter = width - 3
        // peak_meter_peek(): two full-scale readings in a row are a clip; for software codecs one is.
        val clipHold = scale.clipHoldS * 1000L
        if (l == PeakScale.MAX_PEAK - 1) { clipLeft = true; clipUntilL = nowMs + clipHold }
        if (r == PeakScale.MAX_PEAK - 1) { clipRight = true; clipUntilR = nowMs + clipHold }
        var left = scale.scale(l, meter.toLong()).toInt()
        var right = scale.scale(r, meter.toLong()).toInt()
        // No more than empties the meter: the first frame is the whole clock after lastMs (0), too many for an Int.
        val ticks = ((nowMs - lastMs) / 10).coerceIn(0L, width.toLong()).toInt()
        lastMs = nowMs
        left = maxOf(left, lastLeft - ticks * scale.release)
        right = maxOf(right, lastRight - ticks * scale.release)
        if (nowMs > peakUntilL) peakLeft = 0
        if (nowMs > peakUntilR) peakRight = 0
        if (scale.clipHoldS > 0) {
            if (clipLeft && nowMs > clipUntilL) clipLeft = false
            if (clipRight && nowMs > clipUntilR) clipRight = false
        }
        if (left > peakLeft) { peakLeft = left - 1; peakUntilL = nowMs + scale.holdMs }
        if (right > peakRight) { peakRight = right - 1; peakUntilR = nowMs + scale.holdMs }

        fill(x, y, width, height, false)
        fill(x, y, left, height / 2 - 2, true)
        if (peakLeft > 0) fill(x + peakLeft, y, 1, height / 2 - 1, true)
        if (clipLeft) fill(x + meter, y, 3, height / 2 - 1, true)
        fill(x, y + height / 2 + 1, right, height / 2 - 2, true)
        if (peakRight > 0) fill(x + peakRight, y + height / 2, 1, height / 2 - 1, true)
        if (clipRight) fill(x + meter, y + height / 2, 3, height / 2 - 1, true)
        fill(x + meter, y, 1, height - 1, true)
        for (m in scale.marks(meter)) fill(x + m, y + height / 2 - 1, 1, 1, true)
        lastLeft = left
        lastRight = right
    }
}
