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
package llm.slop.folkbox.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import llm.slop.folkbox.SettingsStore

/**
 * Seeking by holding Previous or Next, for both interfaces. Derived from Rockbox's ffwd_rew() in
 * apps/gui/wps.c (Copyright (C) 2002 Jerome Kuptz): it starts at FF/RW Min Step
 * and grows by step >> (acceleration + 3) each repeat, capped at 3% of what's left.
 */
class HoldSeek(private val minStepSeconds: () -> Int, private val acceleration: () -> Int) {
    constructor(store: SettingsStore) : this({ store.int("scan min step") }, { store.int("seek acceleration") })

    /** Where letting go would seek to, shown instead of the position; null when not seeking. */
    var target by mutableStateOf<Long?>(null)
    /** -1 while rewinding, 1 while fast-forwarding, 0 otherwise. */
    var direction by mutableStateOf(0)
        private set
    private var step = 1000L

    /** One repeat of the held button. [durationMs] 0 or less: unknown. */
    fun hold(dir: Int, positionMs: Long, durationMs: Long) {
        direction = dir
        val base = target ?: positionMs
        if (target == null) {
            step = 1000L * minStepSeconds()
        } else {
            val room = if (dir > 0) (if (durationMs > 0) durationMs - base else Long.MAX_VALUE / 4) else base
            step = step.coerceAtMost(maxOf(room * 3 / 100, 500L))
        }
        target = (base + dir * step).coerceIn(0, if (durationMs > 0) durationMs else Long.MAX_VALUE)
        step += step shr (acceleration() + 3)
    }

    /** Ends the seek and returns where to go, or null if there was none. */
    fun release(): Long? {
        direction = 0
        return target.also { target = null }
    }

    companion object {
        /** How often a held button repeats, in milliseconds. */
        const val REPEAT_MS = 150L
    }
}
