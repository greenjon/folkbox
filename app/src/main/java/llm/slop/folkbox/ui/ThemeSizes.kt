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

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import llm.slop.folkbox.FileOps
import llm.slop.folkbox.RbFlags
import llm.slop.folkbox.RbSetting
import llm.slop.folkbox.SettingsStore
import llm.slop.folkbox.skin.ThemeFiles
import java.io.File

/*
 * Fitting the theme to the screen as it changes (docs/theme-fit-plan.md, F2). Installed .cfg
 * files whose names differ only in a screen size ("cabbiev2 240x320", "cabbiev2 320x240") are
 * one theme. The size in use is the one that covers the most of the space it has, except with a
 * panel, where the theme's size sets the panel's: there it's the size the user chose for that
 * orientation, else 320x240 ([pickSize]). Landscape can have theme settings of its own.
 */

/** The .cfg in [themes] whose skin is the one in use, preferring one whose settings all still hold. */
internal fun currentTheme(ctx: Context, store: SettingsStore, themes: List<ThemeFiles.Theme>): ThemeFiles.Theme? {
    val files = ThemeFiles.files(ctx)
    val wps = store.catalog.byCfg["wps"]?.let { store.text(it) }?.let { ThemeFiles.skinFile(files, it) } ?: return null
    val same = themes.filter { t -> t.value("wps")?.let { ThemeFiles.skinFile(files, it) } == wps }
    return same.firstOrNull { store.holds(it.values) } ?: same.firstOrNull()
}

/** [theme]'s family in [themes] (itself alone when it has no other sizes) with their LCD sizes. */
internal fun sizesOf(ctx: Context, theme: ThemeFiles.Theme, themes: List<ThemeFiles.Theme>): List<Pair<ThemeFiles.Theme, Pair<Int, Int>>> =
    themes.filter { it.family == theme.family }.mapNotNull { t -> ThemeFiles.lcdSize(ctx, t)?.let { t to it } }

/** Of [theme]'s family, the size to use in a [w] x [h] space ([pickSize]); [landscape] and [panel], as in [ThemeArea]. */
internal fun bestSize(ctx: Context, theme: ThemeFiles.Theme, themes: List<ThemeFiles.Theme>, w: Float, h: Float, fill: Boolean, landscape: Boolean, panel: Boolean): Pair<ThemeFiles.Theme, Pair<Int, Int>>? {
    val sizes = sizesOf(ctx, theme, themes)
    return sizes.getOrNull(pickSize(sizes.map { it.second }, ThemeSizeChoice.get(ctx, theme.family, landscape), panel, w, h, fill))
}

/** The size the user chose for each theme family with a panel, per orientation ([pickSize]); app state, not a setting. */
internal object ThemeSizeChoice {
    /** Changes with every choice, for whatever follows them. */
    var revision by mutableStateOf(0)
        private set
    private fun prefs(ctx: Context, landscape: Boolean) =
        ctx.getSharedPreferences(if (landscape) "theme_size_landscape" else "theme_size", Context.MODE_PRIVATE)
    fun get(ctx: Context, family: String, landscape: Boolean): Pair<Int, Int>? = prefs(ctx, landscape).getString(family, null)?.split('x')
        ?.let { p -> p.getOrNull(0)?.toIntOrNull()?.let { w -> p.getOrNull(1)?.toIntOrNull()?.let { h -> w to h } } }
    /** [size] null: Automatic. */
    fun set(ctx: Context, family: String, landscape: Boolean, size: Pair<Int, Int>?) {
        prefs(ctx, landscape).edit().apply { if (size == null) remove(family) else putString(family, "${size.first}x${size.second}") }.apply()
        revision++
    }
}

/** The settings that move the theme from size [from] to [to], as .cfg lines ([resizeValues]). */
internal fun resizeCfg(store: SettingsStore, from: ThemeFiles.Theme, to: ThemeFiles.Theme): String =
    resizeValues(from.values, to.values, store.catalog.byCfg) { cfg, v -> store.holds(listOf(cfg to v)) }
        .joinToString("\n") { (cfg, v) -> "$cfg: $v" }

/**
 * What to set to move from a theme's [from] .cfg values to its [to] ones: [to]'s, except where the
 * settings no longer hold ([holds]) [from]'s (a colour or font changed since), which stay. A theme
 * setting that a .cfg leaves out, or gives a value Rockbox refuses, counts as the default, which
 * loading that theme gives it: so a status bar skin only one size has goes with that size. The
 * skin always changes, since it is the size.
 */
