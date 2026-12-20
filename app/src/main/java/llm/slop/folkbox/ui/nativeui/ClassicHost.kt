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

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.media3.session.MediaController
import llm.slop.folkbox.SettingsStore
import llm.slop.folkbox.ui.Backdrop
import llm.slop.folkbox.ui.BrowserState
import llm.slop.folkbox.ui.Cabbie
import llm.slop.folkbox.ui.ClassicScreen
import llm.slop.folkbox.ui.DatabaseState
import llm.slop.folkbox.ui.LocalWheelHost
import llm.slop.folkbox.ui.Nav
import llm.slop.folkbox.ui.ProvideWheel
import llm.slop.folkbox.ui.Screen
import llm.slop.folkbox.ui.WheelHost

/**
 * A Classic screen inside the Native interface, for what Native has no screen of its own for
 * yet: Rockbox's EQ editors, colour picker, theme and font browsers, plugins and the like.
 * It gets its own Classic stack; leaving its first screen comes back to Native. A Classic
 * screen that goes to Now Playing, the file browser or the database goes to Native's instead.
 */
@Composable
fun ClassicHost(
    request: ClassicRequest,
    controller: MediaController?,
    nnav: NativeNav,
    browser: BrowserState,
    database: DatabaseState,
    pickRoot: () -> Unit,
) {
    val ctx = LocalContext.current
    val nav = remember(request) { request.setup(); Nav().also { it.push(request.screen) } }
    val top = nav.top
    LaunchedEffect(top, nav.stack.size) {
        when {
            nav.stack.size <= 1 -> nnav.classic = null
            top == Screen.NowPlaying -> { nnav.classic = null; nnav.settings = null; nnav.openNowPlaying() }
            top == Screen.Browser -> { nnav.classic = null; nnav.settings = null; nnav.nowPlaying = false; nnav.tab = Tab.Files }
            top == Screen.Database -> { nnav.classic = null; nnav.settings = null; nnav.nowPlaying = false; nnav.tab = Tab.Library }
        }
    }
    if (nav.stack.size <= 1 || top in LEAVES) return
    BackHandler { nav.pop() }
    // Classic's colours come from Theme Settings, as in Classic.
    DisposableEffect(Unit) {
        val store = SettingsStore.get(ctx)
        Cabbie.apply(store)
        val l: () -> Unit = { Cabbie.apply(store) }
        store.addListener(l)
        onDispose { store.removeListener(l) }
    }
    SystemBarIcons(light = Cabbie.isLight)
    val wheel = remember { WheelHost() }
    wheel.ctx = ctx
    wheel.nav = nav
    wheel.controller = controller
    wheel.scope = rememberCoroutineScope()
    wheel.back = androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    Backdrop {
        CompositionLocalProvider(LocalWheelHost provides wheel) {
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                ProvideWheel(wheel, nav.stack.size, top) {
                    ClassicScreen(top, controller, nav, browser, database, pickRoot)
                }
            }
        }
    }
}

private val LEAVES = setOf(Screen.NowPlaying, Screen.Browser, Screen.Database, Screen.MainMenu)
