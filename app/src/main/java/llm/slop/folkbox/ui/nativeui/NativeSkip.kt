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

import android.content.Context
import androidx.media3.session.MediaController
import llm.slop.folkbox.SettingsStore
import llm.slop.folkbox.ui.Rater

/**
 * Next and Previous for Native's buttons and swipes. They go through the player's own skip rules
 * (Minimum Stars, Skip Rated Tracks, Skip Length, Prevent Track Skipping): seekToNextMediaItem()
 * and seekToPreviousMediaItem() would jump to the neighbouring queue line whatever those say.
 */
object NativeSkip {
    enum class How { NEXT, PREVIOUS, RATER_NEXT, RATER_PREVIOUS }

    /** In Rating Mode a [swipe] always changes track, as on Classic's Rater layout; a button may hop by Skip Length. */
    fun how(forward: Boolean, swipe: Boolean, ratingMode: Boolean): How = when {
        swipe && ratingMode -> if (forward) How.RATER_NEXT else How.RATER_PREVIOUS
        forward -> How.NEXT
        else -> How.PREVIOUS
    }

    fun go(ctx: Context, c: MediaController, forward: Boolean, swipe: Boolean = false) {
        when (how(forward, swipe, Rater.ratingMode(SettingsStore.get(ctx)))) {
            How.NEXT -> c.seekToNext()
            How.PREVIOUS -> c.seekToPrevious()
            How.RATER_NEXT -> Rater.next(ctx, c)
            How.RATER_PREVIOUS -> Rater.previous(c)
        }
    }
}
