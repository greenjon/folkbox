/*
 * Folkbox - https://github.com/greenjon/folkbox
 * Copyright (C) 2026 greenjon and the Folkbox contributors
 *
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package llm.slop.folkbox.skin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** %ft: a line of a file (skin_parser.c parse_filetext()). */
class FileTextTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun readsLinesAsTheSkinLoads() {
        val root = tmp.newFolder("rockbox")
        File(root, "themes").mkdirs()
        File(root, "themes/T.preferences").writeText("# comment\r\nArt: on\r\n")
        File(root, "fonts").mkdirs()
        File("build/generated/fontAssets/rbfonts/${SkinLoader.SYSFONT}.fnt").copyTo(File(root, "fonts/${SkinLoader.SYSFONT}.fnt"))
        tmp.newFile("outside.txt").writeText("secret")
        val res = File("src/test/resources/skin")
        val skin = SkinLoader.load(File(res, "filetext.wps"), RbFiles(root), "", 0xFFFFFF, 0, { null },
            SkinParser.decode(File(res, "filetext.wps.bin").readBytes()), 100 to 100)
        assertTrue(skin.unsupported.toString(), skin.unsupported.isEmpty())
        val tokens = SkinTokens(skin, { it }, { _, _ -> null }, false)

        fun all(list: List<Node>): List<Node> = list.flatMap { n ->
            listOf(n) + all(n.params.flatMap { it.code.orEmpty() }) + n.children.flatMap { all(it) }
        }
        val nodes = all(skin.viewports.flatMap { listOf(it.node) })
        val text = nodes.filter { it.tag == "ft" && it.type == Node.TAG }.map { tokens.value(it).text }
        // By start of line, by number, inside %if; then outside the folder and a missing file.
        assertEquals(listOf("on", "Art: on", "on", null, null), text)
        val conditionals = nodes.filter { it.tag == "ft" && it.type == Node.CONDITIONAL }.map { skin.data[it] }
        assertEquals(listOf("A", null), conditionals)
    }
}
