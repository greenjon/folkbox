/*
 * Folkbox - https://github.com/greenjon/folkbox
 * Copyright (C) 2026 greenjon and the Folkbox contributors
 *
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package llm.slop.folkbox.skin

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class RbFilesTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun findsFilesWhateverTheirCase() {
        val root = tmp.newFolder("rockbox")
        val bmp = File(root, "wps/Hills/BG.bmp").apply { parentFile!!.mkdirs(); writeText("x") }
        val files = RbFiles(root)
        assertEquals(bmp, files.resolve("/.RockBox/WPS/hills/bg.BMP"))
        assertEquals(bmp, files.find(File(root, "wps"), "hills/bg.bmp"))
        // What isn't there stays as written, under the folders that are.
        assertEquals(File(root, "wps/Hills/new.bmp"), files.resolve("/.rockbox/wps/hills/new.bmp"))
    }

    @Test fun readsABmpsSizeFromItsHeader() {
        assertEquals(RbBmp.read(File("src/test/resources/skin/sizes/back.bmp").readBytes())!!.let { it.width to it.height },
            RbBmp.size(File("src/test/resources/skin/sizes/back.bmp")))
        assertEquals(null, RbBmp.size(tmp.newFile("short.bmp").apply { writeText("BM") }))
        assertEquals(null, RbBmp.size(File(tmp.root, "none.bmp")))
    }

    @Test fun prefersTheExactName() {
        val root = tmp.newFolder("rockbox")
        File(root, "A.bmp").writeText("upper")
        File(root, "a.bmp").writeText("lower")
        assertEquals("lower", RbFiles(root).resolve("/a.bmp").readText())
    }
}
