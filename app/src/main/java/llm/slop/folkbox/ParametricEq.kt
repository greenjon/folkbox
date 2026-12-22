/*
 * Folkbox - https://github.com/greenjon/folkbox
 * Copyright (C) 2026 greenjon and the Folkbox contributors
 *
 * This program is free software; you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by the Free
 * Software Foundation; either version 2 of the License, or (at your option)
 * any later version.
 *
 * The limits are Rockbox's (apps/menus/eq_menu.h, apps/settings_list.c),
 * Copyright (C) 2006 Dan Everton and the Rockbox contributors.
 *
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package llm.slop.folkbox

import kotlin.math.roundToInt

/**
 * AutoEq's `ParametricEQ.txt` (Equalizer APO's format) as a Rockbox EQ preset, so Browse EQ Presets
 * takes it as it takes a `.cfg`:
 *
 *     Preamp: -6.2 dB
 *     Filter 1: ON LSC Fc 105 Hz Gain 5.3 dB Q 0.70
 *     Filter 2: ON PK Fc 186 Hz Gain -3.4 dB Q 0.53
 *
 * Rockbox has ten bands, each a low shelf, peak or high shelf, with gain and Q in tenths and a precut
 * that only cuts. Filters past the tenth, switched off or of other types (low and high pass, notch...)
 * are left out; values are held to Rockbox's ranges; bands not filled are flat.
 */
object ParametricEq {
    private val FILTER = Regex("""^Filter\s*\d*\s*:\s*(ON|OFF)\s+(\w+)(.*)$""", RegexOption.IGNORE_CASE)
    private val PREAMP = Regex("""^Preamp\s*:\s*(-?[\d.]+)\s*dB""", RegexOption.IGNORE_CASE)
    private fun field(rest: String, name: String) =
        Regex("""\b$name\s+(-?[\d.]+)""", RegexOption.IGNORE_CASE).find(rest)?.groupValues?.get(1)?.toDoubleOrNull()

    private const val CUTOFF_MIN = 20
    private const val CUTOFF_MAX = 22040
    private const val GAIN_MAX = 240
    private const val Q_MIN = 1
    private const val Q_MAX = 64
    private const val PRECUT_MAX = 240

    /** The preset as `.cfg` lines, or null when [text] isn't a parametric EQ file. */
    fun toCfg(text: String): String? {
        val lines = text.lineSequence().map { it.trim() }.toList()
        if (lines.none { FILTER.matches(it) }) return null
        val bands = mutableListOf<EqBand>()
        var preamp = 0.0
        for (line in lines) {
            PREAMP.find(line)?.let { preamp = it.groupValues[1].toDoubleOrNull() ?: 0.0 }
            val m = FILTER.find(line) ?: continue
            if (!m.groupValues[1].equals("ON", ignoreCase = true) || bands.size == SettingsStore.EQ_BANDS) continue
            val type = when (m.groupValues[2].uppercase()) {
                "LS", "LSC", "LSQ" -> 0
                "PK", "PEQ", "MODAL" -> 1
                "HS", "HSC", "HSQ" -> 2
                else -> continue
            }
            val rest = m.groupValues[3]
            val fc = field(rest, "Fc") ?: continue
            val gain = field(rest, "Gain") ?: 0.0
            val q = field(rest, "Q") ?: 0.71
            bands += EqBand(type, fc.roundToInt().coerceIn(CUTOFF_MIN, CUTOFF_MAX),
                (q * 10).roundToInt().coerceIn(Q_MIN, Q_MAX), (gain * 10).roundToInt().coerceIn(-GAIN_MAX, GAIN_MAX))
        }
        val out = StringBuilder("eq enabled: on\n")
        out.append("eq precut: ").append((-preamp * 10).roundToInt().coerceIn(0, PRECUT_MAX)).append('\n')
        for (b in 0 until SettingsStore.EQ_BANDS) {
            val band = bands.getOrNull(b) ?: SettingsStore.DEFAULT_BANDS[b]
            out.append("eq filter ").append(b).append(": ").append(band.toCfg()).append('\n')
        }
        return out.toString()
    }
}
