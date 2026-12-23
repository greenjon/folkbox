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
package llm.slop.folkbox.ui.nativeui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * The Native interface's icons: plain line drawings on a 24-unit grid, built from SVG path
 * data so the app doesn't carry Material's whole icon library. [androidx.compose.material3.Icon]
 * tints them.
 */
object NIcons {
    /** [mirror]: an arrow along the line of reading, turned round in right-to-left languages. */
    private fun line(name: String, d: String, width: Float = 1.8f, mirror: Boolean = false) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = mirror)
        .addPath(PathParser().parsePathString(d).toNodes(), stroke = SolidColor(Color.Black), strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        .build()

    private fun solid(name: String, d: String) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(PathParser().parsePathString(d).toNodes(), fill = SolidColor(Color.Black))
        .build()

    val Home by lazy { line("home", "M4 11l8-7l8 7v9h-5v-6h-6v6H4z") }
    val Library by lazy { line("library", "M4 4h4v16H4z M10 4h4v16h-4z M16 5l4 1l-3 14l-4-1z") }
    val Folder by lazy { line("folder", "M3 6.5h6l2 2h10V18H3z") }
    val Search by lazy { line("search", "M10.5 4a6.5 6.5 0 1 1 0 13a6.5 6.5 0 1 1 0-13z M15.5 15.5L20 20") }
    val Shuffle by lazy { line("shuffle", "M4 7h3c4 0 6 10 10 10h3 M4 17h3c1.5 0 2.7-1.4 3.8-3 M13.2 10c1.1-1.6 2.3-3 3.8-3h3 M18 4l3 3l-3 3 M18 14l3 3l-3 3") }
    val Repeat by lazy { line("repeat", "M4 11V9a2 2 0 0 1 2-2h13 M16 4l3 3l-3 3 M20 13v2a2 2 0 0 1-2 2H5 M8 20l-3-3l3-3") }
    val RepeatOne by lazy { line("repeat1", "M4 11V9a2 2 0 0 1 2-2h13 M16 4l3 3l-3 3 M20 13v2a2 2 0 0 1-2 2H5 M8 20l-3-3l3-3 M11.5 10.5l1.5-1v5") }
    val Queue by lazy { line("queue", "M4 6h16 M4 11h16 M4 16h8 M16 13.5l5 3l-5 3z") }
    val Sound by lazy { line("sound", "M6 4v16 M12 4v16 M18 4v16 M3.5 14h5 M9.5 8h5 M15.5 16h5") }
    val Moon by lazy { line("moon", "M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5z") }
    val Lyrics by lazy { line("lyrics", "M5 5h14v10H9l-4 4z M8.5 9h7 M8.5 12h4") }
    val Info by lazy { line("info", "M12 3a9 9 0 1 1 0 18a9 9 0 1 1 0-18z M12 11v5 M12 8h.01") }
    val Globe by lazy { line("globe", "M12 3a9 9 0 1 1 0 18a9 9 0 1 1 0-18z M3.5 12h17 M12 3c2.4 2.5 3.6 5.5 3.6 9s-1.2 6.5-3.6 9 M12 3c-2.4 2.5-3.6 5.5-3.6 9s1.2 6.5 3.6 9") }
    val More by lazy { line("more", "M12 5h.01 M12 12h.01 M12 19h.01", 3f) }
    val Star by lazy { line("star", "M12 3.5l2.6 5.3l5.9.9l-4.25 4.1l1 5.8L12 16.9l-5.25 2.7l1-5.8L3.5 9.7l5.9-.9z", 1.6f) }
    val StarFilled by lazy { solid("starf", "M12 3.5l2.6 5.3l5.9.9l-4.25 4.1l1 5.8L12 16.9l-5.25 2.7l1-5.8L3.5 9.7l5.9-.9z") }
    val Down by lazy { line("down", "M6 9l6 6l6-6") }
    val Back by lazy { line("back", "M19 12H5 M11 6l-6 6l6 6", mirror = true) }
    val Chevron by lazy { line("chev", "M9 6l6 6l-6 6", mirror = true) }
    val Gear by lazy { line("gear", "M18.83 10.47 L21.20 10.61 L21.20 13.39 L18.83 13.53 L17.91 15.75 L19.48 17.52 L17.52 19.48 L15.75 17.91 L13.53 18.83 L13.39 21.20 L10.61 21.20 L10.47 18.83 L8.25 17.91 L6.48 19.48 L4.52 17.52 L6.09 15.75 L5.17 13.53 L2.80 13.39 L2.80 10.61 L5.17 10.47 L6.09 8.25 L4.52 6.48 L6.48 4.52 L8.25 6.09 L10.47 5.17 L10.61 2.80 L13.39 2.80 L13.53 5.17 L15.75 6.09 L17.52 4.52 L19.48 6.48 L17.91 8.25Z M12 9a3 3 0 1 1 0 6a3 3 0 1 1 0-6z") }
    val Pin by lazy { line("pin", "M9 4h6l-1 6l3 3H7l3-3z M12 13v7") }
    val Bookmark by lazy { line("bookmark", "M7 4h10v16l-5-4l-5 4z") }
    val Drag by lazy { line("drag", "M5 9h14 M5 15h14") }
    val Note by lazy { line("note", "M9 18V5l10-2v13 M9 18a2.5 2.5 0 1 1-5 0a2.5 2.5 0 1 1 5 0z M19 16a2.5 2.5 0 1 1-5 0a2.5 2.5 0 1 1 5 0z") }
    val AddQueue by lazy { line("addq", "M4 6h12 M4 11h12 M4 16h7 M17 13v7 M13.5 16.5h7") }
    val PlayNext by lazy { line("playnext", "M4 6h16 M4 11h7 M14 9.5l6 3.5l-6 3.5z M4 16h7") }
    val Playlist by lazy { line("plist", "M4 6h12 M4 11h12 M4 16h6 M18 10v10 M18 20a2 2 0 1 1-4 0a2 2 0 1 1 4 0z M18 10l3-1") }
    val Person by lazy { line("person", "M12 4a4 4 0 1 1 0 8a4 4 0 1 1 0-8z M4 20c1.5-4 4.5-6 8-6s6.5 2 8 6") }
    val Disc by lazy { line("disc", "M12 3a9 9 0 1 1 0 18a9 9 0 1 1 0-18z M12 10a2 2 0 1 1 0 4a2 2 0 1 1 0-4z") }
    val Clock by lazy { line("clock", "M12 3a9 9 0 1 1 0 18a9 9 0 1 1 0-18z M12 7v5l3 2") }
    val Close by lazy { line("close", "M6 6l12 12 M18 6L6 18") }
    val Check by lazy { line("check", "M5 12.5l4.5 4.5L19 7.5") }
    val Sort by lazy { line("sort", "M4 7h10 M4 12h7 M4 17h4 M18 5v14 M15 16l3 3l3-3") }
    val Trash by lazy { line("trash", "M5 7h14 M10 7V4.5h4V7 M7 7l1 13h8l1-13") }
    val Save by lazy { line("save", "M5 4h11l3 3v13H5z M8 4v5h7V4 M8 20v-6h8v6") }
    val EqBars by lazy { line("eqbars", "M6 18V11 M10 18V6 M14 18v-9 M18 18v-4", 2.4f) }
    val Palette by lazy { line("palette", "M12 3a9 9 0 1 0 0 18c1 0 1.5-.8 1.5-1.5c0-1-.8-1.3-.8-2.2c0-.8.7-1.3 1.5-1.3H17a4 4 0 0 0 4-4c0-4.4-4-9-9-9z M7.5 11.5h.01 M10 7.5h.01 M14.5 7.5h.01") }
    val Speaker by lazy { line("speaker", "M4 9v6h4l5 4V5L8 9H4z M16.5 8.5a5 5 0 0 1 0 7 M19 6a8.5 8.5 0 0 1 0 12") }
    val PlayCircle by lazy { line("playc", "M12 3a9 9 0 1 1 0 18a9 9 0 1 1 0-18z M10 8.5l5.5 3.5l-5.5 3.5z") }
    val ListAdd by lazy { line("listadd", "M4 6h16 M4 11h16 M4 16h8 M18 13v7 M14.5 16.5h7") }
    val Mic by lazy { line("mic", "M12 3a3 3 0 0 0-3 3v6a3 3 0 0 0 6 0V6a3 3 0 0 0-3-3z M5.5 11a6.5 6.5 0 0 0 13 0 M12 17.5V21") }
    val Backup by lazy { line("backup", "M6 3.5h9l3.5 3.5v13.5H6z M9 11h6 M9 15h6") }
    val Wheel by lazy { line("wheel", "M12 3a9 9 0 1 1 0 18a9 9 0 1 1 0-18z M12 9a3 3 0 1 1 0 6a3 3 0 1 1 0-6z M12 4.5v2 M12 17.5v2") }
    val Refresh by lazy { line("refresh", "M20 11a8 8 0 1 0-2.3 5.7 M20 5v6h-6") }
    val Puzzle by lazy { line("plugin", "M5 8h3a2 2 0 1 1 4 0h3v3a2 2 0 1 1 0 4v3H5z") }
    val Plus by lazy { line("plus", "M12 5v14 M5 12h14") }

    val Play by lazy { solid("play", "M8 5.5v13l10.5-6.5z") }
    val Pause by lazy { solid("pause", "M7 5h3.5v14H7z M13.5 5H17v14h-3.5z") }
    val Next by lazy { solid("next", "M6 5.5v13l10-6.5z M16 5.5h2.5v13H16z") }
    val Prev by lazy { solid("prev", "M18 5.5v13l-10-6.5z M5.5 5.5h2.5v13H5.5z") }
}