internal fun resizeValues(
    from: List<Pair<String, String>>, to: List<Pair<String, String>>,
    settings: Map<String, RbSetting>, holds: (cfg: String, value: String) -> Boolean,
): List<Pair<String, String>> {
    fun List<Pair<String, String>>.given(cfg: String): String? {
        val s = settings[cfg]
        val v = lastOrNull { it.first == cfg }?.second
        if (v != null && (s == null || s.isText || s.fromCfg(v) != null)) return v
        return s?.takeIf { it.has(RbFlags.F_THEMESETTING) }?.themeDefault
    }
    return (to + from).map { it.first }.distinct().mapNotNull { cfg ->
        val new = to.given(cfg) ?: return@mapNotNull null
        val old = from.given(cfg)
        if (cfg == "wps" || old == null || holds(cfg, old)) cfg to new else null
    }
}

/**
 * With Own Theme in Landscape on, the theme settings (Rockbox's theme group, what Save Theme
 * Settings writes) are kept apart for portrait and landscape: turning the phone stores the
 * outgoing orientation's and loads the incoming one's. Until landscape has one of its own, it
 * starts as a copy. Returns whether settings were loaded.
 */
internal suspend fun swapThemeSlot(ctx: Context, store: SettingsStore, landscape: Boolean): Boolean {
    val last = File(ctx.filesDir, SLOT_FILE)
    val now = if (landscape) LANDSCAPE else PORTRAIT
    // The settings are read and loaded on the main thread, the files on IO.
    if (store.int(llm.slop.folkbox.FolkboxSettings.LANDSCAPE_THEME) == 0) { withContext(Dispatchers.IO) { last.delete() }; return false }
    val was = withContext(Dispatchers.IO) { last.takeIf { it.isFile }?.readText()?.trim() }
    if (was == null) withContext(Dispatchers.IO) { FileOps.writeFileAtomic(last, now) }
    if (was == null || was == now) return false
    val outgoing = store.toCfg(SettingsStore.SAVE_THEME)
    val mine = withContext(Dispatchers.IO) {
        // The outgoing slot's settings first, then the marker: a kill in between redoes the swap.
        FileOps.writeFileAtomic(File(ctx.filesDir, "theme-$was.cfg"), outgoing)
        FileOps.writeFileAtomic(last, now)
        File(ctx.filesDir, "theme-$now.cfg").takeIf { it.isFile }?.readText()
    } ?: return false
    store.loadCfg(mine)
    return true
}

private const val SLOT_FILE = "theme-slot"
private const val PORTRAIT = "portrait"
private const val LANDSCAPE = "landscape"

/**
 * Keeps the theme in use suited to [ThemeArea] as it changes: first the orientation's own theme
 * settings ([swapThemeSlot]), then the theme's size that suits the space best.
 */
@Composable
internal fun FollowThemeSize() {
    val ctx = LocalContext.current
    val store = remember { SettingsStore.get(ctx) }
    fun key() = store.catalog.byCfg["wps"]?.let { store.text(it) } to store.int(llm.slop.folkbox.FolkboxSettings.LANDSCAPE_THEME)
    var watched by remember { mutableStateOf(key()) }
    DisposableEffect(store) {
        val l: () -> Unit = { watched = key() }
        store.addListener(l)
        onDispose { store.removeListener(l) }
    }
    val area = ThemeArea.size
    val landscape = ThemeArea.landscape
    val panel = ThemeArea.panel
    val fill = fillScaling
    val chosen = ThemeSizeChoice.revision
    // A new Screen Size for a skin changes which of the theme's sizes suits best.
    val drawnFor by ThemeFiles.drawnForChanges.collectAsState()
    LaunchedEffect(area, landscape, panel, fill, watched, chosen, drawnFor) {
        if (area.width <= 0 || area.height <= 0) return@LaunchedEffect
        // A loaded slot changes the settings, which runs this again for the size.
        if (swapThemeSlot(ctx, store, landscape)) return@LaunchedEffect
        if (WpsLayout.of(store) != WpsLayout.SKIN) return@LaunchedEffect
        val cfg = withContext(Dispatchers.IO) {
            val themes = ThemeFiles.themes(ctx)
            val now = currentTheme(ctx, store, themes) ?: return@withContext null
            val best = bestSize(ctx, now, themes, area.width.toFloat(), area.height.toFloat(), fill, landscape, panel)?.first
            if (best == null || best.file == now.file) null else resizeCfg(store, now, best)
        }
        if (cfg != null) store.loadCfg(cfg)
    }
}
