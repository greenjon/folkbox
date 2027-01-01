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

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaButtonReceiver

/**
 * A play button (headset, Bluetooth) after Folkbox was closed: starts [PlaybackService], which goes on with
 * the saved queue. Its being in the manifest also lets Android keep Folkbox's media card for resuming.
 * With nothing to play it does nothing: a service started for playback has to play.
 */
@UnstableApi
class ResumeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_MEDIA_BUTTON || !PlaybackMemory.hasPlaylist(context)) return
        MediaButtonReceiver().onReceive(context, intent)
    }
}
