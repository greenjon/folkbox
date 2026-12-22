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
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupTest {
    @Test fun restoresOnlyFolkboxNames() {
        for (ok in listOf("config.cfg", "sound-bluetooth.cfg", "theme-portrait.cfg", "shortcuts.txt", "most-recent.bmark",
            "bookmarks/%2FMusic%2FAlbum.bmark", "playback.log", "playback_0003.log", "database_changelog.txt",
            "current_playlist.m3u8", "Playlists/Road.m3u8", "Playlists/Old/Car.m3u"))
            assertTrue(ok, Backup.restorable(ok))
        for (bad in listOf("../config.cfg", "bookmarks/../config.cfg", "bookmarks/a/b.bmark", "Playlists/../../x.m3u8",
            "Playlists/.hidden.m3u8", "tagdb.bin", "resume_playlist.json", "Playlists/notes.txt", "/config.cfg"))
            assertFalse(bad, Backup.restorable(bad))
    }

    private fun zip(vararg entries: Pair<String, String>): ByteArrayInputStream {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z -> for ((n, t) in entries) { z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() } }
        return ByteArrayInputStream(out.toByteArray())
    }

    @Test fun readsKnownEntriesAndSkipsTheRest() {
        val e = Backup.read(zip("config.cfg" to "eq enabled: on\n", "../evil.cfg" to "x", "Playlists/Road.m3u8" to "/Music/a.flac\n"))!!
        assertEquals(setOf("config.cfg", "Playlists/Road.m3u8"), e.keys)
        assertEquals("eq enabled: on\n", String(e["config.cfg"]!!))
    }

    @Test fun notABackup() {
        assertNull(Backup.read(ByteArrayInputStream("not a zip".toByteArray())))
        assertNull(Backup.read(zip("photo.jpg" to "x")))
    }
}
