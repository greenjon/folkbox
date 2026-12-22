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

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import llm.slop.folkbox.ui.Splash

/**
 * Play When Bluetooth Connects (a Folkbox setting; Rockbox has nothing like it): Off, Any Device, or
 * This Device, the Bluetooth output that was connected when it was chosen. The player
 * ([SlopPlayer]) asks [wants] when an output appears. The device is kept by name in a preference.
 */
object BluetoothAutoplay {
    const val OFF = 0
    const val ANY = 1
    const val DEVICE = 2

    private const val PREFS = "bluetooth_autoplay"
    private const val NAME = "device"

    /** Bluetooth A2DP, BLE headset, BLE speaker. */
    fun isBluetooth(type: Int) = type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || type == 26 || type == 27

    fun deviceName(ctx: Context): String? =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(NAME, null)

    /** Should [added] start playback? [mode] is the setting's value. */
    fun matches(mode: Int, chosen: String?, added: List<Pair<Int, String>>): Boolean = when (mode) {
        ANY -> added.any { isBluetooth(it.first) }
        DEVICE -> chosen != null && added.any { isBluetooth(it.first) && it.second == chosen }
        else -> false
    }

    fun wants(ctx: Context, added: Array<out AudioDeviceInfo>): Boolean =
        matches(SettingsStore.get(ctx).int(FolkboxSettings.BT_AUTOPLAY), deviceName(ctx),
            added.filter { it.isSink }.map { it.type to it.productName.toString() })

    private var running: Context? = null
    private var last = OFF

    /** Choosing This Device remembers the Bluetooth output connected now, or goes back if there's none. */
    private val listener: () -> Unit = listener@{
        if (quiet) return@listener
        val ctx = running ?: return@listener
        val store = SettingsStore.get(ctx)
        val now = store.int(FolkboxSettings.BT_AUTOPLAY)
        if (now == last) return@listener
        val was = last
        last = now
        if (now != DEVICE) return@listener
        val device = ctx.getSystemService(AudioManager::class.java).getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .firstOrNull { it.isSink && isBluetooth(it.type) }
        if (device == null) {
            last = was
            store.catalog.byCfg[FolkboxSettings.BT_AUTOPLAY]?.let { store.set(it, was) }
            Splash.show(ctx, tr(R.string.bt_autoplay_connect_first), long = true)
            return@listener
        }
        val name = device.productName.toString()
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(NAME, name).apply()
        Splash.show(ctx, tr(R.string.bt_autoplay_device_chosen, name))
    }

    /** From the player's start to its release, as [OutputSets]. */
    fun start(ctx: Context) {
        if (running != null) return
        val app = ctx.applicationContext
        running = app
        val store = SettingsStore.get(app)
        last = store.int(FolkboxSettings.BT_AUTOPLAY)
        store.addListener(listener)
        needsDevice(app)
    }

    /** Set by [Backup.finish] while it loads a backup's config.cfg. */
    var quiet = false

    /** After a restore: This Device is kept only with the device it names. */
    fun afterRestore(ctx: Context) {
        last = SettingsStore.get(ctx).int(FolkboxSettings.BT_AUTOPLAY)
        needsDevice(ctx)
    }

    /**
     * This Device with no device remembered (a backup or .cfg from another phone, the preference
     * cleared) would never play: go back to Off and say so, so choosing it again remembers one.
     */
    private fun needsDevice(ctx: Context) {
        val store = SettingsStore.get(ctx)
        if (store.int(FolkboxSettings.BT_AUTOPLAY) != DEVICE || deviceName(ctx) != null) return
        last = OFF
        store.catalog.byCfg[FolkboxSettings.BT_AUTOPLAY]?.let { store.set(it, OFF) }
        Splash.show(ctx, tr(R.string.bt_autoplay_choose_again), long = true)
    }

    fun stop() {
        val app = running ?: return
        running = null
        SettingsStore.get(app).removeListener(listener)
    }
}
