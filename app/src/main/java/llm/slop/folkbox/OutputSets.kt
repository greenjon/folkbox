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
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import llm.slop.folkbox.ui.Splash
import java.io.File

/**
 * Sound Settings per Output (docs/output-sets-plan.md): one set of sound settings for each kind of
 * output, saved as a Rockbox `.cfg` beside config.cfg and loaded when the output changes. Off by
 * default; Rockbox has nothing like it.
 */
object OutputSets {
    enum class Output(val file: String, val label: Int) {
        SPEAKER("speaker", R.string.output_speaker),
        WIRED("wired", R.string.output_wired),
        BLUETOOTH("bluetooth", R.string.output_bluetooth),
        USB("usb", R.string.output_usb),
    }

    private const val PREFS = "output_sets"
    private const val ACTIVE = "active"
    private const val SETTLE_MS = 300L

    /** Which set a device's sound goes in. */
    fun outputOf(type: Int): Output = when (type) {
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, 26 /* TYPE_BLE_HEADSET */, 27 /* TYPE_BLE_SPEAKER */, 30 /* TYPE_BLE_BROADCAST */ ->
            Output.BLUETOOTH
        AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_LINE_ANALOG,
        AudioDeviceInfo.TYPE_LINE_DIGITAL, AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_HDMI_ARC,
        29 /* TYPE_HDMI_EARC */, AudioDeviceInfo.TYPE_AUX_LINE -> Output.WIRED
        AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_ACCESSORY -> Output.USB
        else -> Output.SPEAKER
    }

    /** Before Android 13, the output media would use: the order Android's media routing prefers. */
    private val PREFERENCE = listOf(Output.BLUETOOTH, Output.WIRED, Output.USB)

    /** The output media plays on now. */
    fun current(ctx: Context): Output {
        val am = ctx.getSystemService(AudioManager::class.java)
        if (Build.VERSION.SDK_INT >= 33) {
            val media = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
            am.getAudioDevicesForAttributes(media).firstOrNull()?.let { return outputOf(it.type) }
        }
        val present = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter { it.isSink }.map { outputOf(it.type) }.toSet()
        return PREFERENCE.firstOrNull { it in present } ?: Output.SPEAKER
    }

    fun file(ctx: Context, o: Output) = File(ctx.filesDir, "sound-${o.file}.cfg")

    /** A set's text: what Rockbox's Save Sound Settings writes, and the EQ. */
    fun setText(store: SettingsStore): String =
        store.toCfg(SettingsStore.SAVE_SOUND) +
            store.toCfg(SettingsStore.SAVE_EQ).lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }
                .joinToString("") { "$it\n" }

    private var running: Context? = null
    private val handler by lazy { Handler(Looper.getMainLooper()) }
    private var lastWritten: String? = null
    private var wasOn = false

    private fun on(store: SettingsStore) = store.int(FolkboxSettings.SOUND_PER_OUTPUT) != 0

    private fun active(ctx: Context): Output? =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(ACTIVE, null)
            ?.let { name -> Output.entries.firstOrNull { it.file == name } }

    private fun setActive(ctx: Context, o: Output?) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(ACTIVE, o?.file).apply()
    }

    /** Saves the set in use after each change; turning the setting on starts with the settings in use. */
    private val listener: () -> Unit = listener@{
        if (quiet) return@listener
        val ctx = running ?: return@listener
        val store = SettingsStore.get(ctx)
        val now = on(store)
        if (now && !wasOn) {
            val o = current(ctx)
            setActive(ctx, o)
            save(ctx, store, o)
            Splash.show(ctx, tr(R.string.output_set_in_use, tr(o.label)))
        } else if (now) {
            active(ctx)?.let { save(ctx, store, it) }
        } else if (wasOn) {
            setActive(ctx, null)
        }
        wasOn = now
    }

    /** Set by [Backup.finish] while it loads a backup's config.cfg. */
    var quiet = false

    /**
     * After a restore: the set for the output in use is the one the backup holds for it (restored
     * as a file), not the sound settings config.cfg had on whatever output the backup was made on.
     */
    fun afterRestore(ctx: Context) {
        val store = SettingsStore.get(ctx)
        lastWritten = null
        wasOn = on(store)
        if (!wasOn) { setActive(ctx, null); return }
        val o = current(ctx)
        setActive(ctx, o)
        val text = runCatching { file(ctx, o).readText() }.getOrNull()
        if (text != null) {
            lastWritten = text
            store.loadCfg(text)
        } else {
            save(ctx, store, o)
        }
    }

    private fun save(ctx: Context, store: SettingsStore, o: Output) {
        val text = setText(store)
        if (text == lastWritten) return
        try {
            FileOps.writeFileAtomic(file(ctx, o), text)
            lastWritten = text
        } catch (e: Exception) {
            Log.w("Folkbox", "can't save ${file(ctx, o).name}", e)
        }
    }

    private val check = Runnable { running?.let(::follow) }

    private val devices = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) = later()
        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) = later()
        private fun later() { handler.removeCallbacks(check); handler.postDelayed(check, SETTLE_MS) }
    }

    /** The output changed: load its set, or start it from the settings in use. */
    private fun follow(ctx: Context) {
        val store = SettingsStore.get(ctx)
        if (!on(store)) return
        val o = current(ctx)
        if (o == active(ctx)) return
        setActive(ctx, o)
        val f = file(ctx, o)
        val text = runCatching { f.readText() }.getOrNull()
        if (text != null) {
            lastWritten = text
            store.loadCfg(text)
        } else {
            lastWritten = null   // the text last written was another output's file
            save(ctx, store, o)
        }
        Splash.show(ctx, tr(R.string.output_set_in_use, tr(o.label)))
    }

    /** From the player's start to its release: follows the output while there's something to play. */
    fun start(ctx: Context) {
        val app = ctx.applicationContext
        if (running != null) return
        running = app
        val store = SettingsStore.get(app)
        wasOn = on(store)
        store.addListener(listener)
        app.getSystemService(AudioManager::class.java).registerAudioDeviceCallback(devices, handler)
        // The output may have changed while Folkbox was closed.
        handler.post(check)
    }

    fun stop() {
        val app = running ?: return
        running = null
        handler.removeCallbacks(check)
        SettingsStore.get(app).removeListener(listener)
        app.getSystemService(AudioManager::class.java).unregisterAudioDeviceCallback(devices)
    }
}
