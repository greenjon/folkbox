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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ParametricEqTest {
    private fun cfg(text: String) = ParametricEq.toCfg(text)!!.lines().filter { it.isNotEmpty() }
        .associate { it.substringBefore(':') to it.substringAfter(": ") }

    @Test fun autoEqFile() {
        val c = cfg(
            """
            Preamp: -6.2 dB
            Filter 1: ON LSC Fc 105 Hz Gain 5.3 dB Q 0.70
            Filter 2: ON PK Fc 186 Hz Gain -3.4 dB Q 0.53
            Filter 3: ON HSC Fc 10000 Hz Gain -1.2 dB Q 0.70
            """.trimIndent()
        )
        assertEquals("on", c["eq enabled"])
        assertEquals("62", c["eq precut"])
        assertEquals("105, 7, 53, LOW_SHELF", c["eq filter 0"])
        assertEquals("186, 5, -34, PEAK", c["eq filter 1"])
        assertEquals("10000, 7, -12, HIGH_SHELF", c["eq filter 2"])
        // Bands it doesn't fill are Rockbox's flat defaults.
        assertEquals("250, 10, 0, PEAK", c["eq filter 3"])
        assertEquals("16000, 7, 0, HIGH_SHELF", c["eq filter 9"])
    }

    @Test fun heldToRockboxRanges() {
        val c = cfg(
            """
            Preamp: 3 dB
            Filter 1: ON PK Fc 30000 Hz Gain 30 dB Q 9.0
            Filter 2: ON PK Fc 5 Hz Gain -30 dB Q 0.01
            """.trimIndent()
        )
        assertEquals("0", c["eq precut"])
        assertEquals("22040, 64, 240, PEAK", c["eq filter 0"])
        assertEquals("20, 1, -240, PEAK", c["eq filter 1"])
    }

    @Test fun leavesOutWhatRockboxCantDo() {
        val filters = (1..12).joinToString("\n") { "Filter $it: ON PK Fc ${it * 100} Hz Gain 1 dB Q 1" }
        val c = cfg("Filter 0: OFF PK Fc 50 Hz Gain 3 dB Q 1\nFilter 0: ON HP Fc 20 Hz Q 0.7\n$filters")
        assertEquals("100, 10, 10, PEAK", c["eq filter 0"])
        assertEquals("1000, 10, 10, PEAK", c["eq filter 9"])
    }

    @Test fun cfgIsNotParametric() =
        assertNull(ParametricEq.toCfg("eq enabled: on\neq low shelf filter: 105, 7, -13\n"))
}
