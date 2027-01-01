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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rename on storage that ignores case, where Android adds " (1)" to a name that is taken. */
class RenameTest {
    /** A folder as Android's storage provider treats it; ids are names. */
    private class Folder(vararg files: String) {
        val names = files.toMutableList()
        var refuse: String? = null

        fun provider(id: String, name: String): String? {
            if (name == refuse) return null
            val got = if (names.any { it.equals(name, ignoreCase = true) }) "$name (1)" else name
            names[names.indexOf(id)] = got
            return got
        }

        fun rename(old: String, new: String) =
            FileOps.renameIn(names.map { FileOps.Child(it, it, false, 0, 0) }, old, old, new, ::provider)
    }

    @Test fun changesCaseOnly() {
        val f = Folder("Hard To", "other")
        assertEquals("Hard to", f.rename("Hard To", "Hard to"))
        assertEquals(listOf("Hard to", "other"), f.names)
    }

    @Test fun plainRename() {
        val f = Folder("a", "b")
        assertEquals("c", f.rename("a", "c"))
        assertEquals(listOf("c", "b"), f.names)
    }

    @Test fun refusesAnotherFilesNameInAnyCase() {
        val f = Folder("a", "Song")
        assertNull(f.rename("a", "song"))
        assertEquals(listOf("a", "Song"), f.names)
    }

    @Test fun putsTheOldNameBackIfTheSecondStepFails() {
        val f = Folder("Hard To").apply { refuse = "Hard to" }
        assertNull(f.rename("Hard To", "Hard to"))
        assertEquals(listOf("Hard To"), f.names)
    }

    /** Pasting over "song": [put] does the copy or move. */
    private fun Folder.paste(put: () -> Boolean) =
        FileOps.replacing("song", "song", names.toList(), ::provider, { names.remove(it) }, put)

    @Test fun pasteReplacesTheOldFile() {
        val f = Folder("song", "other")
        assertTrue(f.paste { assertEquals(listOf("song.tmp", "other"), f.names); f.names.add("song") })
        assertEquals(listOf("other", "song"), f.names)
    }

    @Test fun failedPasteKeepsTheOldFile() {
        val f = Folder("song")
        assertFalse(f.paste { false })
        assertEquals(listOf("song"), f.names)
    }

    @Test fun pasteLeavesAnEarlierTmpAlone() {
        val f = Folder("song", "Song.tmp")
        assertTrue(f.paste { f.names.add("song") })
        assertEquals(listOf("Song.tmp", "song"), f.names)
    }

    @Test fun pasteThatCantMoveTheOldFileDoesNothing() {
        val f = Folder("song").apply { refuse = "song.tmp" }
        assertFalse(f.paste { error("must not copy") })
        assertEquals(listOf("song"), f.names)
    }
}
