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

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import llm.slop.folkbox.FolkboxSettings
import llm.slop.folkbox.SettingsStore
import llm.slop.folkbox.ui.ArtAccent

/** Folkbox green, the seed when wallpaper colours aren't used (or the phone is older than Android 12). */
const val FOLKBOX_SEED = 0xFF3F7A2A.toInt()

fun SchemeRoles.toColorScheme(dark: Boolean): ColorScheme {
    fun c(v: Int) = Color(v)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = c(primary), onPrimary = c(onPrimary), primaryContainer = c(primaryContainer), onPrimaryContainer = c(onPrimaryContainer),
        secondary = c(secondary), onSecondary = c(onSecondary), secondaryContainer = c(secondaryContainer), onSecondaryContainer = c(onSecondaryContainer),
        tertiary = c(tertiary), onTertiary = c(onTertiary), tertiaryContainer = c(tertiaryContainer), onTertiaryContainer = c(onTertiaryContainer),
        background = c(background), onBackground = c(onBackground), surface = c(surface), onSurface = c(onSurface),
        surfaceVariant = c(surfaceVariant), onSurfaceVariant = c(onSurfaceVariant), outline = c(outline), outlineVariant = c(outlineVariant),
        surfaceContainerLowest = c(surfaceContainerLowest), surfaceContainerLow = c(surfaceContainerLow),
        surfaceContainer = c(surfaceContainer), surfaceContainerHigh = c(surfaceContainerHigh),
        surfaceContainerHighest = c(surfaceContainerHighest), surfaceBright = c(surfaceContainerHighest), surfaceDim = c(background),
        surfaceTint = c(primary), inverseSurface = c(inverseSurface), inverseOnSurface = c(inverseOnSurface), inversePrimary = c(inversePrimary),
        error = c(error), onError = c(onError), errorContainer = c(errorContainer), onErrorContainer = c(onErrorContainer),
        scrim = Color.Black,
    )
}

/** The Colours setting's choices (FolkboxSettings.COLOURS). */
object NativeColours {
    const val SYSTEM = 0
    const val ALBUM = 1
    const val LIGHT = 2
    const val DARK = 3
}

/** Whether Native is drawn dark: Light and Dark choose; System and Album follow the system. */
@Composable
fun nativeDark(store: SettingsStore): Boolean {
    val system = isSystemInDarkTheme()
    return when (store.int(FolkboxSettings.COLOURS)) {
        NativeColours.LIGHT -> false
        NativeColours.DARK -> true
        else -> system
    }
}

/** Re-reads settings-driven values when any setting changes. */
@Composable
fun rememberSettingsRevision(store: SettingsStore): Int {
    var rev by remember { mutableIntStateOf(0) }
    DisposableEffect(store) {
        val l: () -> Unit = { rev++ }
        store.addListener(l)
        onDispose { store.removeListener(l) }
    }
    return rev
}

/** The playing cover's colour, for Colours: Album. Shared, so dialogs drawn outside [NativeApp] match it. */
private val coverSeed = mutableStateOf<Int?>(null)

/**
 * The Native interface's colours, by the Colours setting: System (wallpaper colours on Android 12+,
 * else Folkbox green; light or dark as the system is), Album (from the playing cover, [art], when
 * it has a colour, else as System), Light or Dark (Folkbox green, fixed).
 * Only [NativeApp] passes [tracksArt], with the playing track's cover in [art].
 */
@Composable
fun NativeTheme(art: ImageBitmap? = null, tracksArt: Boolean = false, content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val store = remember { SettingsStore.get(ctx) }
    @Suppress("UNUSED_VARIABLE") val rev = rememberSettingsRevision(store)
    val mode = store.int(FolkboxSettings.COLOURS)
    val dark = nativeDark(store)
    val black = dark && store.int(FolkboxSettings.PURE_BLACK) != 0
    if (tracksArt) LaunchedEffect(art, mode) {
        coverSeed.value = if (mode == NativeColours.ALBUM && art != null)
            withContext(Dispatchers.Default) { runCatching { ArtAccent.of(art)?.toArgb() }.getOrNull() } else null
    }
    val cover = coverSeed.value.takeIf { mode == NativeColours.ALBUM }
    val wallpaper = (mode == NativeColours.SYSTEM || mode == NativeColours.ALBUM) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val scheme = remember(dark, black, wallpaper, cover, rev) {
        when {
            cover != null -> SchemeRoles.from(cover, dark, black).toColorScheme(dark)
            wallpaper && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val d = if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
                if (black) d.copy(background = Color.Black, surface = Color.Black, surfaceContainerLowest = Color.Black) else d
            }
            else -> SchemeRoles.from(FOLKBOX_SEED, dark, black).toColorScheme(dark)
        }
    }
    SystemBarIcons(light = !dark)
    MaterialTheme(colorScheme = scheme, content = content)
}

/** Dark status and navigation bar icons on a light background, light ones on dark. */
@Composable
fun SystemBarIcons(light: Boolean) {
    val view = LocalView.current
    // What was there before comes back when this leaves (a Classic screen closing over Native).
    androidx.compose.runtime.DisposableEffect(light) {
        val window = (view.context as? android.app.Activity)?.window
        val c = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        val before = c?.let { it.isAppearanceLightStatusBars to it.isAppearanceLightNavigationBars }
        c?.isAppearanceLightStatusBars = light
        c?.isAppearanceLightNavigationBars = light
        onDispose {
            if (c != null && before != null) {
                c.isAppearanceLightStatusBars = before.first
                c.isAppearanceLightNavigationBars = before.second
            }
        }
    }
}
