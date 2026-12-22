/*
 * Folkbox - https://github.com/greenjon/folkbox
 * Copyright (C) 2026 greenjon and the Folkbox contributors
 *
 * Ports the headphone handling of Rockbox's apps/misc.c (hp_unplug_change,
 * lo_unplug_change) and apps/root_menu.c (unplug_autoresume).
 * Rockbox: misc.c Copyright (C) 2002 by Daniel Stenberg; root_menu.c Copyright (C) 2007 Jonathan Gordon.
 *
 * This program is free software; you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by the Free
 * Software Foundation; either version 2 of the License, or (at your option)
 * any later version.
 *
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package llm.slop.folkbox

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager

/**
 * What Rockbox calls headphones (and line out) on a phone: any output that isn't the phone's own
 * speaker or earpiece. Wired, USB and Bluetooth audio all count.
 */
object Headphones {
    /** "pause on headphone unplug" values (Rockbox unplug_mode). */
    const val OFF = 0
    const val PAUSE = 1
    const val PAUSE_AND_RESUME = 2

    private val TYPES = setOf(
        AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_LINE_ANALOG,
        AudioDeviceInfo.TYPE_LINE_DIGITAL, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        26, // TYPE_BLE_HEADSET (Android 12)
        30, // TYPE_BLE_BROADCAST (Android 13)
    )

    fun isPhones(d: AudioDeviceInfo): Boolean = d.isSink && d.type in TYPES

    /** Rockbox headphones_inserted() || lineout_inserted(). */
    fun present(ctx: Context): Boolean =
        ctx.getSystemService(AudioManager::class.java).getDevices(AudioManager.GET_DEVICES_OUTPUTS).any(::isPhones)

    /**
     * Rockbox root_menu.c: with "disable autoresume if phones not present" on, starting on the
     * playing screen (and so resuming) needs headphones.
     */
    fun resumeAllowed(ctx: Context): Boolean =
        SettingsStore.get(ctx).int(FolkboxSettings.UNPLUG_AUTORESUME) == 0 || present(ctx)
}
