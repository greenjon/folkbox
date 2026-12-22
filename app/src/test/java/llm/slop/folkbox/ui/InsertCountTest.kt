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

import org.junit.Assert.assertEquals
import org.junit.Test

/** The "Inserted %d tracks (%s)" splash loses Rockbox's abort hint, in every language's word order. */
class InsertCountTest {
    @Test fun dropsTheHint() {
        assertEquals("Inserted 20 tracks", insertCountText("Inserted %d tracks (%s)", 20))
        assertEquals("20 pistes insérées", insertCountText("%d pistes (%s) insérées", 20))
        assertEquals("Bætti 3 lögum", insertCountText("Bætti %d lögum (%S)", 3))
        assertEquals("插入了3首曲目", insertCountText("插入了%d首曲目(%s)", 3))
    }
}
