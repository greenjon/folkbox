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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Classic's Settings menu leaves out what Folkbox doesn't do. */
class UsedMenuTest {
    private fun menu(name: String, vararg items: RbMenuItem) = RbMenuItem(RbMenuItem.MT_MENU, name, -1, null, null, items.toList())
    private fun setting(i: Int) = RbMenuItem(RbMenuItem.MT_SETTING, "s$i", i, null, null, emptyList())
    private fun function(f: String) = RbMenuItem(RbMenuItem.MT_FUNCTION_CALL, f, -1, f, null, emptyList())

    private fun names(m: RbMenuItem): List<String> = m.items.flatMap { listOf(it.text) + names(it) }

    @Test fun leavesOutUnusedItemsAndEmptyMenus() {
        val root = menu("root", menu("a", setting(1), setting(2), function("yes")), menu("b", setting(2), function("no")), menu("c", menu("d")))
        assertEquals(listOf("a", "s1", "yes"), names(RbCatalog.usedOnly(root, { it.setting == 1 }, { it.function == "no" })))
    }

    @Test fun knowsWhatIsUsed() {
        assertTrue(SettingsStore.isUsed("scroll speed"))
        assertTrue(SettingsStore.isUsed("eq filter 3"))
        assertFalse(SettingsStore.isUsed("keyclick"))
        assertFalse(SettingsStore.isUsed(null))
    }
}
