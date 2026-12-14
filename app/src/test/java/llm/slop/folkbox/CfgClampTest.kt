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

/** .cfg values are range- and choice-checked as Rockbox string_to_cfg() does. */
class CfgClampTest {
    private fun int(min: Int, max: Int) = RbSetting(1, "x", RbFlags.F_INT_SETTING, "x", "int", 5, null,
        emptyList(), null, null, min, max)
    private fun choice(flags: Long = 0x100L, vals: List<String> = listOf("a", "b", "c")) =
        RbSetting(2, "y", flags, "y", "choice", 1, null, emptyList(), vals, null)

    @Test fun clampsIntToRange() {
        assertEquals(10, int(0, 10).fromCfg("99999"))
        assertEquals(0, int(0, 10).fromCfg("-4"))
        assertEquals(7, int(0, 10).fromCfg("7"))
    }

    @Test fun clampsReversedRange() {
        assertEquals(0, int(10, 0).fromCfg("-4"))
        assertEquals(10, int(10, 0).fromCfg("50"))
    }

    @Test fun refusesJunkInt() = assertNull(int(0, 10).fromCfg("abc"))

    @Test fun choiceTakesNamesNotNumbers() {
        assertEquals(2, choice().fromCfg("c"))
        assertNull(choice().fromCfg("9"))
        assertNull(choice().fromCfg("zzz"))
    }

    @Test fun arbitraryValuesAllowedWhenFlagged() =
        assertEquals(1234, choice(0x100L or RbFlags.F_ALLOW_ARBITRARY_VALS).fromCfg("1234"))

    @Test fun tableValueNotInTableFallsToDefault() {
        val t = RbSetting(3, "t", RbFlags.F_TABLE_SETTING, "t", "table", -1, null, emptyList(),
            listOf("auto", "off"), listOf(-1, 0, 2, 4))
        assertEquals(-1, t.fromCfg("auto"))
        assertEquals(4, t.fromCfg("4"))
        assertEquals(-1, t.fromCfg("3"))
    }
}
