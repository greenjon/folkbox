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

import llm.slop.folkbox.FolkboxSettings
import llm.slop.folkbox.OrderList
import llm.slop.folkbox.OrderList.Item
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Customize page's lists (OrderList.kt, NativeCustomize.kt). */
class CustomizeTest {
    private val names = listOf("queue", "sound", "sleep")
    private fun shown(text: String) = OrderList.parse(text, names).filter { it.shown }.map { it.name }

    @Test fun `no text is the default`() = assertEquals(names, shown(""))

    @Test fun `order and hidden items are kept`() {
        val text = "sleep, -queue, sound"
        val items = OrderList.parse(text, names)
        assertEquals(listOf(Item("sleep", true), Item("queue", false), Item("sound", true)), items)
        assertEquals(text, OrderList.format(items))
    }

    @Test fun `unknown and repeated names are ignored, spaces don't matter`() =
        assertEquals(listOf("sound", "queue"), shown(" sound ,gone,,- sleep, sound,-sound,queue"))

    @Test fun `a name the text doesn't have goes at the end, shown`() =
        assertEquals(listOf("sleep", "queue", "sound"), shown("sleep"))

    @Test fun `everything can be hidden`() = assertEquals(emptyList<String>(), shown("-queue, -sound, -sleep"))

    @Test fun `the page has the settings' own names`() {
        val orders = FolkboxSettings.NATIVE_ONLY.filterIsInstance<FolkboxSettings.Order>().associate { it.cfg to it.names }
        assertEquals(orders, Customize.entries.associate { c -> c.cfg to c.parts.map { it.name } })
    }

    @Test fun `the Library keeps a list of its own`() {
        val two = listOf(Item("albums", true), Item("artists", true), Item("playlists", true))
        assertTrue(Customize.Library.canHide(two, "albums"))
        val one = listOf(Item("albums", true), Item("artists", false), Item("playlists", true))
        assertFalse("Playlists only opens a Classic screen", Customize.Library.canHide(one, "albums"))
        assertTrue(Customize.Library.canHide(one, "playlists"))
        assertTrue(Customize.Home.canHide(listOf(Item("pinned", true)), "pinned"))
    }
}
