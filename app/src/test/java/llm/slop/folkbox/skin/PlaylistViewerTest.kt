/*
 * Folkbox - https://github.com/greenjon/folkbox
 * Copyright (C) 2026 greenjon and the Folkbox contributors
 *
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package llm.slop.folkbox.skin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** %Vp: Rockbox's playlist viewer (skin_render_playlistviewer()). */
class PlaylistViewerTest {
    private val res = File("src/test/resources/skin")
    private val files = RbFiles(File("src/main/assets/rockbox")) {
        File("build/generated/fontAssets/rbfonts/$it").takeIf { f -> f.isFile }?.readBytes()
    }
    private val skin = SkinLoader.load(File(res, "playlist.wps"), files, "", 0xFFFFFF, 0x000000, { null },
        SkinParser.decode(File(res, "playlist.wps.bin").readBytes()), 100 to 100)
    private val r = SkinRenderer(skin, SkinTokens(skin, { it }, { _, _ -> null }, false))
    private val asked = ArrayList<Int>()

    init {
        // The first of three tracks: one line before it (empty), it, and the two after.
        r.tokens.state = SkinState(
            track = SkinTrack(title = "one"), next = SkinTrack(title = "two"), position = 1, count = 3,
            peek = { asked += it; if (it == 2) SkinTrack(path = "/Music/three.flac") else null },
        )
    }

    private fun find(n: Node, tag: String): Node? = if (n.tag == tag) n
        else (n.children.asSequence().flatten() + n.params.asSequence().mapNotNull { it.code }.flatten())
            .mapNotNull { find(it, tag) }.firstOrNull()

    @Test fun drawsALinePerTrackFromTheOffset() {
        assertTrue(skin.unsupported.toString(), skin.unsupported.isEmpty())
        r.render(0)
        // Tracks -1 to 2 from the current one: the playlist's 0 (before its start) to 3.
        assertEquals(listOf(-1, 2), asked.distinct())
        val h = skin.uiFont.height
        fun lit(line: Int) = (line * h until (line + 1) * h).sumOf { y ->
            (0 until 100).count { r.lcd[y * 100 + it] and 0xFFFFFF != 0 }
        }
        for (i in 0..3) assertTrue("line $i drawn", lit(i) > 0)
        assertEquals("nothing past the playlist's end", 0, lit(4))
        assertEquals("the offset is put back", 0, r.tokens.offset)
    }

    @Test fun tagsReadTheLinesTrack() {
        val vp = find(skin.viewports.last().node, "Vp")!!
        val pp = find(vp, "pp")!!
        val fn = find(vp, "fn")!!
        val it = find(vp, "it")!!
        r.tokens.offset = 0
        assertEquals("1", r.tokens.value(pp).text)
        assertEquals("one", r.tokens.value(it).text)
        r.tokens.offset = 1
        assertEquals("two", r.tokens.value(it).text)
        r.tokens.offset = 2
        assertEquals("3", r.tokens.value(pp).text)
        assertEquals("three", r.tokens.value(fn).text)
        assertEquals(null, r.tokens.value(it).text)
    }
}
