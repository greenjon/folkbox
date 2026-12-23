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
package llm.slop.folkbox

/**
 * An ordered list of things to show, kept as text like Rockbox's "root menu order". A hidden item
 * keeps its place with a minus sign: "queue, sound, -lyrics".
 */
object OrderList {
    data class Item(val name: String, val shown: Boolean)

    /**
     * [text]'s items out of [names]. Unknown and repeated names are ignored. A name the text doesn't
     * have goes at the end, shown, so what a later version adds appears for everyone; no text at all
     * is therefore the default.
     */
    fun parse(text: String, names: List<String>): List<Item> {
        val items = text.split(',').map { it.trim() }.map { Item(it.removePrefix("-").trim(), !it.startsWith("-")) }
            .filter { it.name in names }.distinctBy { it.name }
        return items + (names - items.map { it.name }.toSet()).map { Item(it, true) }
    }

    fun format(items: List<Item>): String = items.joinToString(", ") { (if (it.shown) "" else "-") + it.name }
}
