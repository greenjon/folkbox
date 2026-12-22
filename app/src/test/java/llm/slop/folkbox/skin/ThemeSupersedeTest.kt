/*
 * Folkbox - https://github.com/greenjon/folkbox
 * Copyright (C) 2026 greenjon and the Folkbox contributors
 *
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package llm.slop.folkbox.skin

import org.junit.Assert.assertEquals
import org.junit.Test

/** What installing a package does to the other packages' listings. */
class ThemeSupersedeTest {
    @Test fun samePackageUnderAnotherNameReplacesTheOldListing() {
        val old = "carbon-plus" to listOf("themes/a.cfg", "wps/a.wps", "broken themes/a.cfg")
        assertEquals(listOf("carbon-plus" to null),
            ThemeFiles.supersede(listOf(old), setOf("themes/a.cfg", "wps/a.wps", "fonts/14-DroidSans.fnt")))
    }

    @Test fun brokenMarksGoForFilesWrittenAgain() {
        val other = "pack" to listOf("themes/a.cfg", "themes/b.cfg", "broken themes/a.cfg", "broken themes/b.cfg")
        assertEquals(listOf("pack" to listOf("themes/a.cfg", "themes/b.cfg", "broken themes/b.cfg")),
            ThemeFiles.supersede(listOf(other), setOf("themes/a.cfg")))
    }

    @Test fun unrelatedListingsAreLeftAlone() {
        val other = "pack" to listOf("themes/b.cfg", "broken themes/b.cfg")
        assertEquals(emptyList<Pair<String, List<String>?>>(), ThemeFiles.supersede(listOf(other), setOf("themes/a.cfg")))
    }
}
