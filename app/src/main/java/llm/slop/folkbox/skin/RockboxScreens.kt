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
package llm.slop.folkbox.skin

/**
 * The screen sizes Rockbox has targets for (third_party/rockbox/firmware/export/config/\*.h:
 * LCD_WIDTH, LCD_HEIGHT), with players to look for on Rockbox's theme site, which lists
 * themes by player (docs/theme-guide-plan.md).
 */
object RockboxScreens {
    /**
     * A screen size; [players] as themes.rockbox.org names them, empty where the site has none
     * with this screen; [themes], how many themes the site had for them (December 2026), 0
     * where not counted.
     */
    class Screen(val w: Int, val h: Int, val players: String, val themes: Int = 0)

    /** Smallest first, roughly. */
    val all = listOf(
        // Below 240 pixels: not checked on the site; the names are Rockbox's (MODEL_NAME).
        Screen(96, 96, "Sansa Zip"),
        Screen(128, 128, "iriver H10 5/6GB, Philips GoGear HDD16x0"),
        Screen(132, 80, "Sansa c200"),
        Screen(128, 160, "Agptek Rocker, Creative ZEN Mozaic, Philips GoGear SA9200, Sony NWZ-E370/E380"),
        Screen(160, 128, "iAudio X5, iriver H10 20GB, Samsung YH-925"),
        Screen(176, 132, "iPod Nano 1G/2G"),
        Screen(176, 220, "Sansa e200, Creative Zen X-Fi3"),
        Screen(220, 176, "iPod Color/Photo, iriver H300, Sansa Fuze, HiFiMAN HM-60x/HM-801"),
        Screen(240, 240, "Anbernic RG Nano", 6),
        Screen(240, 320, "Toshiba Gigabeat F/X, Toshiba Gigabeat S, SanDisk Sansa Fuze+, FiiO M3K, " +
            "Samsung YP-R0, xDuoo X3ii", 84),
        Screen(320, 240, "iPod Video, iPod Classic, AIGO EROS Q / K, Cowon D2, iPod Nano 3rd Gen, " +
            "iBasso DX50, iBasso DX90", 747),
        Screen(240, 400, "Samsung YP-R1, Sony NWZ-A860, Creative Zen X-Fi2", 4),
        Screen(400, 240, "Onda VX747, Onda VX777", 4),
        Screen(480, 272, ""),
        Screen(320, 480, ""),
        Screen(360, 400, "Shanling Q1", 6),
        Screen(480, 640, ""),
        Screen(640, 480, ""),
        Screen(360, 640, "Hidizs AP80 PRO MAX", 12),
        Screen(480, 720, "Hiby R3 Pro II", 1),
        Screen(480, 800, "Hiby R1", 12),
        Screen(800, 480, ""),
    )

    /** The smallest size that holds [w] x [h] (by area: 360x640 before 480x640), or [w] x [h] itself if none does. */
    fun holding(w: Int, h: Int): Pair<Int, Int> =
        all.filter { it.w >= w && it.h >= h }.minByOrNull { it.w * it.h }?.let { it.w to it.h } ?: (w to h)

    /**
     * The sizes worth looking for to fill a [cover] of the space, best first: the ones the theme
     * site has players for, at least 240 pixels each way (smaller ones are scaled so far that
     * they look blocky on a phone), by how much they cover (to the whole percent), then the
     * bigger first.
     */
    fun forScreen(cover: (Screen) -> Float): List<Screen> =
        all.filter { it.themes > 0 && minOf(it.w, it.h) >= 240 }
            .sortedWith(compareByDescending<Screen> { Math.round(cover(it) * 100) }.thenByDescending { it.w * it.h })
}
