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
import llm.slop.folkbox.FolkboxSettings
import llm.slop.folkbox.SettingsStore
import java.io.File

/**
 * Which interface draws the app (Settings › Appearance › Interface, or the Folkbox menu in
 * Classic), and the one-time cards that introduce each to the other. See docs/native-ui-plan.md.
 */
object NativeUi {
    private const val PREFS = "ui"
    private const val KEY_MIGRATED = "nativeMigrated"
    private const val KEY_OFFER = "offerNative"
    private const val KEY_HOME_CARD = "nativeHomeCard"

    const val NATIVE = 0
    const val CLASSIC = 1

    fun isNative(store: SettingsStore): Boolean = store.int(FolkboxSettings.INTERFACE) == NATIVE

    fun set(store: SettingsStore, value: Int) {
        store.catalog.byCfg[FolkboxSettings.INTERFACE]?.let { store.set(it, value) }
    }

    /**
     * Once, on the first start of a version with Native: an upgrade (settings already saved, or
     * the app updated over an older version) keeps Classic and is offered Native by a card; a new install starts in Native.
     * Run before the first screen is drawn. [hadConfig]: config.cfg existed before the settings
     * were loaded (loading them writes one).
     */
    fun migrate(ctx: Context, hadConfig: Boolean) {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_MIGRATED, false)) return
        // config.cfg holds only changed settings, so someone who never changed one has none: an
        // update over an older version counts as an upgrade too.
        val updated = runCatching {
            val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
            pi.lastUpdateTime > pi.firstInstallTime
        }.getOrDefault(false)
        val upgrade = hadConfig || updated
        val store = SettingsStore.get(ctx)
        if (upgrade && store.catalog.byCfg[FolkboxSettings.INTERFACE] != null) {
            val cfg = runCatching { File(ctx.filesDir, "config.cfg").readText() }.getOrDefault("")
            // A config.cfg that already names an interface (one loaded from a .cfg, say) is left alone.
            if (!cfg.lineSequence().any { it.trimStart().startsWith(FolkboxSettings.INTERFACE + ":") }) set(store, CLASSIC)
        }
        prefs.edit().putBoolean(KEY_MIGRATED, true).putBoolean(KEY_OFFER, upgrade).apply()
    }

    /** Classic's card offering Native: shown once to people who upgraded. */
    fun offerNative(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_OFFER, false)
    fun offered(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_OFFER, false).apply()

    /** Native Home's card saying where Classic is: shown until dismissed. */
    fun homeCard(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_HOME_CARD, true)
    fun homeCardSeen(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_HOME_CARD, false).apply()
}
