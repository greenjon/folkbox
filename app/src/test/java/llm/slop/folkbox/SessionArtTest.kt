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
import org.junit.Test

class SessionArtTest {
    @Test fun smallStaysAsIs() = assertEquals(300 to 200, SessionArt.fit(300, 200))
    @Test fun largeSquareScalesDown() = assertEquals(512 to 512, SessionArt.fit(900, 900))
    @Test fun keepsAspect() = assertEquals(512 to 256, SessionArt.fit(1024, 512))
    @Test fun thinStripNeverZero() = assertEquals(512 to 1, SessionArt.fit(4096, 3))
}
