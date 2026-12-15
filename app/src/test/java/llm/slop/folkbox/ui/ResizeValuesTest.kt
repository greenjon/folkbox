/*
 * Folkbox - https://github.com/greenjon/folkbox
 * Copyright (C) 2026 greenjon and the Folkbox contributors
 *
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package llm.slop.folkbox.ui

import llm.slop.folkbox.RbFlags
import llm.slop.folkbox.RbSetting
import org.junit.Assert.assertEquals
import org.junit.Test

/** Moving between a theme's sizes: which settings change, and to what. */
class ResizeValuesTest {
    private fun text(cfg: String, default: String, flags: Long = 0) = RbSetting(0, cfg, RbFlags.F_THEMESETTING or 5L or flags, cfg, "plain", 0, default, emptyList(), null, null)
    private val settings = listOf(
        text("wps", "cabbiev2"), text("sbs", "-"), text("font", "15-Adobe-Helvetica"),
        text("backdrop", "/.rockbox/backdrops/cabbiev2.bmp", RbFlags.F_THEMERESET),
        RbSetting(0, "statusbar", RbFlags.F_THEMESETTING, "statusbar", "choice", 1, null, emptyList(), listOf("off", "top", "bottom"), null),
    ).associateBy { it.cfg!! }

    /** The settings after loading [from] as a theme, then [changed], then moving to [to]. */
    private fun move(from: Map<String, String>, to: Map<String, String>, changed: Map<String, String> = emptyMap()): Map<String, String> {
        val now = settings.mapValues { it.value.themeDefault } + from.filter { (k, v) -> settings[k]?.let { it.isText || it.fromCfg(v) != null } != false } + changed
        return now + resizeValues(from.toList(), to.toList(), settings) { cfg, v -> now[cfg] == v }
    }

    private val tall = mapOf("wps" to "x")
    private val wide = mapOf("wps" to "x.320x240x16", "sbs" to "x.320x240x16", "statusbar" to "off", "backdrop" to "wide.bmp")

    @Test fun whatOnlyOneSizeSetsGoesWithIt() {
        val back = move(wide, tall)
        assertEquals("x", back["wps"])
        assertEquals("-", back["sbs"])
        assertEquals("top", back["statusbar"])
        assertEquals("-", back["backdrop"])
        assertEquals("off", move(tall, wide)["statusbar"])
    }

    @Test fun whatTheUserChangedStays() {
        assertEquals("bottom", move(wide, tall, mapOf("statusbar" to "bottom"))["statusbar"])
        assertEquals("bottom", move(tall, wide, mapOf("statusbar" to "bottom"))["statusbar"])
        assertEquals("20-Mine", move(wide, tall + ("font" to "12-Nimbus"), mapOf("font" to "20-Mine"))["font"])
        // The skin is the size, so it always changes.
        assertEquals("x", move(wide, tall, mapOf("wps" to "other"))["wps"])
    }

    /** "statusbar: on", from before the bar had a place (Rhombic Green): refused, so the default. */
    @Test fun aRefusedValueIsTheDefault() {
        val old = tall + ("statusbar" to "on")
        assertEquals("bottom", move(old, wide + ("statusbar" to "bottom"))["statusbar"])
        assertEquals("top", move(wide, old)["statusbar"])
    }
}
