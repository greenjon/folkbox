/*
 * Folkbox - https://github.com/greenjon/folkbox
 * Copyright (C) 2026 greenjon and the Folkbox contributors
 *
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package llm.slop.folkbox.skin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Colours as Rockbox's hex_to_rgb() reads them. */
class ParseColourTest {
    @Test fun sixHexDigits() {
        assertEquals(0xF24E61, SkinLoader.parseColour("f24e61"))
        assertEquals(0x00A9F2, SkinLoader.parseColour("00A9F2"))
    }

    @Test fun moreThanSixUsesTheFirstSix() {
        // iPod-reFresh-three's %Vb(fffffff).
        assertEquals(0xFFFFFF, SkinLoader.parseColour("fffffff"))
    }

    @Test fun fewerThanSixOrNotHexFails() {
        assertNull(SkinLoader.parseColour("fffff"))
        assertNull(SkinLoader.parseColour("ffgfff"))
        assertNull(SkinLoader.parseColour(""))
    }
}
