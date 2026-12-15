/*
 * Folkbox - https://github.com/greenjon/folkbox
 * Copyright (C) 2026 greenjon and the Folkbox contributors
 *
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package llm.slop.folkbox.skin

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

/** The LCD size of a skin without a backdrop or a size in its file name. */
class SkinSizeTest {
    private val res = File("src/test/resources/skin")
    private val files = RbFiles(File("src/main/assets/rockbox")) {
        File("build/generated/fontAssets/rbfonts/$it").takeIf { f -> f.isFile }?.readBytes()
    }

    private fun size(hints: SizeHints = SizeHints()) = SkinLoader.load(File(res, "sizes.wps"), files, "", 0xFFFFFF, 0,
        { null }, SkinParser.decode(File(res, "sizes.wps.bin").readBytes()), hints = hints).let { it.width to it.height }

    @Test fun anImageDrawnInPlaceCounts() = assertEquals(240 to 240, size())

    @Test fun aSizeInTheThemesNameThatHoldsTheSkin() {
        assertEquals(480 to 800, size(SizeHints(listOf("Snappy-Touch-480x800"))))
        assertEquals(320 to 240, size(SizeHints(listOf("cabbiev2.320x240x16"))))
    }

    @Test fun aNameTooSmallOrNotAScreenIsPassedOver() {
        assertEquals(240 to 240, size(SizeHints(listOf("nano-176x132"))))
        assertEquals(240 to 240, size(SizeHints(listOf("theme-1000x1000", "v1x2"))))
    }

    /** An image over the edge doesn't outgrow the theme's backdrop, which Rockbox shows only at the screen's size. */
    @Test fun theThemesBackdropThatHoldsTheViewports() {
        assertEquals(240 to 200, size(SizeHints(listOf("x-480x800"), backdrops = listOf(240 to 200))))
        assertEquals(240 to 240, size(SizeHints(backdrops = listOf(16 to 16))))
    }

    @Test fun theUiViewportCounts() {
        assertEquals(360 to 640, size(SizeHints(areas = listOf(intArrayOf(0, 0, 360, 640)))))
        assertArrayEquals(intArrayOf(0, 0, 360, 640), SizeHints.uiArea("0,0,360,640,-,ff4d00,210000"))
        assertNull(SizeHints.uiArea("-"))
        assertNull(SizeHints.uiArea("0,0,-,-,-"))
    }
}
