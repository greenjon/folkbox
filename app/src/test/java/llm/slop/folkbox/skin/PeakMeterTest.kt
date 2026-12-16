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

/** Rockbox's peak meter (peakmeter.c) and the skin tags that show it. */
class PeakMeterTest {
    private val full = PeakScale.MAX_PEAK - 1

    @Test fun dbScaleMatchesRockbox() {
        val s = PeakScale() // -60 dB .. 0 dB
        assertEquals(0L, s.scale(0, 100))
        assertEquals(100L, s.scale(full, 100))
        // -6 dB (half scale) is 54/60 of the way; -30 dB, half way.
        assertEquals(90.0, s.scale(16384, 100).toDouble(), 1.5)
        assertEquals(50.0, s.scale(1036, 100).toDouble(), 3.0)
        // db2sample() and calc_db() agree.
        assertEquals(-3000.0, (PeakScale.calcDb(PeakScale.db2sample(-3000)) - PeakScale.calcDb(full)).toDouble(), 5.0)
    }

    @Test fun linearScaleAndConversion() {
        val lin = PeakScale(dbfs = false, min = 0, max = 100)
        assertEquals(50L, lin.scale(PeakScale.MAX_PEAK / 2, 100))
        // Scale's switch keeps the range: -60..0 dB is about 0..100 %.
        val (min, max) = PeakScale().convertedRange(false)
        assertEquals(0, min)
        assertEquals(100, max)
        assertEquals(60 to 0, PeakScale(dbfs = false, min = 0, max = 100).convertedRange(true).let { (a, b) -> a.coerceAtMost(60) to b })
    }

    @Test fun meterFallsByReleaseAndHoldsItsPeak() {
        val pm = PeakMeterDraw()
        val s = PeakScale(release = 8, holdMs = 500)
        fun widthAt(l: Int, ms: Long): Int {
            var w = 0
            pm.draw(s, l, l, ms, 0, 0, 103, 10) { x, y, ww, _, on -> if (on && x == 0 && y == 0) w = ww }
            return w
        }
        assertEquals(100, widthAt(full, 0))
        // 100 ms of silence later: down 10 ticks x 8 pixels.
        assertEquals(20, widthAt(0, 100))
        assertEquals(0, widthAt(0, 200))
    }

    /** The first frame comes the whole clock after "last time 0", more ticks than an Int holds. */
    @Test fun firstFrameIsRightAtAnyDate() {
        for (day in 0..600) {
            val start = 1_797_379_200_000L + day * 86_400_000L // from 2026-12-16
            val pm = PeakMeterDraw()
            var w = 0
            pm.draw(PeakScale(), 0, 0, start, 0, 0, 103, 10) { x, y, ww, _, on -> if (on && x == 0 && y == 0) w = ww }
            assertEquals("silence, day $day", 0, w)
        }
    }

    @Test fun skinTagsShowTheLevel() {
        val res = File("src/test/resources/skin")
        val files = RbFiles(File("src/main/assets/rockbox")) {
            File("build/generated/fontAssets/rbfonts/$it").takeIf { f -> f.isFile }?.readBytes()
        }
        val skin = SkinLoader.load(File(res, "peaks.sbs"), files, "", 0xFFFFFF, 0x000000, { null },
            SkinParser.decode(File(res, "peaks.sbs.bin").readBytes()), 100 to 40)
        assertTrue(skin.unsupported.isEmpty())
        assertTrue(skin.usesPeaks)
        val r = SkinRenderer(skin, SkinTokens(skin, { it }, { _, _ -> null }, false))
        fun lit(y: Int) = (0 until 100).count { r.lcd[y * 100 + it] and 0xFFFFFF == 0xFFFFFF }
        r.tokens.state = SkinState(peakLeft = full, peakRight = 0)
        r.render(0)
        assertTrue("left bar full: ${lit(2)}", lit(2) > 90)
        assertTrue("right bar empty: ${lit(7)}", lit(7) < 5)
        assertTrue("the meter's left channel drawn", lit(11) > 80)
        // %?pL with four options at full scale: the last.
        fun find(n: Node): Node? = if (n.tag == "pL" && n.params.isEmpty()) n
            else n.children.asSequence().flatten().mapNotNull { find(it) }.firstOrNull()
        val cond = find(skin.viewports.last().node)!!
        assertEquals(4, r.tokens.value(cond, 4).intval)
        r.tokens.state = SkinState(peakLeft = 0)
        assertEquals(0, r.tokens.value(cond, 4).intval)
    }
}
