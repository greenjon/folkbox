/*
 * Folkbox - https://github.com/greenjon/folkbox
 * Copyright (C) 2026 greenjon and the Folkbox contributors
 *
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package llm.slop.folkbox.skin

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** A theme's family: its name without a screen size. */
class ThemeFamilyTest {
    private fun family(name: String) = ThemeFiles.Theme(name, File("$name.cfg"), false).family

    @Test fun sizesAreDropped() {
        assertEquals("cabbiev2", family("cabbiev2 320x240"))
        assertEquals("cabbiev2", family("cabbiev2.240x320x16"))
        assertEquals("iClassic", family("iClassic_320x240"))
    }

    @Test fun namesWithoutASizeStay() {
        assertEquals("Ulmiz", family("Ulmiz"))
        assertEquals("Pen&Paper_plus", family("Pen&Paper_plus"))
        assertEquals("320x240", family("320x240"))
    }
}
