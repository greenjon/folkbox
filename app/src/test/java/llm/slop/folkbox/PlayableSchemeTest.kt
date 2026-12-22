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

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayableSchemeTest {
    @Test fun onlyFilesAndContent() {
        assertTrue(playableScheme("content"))
        assertTrue(playableScheme("FILE"))
        for (s in listOf("http", "https", "rtsp", "data", "android.resource", "", null)) assertFalse(s.toString(), playableScheme(s))
    }
}
