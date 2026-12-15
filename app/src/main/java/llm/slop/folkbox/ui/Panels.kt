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
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.media3.session.MediaController
import llm.slop.folkbox.FolkboxSettings
import llm.slop.folkbox.R
import llm.slop.folkbox.SettingsStore
import llm.slop.folkbox.tr
import kotlin.math.ceil
import kotlin.math.min

/*
 * Panels (docs/panels-plan.md): the space below the screen in portrait, beside it in landscape,
 * holds one of the panels ticked in Theme Settings › Folkbox › Panels. The While Playing Screen
 * switches between them with a strip of dots; every other screen shows the wheel or nothing.
 * A theme fills the phone's short side at its own shape, and the panel gets the rest.
 */

enum class Panel(val cfg: String) { WHEEL(FolkboxSettings.WHEEL), PLAYLIST(FolkboxSettings.PANEL_PLAYLIST) }

/**
 * What the panel slot holds on one screen: [shown] (null, no slot), the panels to switch between
 * on the While Playing Screen ([available]), whether the strip's space is kept and its dots shown.
 */
internal data class PanelChoice(val shown: Panel?, val available: List<Panel>, val strip: Boolean, val dots: Boolean)

/** [ticked] panels; [remembered], the one last shown; TalkBack has no wheel; landscape with side None, no panel. */
internal fun choosePanel(ticked: List<Panel>, remembered: Panel?, nowPlaying: Boolean, talkBack: Boolean, noSide: Boolean): PanelChoice {
    val available = if (noSide) emptyList() else ticked.filter { !(talkBack && it == Panel.WHEEL) }
    val shown = if (nowPlaying) remembered?.takeIf { it in available } ?: available.firstOrNull()
        else Panel.WHEEL.takeIf { it in available }
    // Menus keep the strip's space, so the screen is the same size as on the While Playing Screen.
    val strip = shown != null && available.size >= 2
    return PanelChoice(shown, available, strip, strip && nowPlaying)
}

/**
 * How the phone's long side is shared: the screen's part (the rest when null), the panel slot's,
 * and the wheel's size; pixels. Heights in portrait, widths in landscape.
 */
internal data class PanelSplit(val screen: Float?, val slot: Float, val wheel: Float)

/**
 * The split of [w] x [h] (in portrait less the strip) between screen and panel, which sit above
 * one another, or side by side in [landscape]. Without a theme ([lcd] null) the slot is [wheel]
 * and its [pad]; with one, the theme fills the short side at its own shape, down to leaving a
 * slot for a wheel of [minWheel] (or [wheel], if smaller), and the slot gets the rest.
 */
internal fun panelSplit(w: Float, h: Float, landscape: Boolean, lcd: IntSize?, fill: Boolean, wheel: Float, minWheel: Float, pad: Float): PanelSplit {
    if (lcd == null || lcd.width <= 0 || lcd.height <= 0) return PanelSplit(null, wheel + pad, wheel)
    val long = if (landscape) w else h
    val most = themeLength(long, wheel, minWheel, pad)
    val k = if (landscape) fit(lcd.width, lcd.height, most, h, fill).first else fit(lcd.width, lcd.height, w, most, fill).first
    val screen = min(ceil((if (landscape) lcd.width else lcd.height) * k), most)
    val slot = long - screen
    return PanelSplit(screen, slot, min(wheel, slot - pad).coerceAtLeast(0f))
}

/** The most of the phone's [long] side a theme can have with a panel: all but the smallest slot. */
internal fun themeLength(long: Float, wheel: Float, minWheel: Float, pad: Float): Float =
    (long - min(wheel, minWheel) - pad).coerceAtLeast(1f)

/** The panel last shown on the While Playing Screen: state, not a setting. */
private object RememberedPanel {
    private const val KEY = "panel"
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("global_status", Context.MODE_PRIVATE)
    fun get(ctx: Context): Panel? = prefs(ctx).getString(KEY, null)?.let { n -> Panel.entries.firstOrNull { it.name == n } }
    fun set(ctx: Context, p: Panel) = prefs(ctx).edit().putString(KEY, p.name).apply()
}

/** Whether TalkBack (touch exploration) is on, kept up to date. */
@Composable
private fun rememberTalkBack(): Boolean {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        val am = ctx.getSystemService(AccessibilityManager::class.java)
        on = am.isTouchExplorationEnabled
        val l = AccessibilityManager.TouchExplorationStateChangeListener { on = it }
        am.addTouchExplorationStateChangeListener(l)
        onDispose { am.removeTouchExplorationStateChangeListener(l) }
    }
    return on
}

/**
 * The screen and the panel slot. [lcd] is the theme's LCD size, null without a theme. Sets
 * [WheelHost.on] (the wheel is showing now) and [ThemeArea] (the most space a theme can have).
 */
@Composable
fun PanelFrame(host: WheelHost, controller: MediaController?, nav: Nav, lcd: IntSize?, screen: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val store = remember { SettingsStore.get(ctx) }
    var settings by remember { mutableIntStateOf(0) }
    DisposableEffect(store) {
        val l: () -> Unit = { settings++ }
        store.addListener(l)
        onDispose { store.removeListener(l) }
    }
    val talkBack = rememberTalkBack()
    var remembered by remember { mutableStateOf(RememberedPanel.get(ctx)) }
    // The screen moves between the layouts below (turning the phone, a panel on or off) rather
    // than starting again in each: a submenu, a list's place and the like stay as they were.
    val current by rememberUpdatedState(screen)
    val moving = remember { movableContentOf { current() } }
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        @Suppress("UNUSED_EXPRESSION") settings
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val landscape = w > h
        val side = store.int(FolkboxSettings.WHEEL_SIDE) // 0 right, 1 left, 2 none
        val sens = WheelMotion.STEP_DEGREES.getOrElse(store.int(FolkboxSettings.WHEEL_SENSITIVITY)) { 15f }
        val ticked = Panel.entries.filter { store.int(it.cfg) != 0 }
        val noSide = landscape && side == 2
        val choice = choosePanel(ticked, remembered, nav.top == Screen.NowPlaying, talkBack, noSide)
        val wantWheel = choice.shown == Panel.WHEEL
        if (host.on != wantWheel) host.on = wantWheel
        val pad = with(density) { 16.dp.toPx() }
        val stripPx = with(density) { STRIP.toPx() }
        val minWheel = with(density) { MIN_WHEEL.toPx() }
        val fill = fillScaling
        // The While Playing Screen's panels decide the theme's space, so menus and Now Playing agree.
        val npStrip = if (choice.available.size >= 2) stripPx else 0f
        val portraitWheel = min(w * 0.8f, h * 0.42f)
        val sideWheel = min(h * 0.85f, w * 0.42f)
        val area = when {
            choice.available.isEmpty() -> IntSize(w.toInt(), h.toInt())
            landscape -> IntSize(themeLength(w, sideWheel, sideWheel, pad).toInt(), h.toInt())
            else -> IntSize(w.toInt(), themeLength(h - npStrip, portraitWheel, minWheel, pad).toInt())
        }
        val panelArea = choice.available.isNotEmpty()
        val whole = IntSize(w.toInt(), h.toInt())
        SideEffect {
            ThemeArea.landscape = landscape
            ThemeArea.size = area
            ThemeArea.screen = whole
            ThemeArea.panel = panelArea
        }
        val strip = if (choice.strip) stripPx else 0f
        val pick: (Panel) -> Unit = { p -> remembered = p; RememberedPanel.set(ctx, p) }
        val dp = { px: Float -> with(density) { px.toDp() } }
        @Composable
        fun Strip(modifier: Modifier) {
            if (choice.strip) PanelStrip(choice.available, choice.shown, choice.dots, pick, modifier)
        }
        @Composable
        fun PanelContent(wheel: Float) {
            when (choice.shown) {
                Panel.WHEEL -> ClickWheelWithKeys(host, sens, Modifier.size(dp(wheel)))
                Panel.PLAYLIST -> PlaylistPanel(controller, nav, Modifier.fillMaxSize())
                null -> {}
            }
        }
        when {
            choice.shown == null -> moving()
            !landscape -> Column(Modifier.fillMaxSize()) {
                val split = panelSplit(w, h - strip, false, lcd, fill, portraitWheel, minWheel, pad)
                val screenMod = split.screen?.let { Modifier.height(dp(it)) } ?: Modifier.weight(1f)
                Box(screenMod.fillMaxWidth()) { moving() }
                Strip(Modifier.fillMaxWidth().height(dp(strip)))
                val slotMod = if (split.screen != null) Modifier.weight(1f) else Modifier.height(dp(split.slot))
                Box(slotMod.fillMaxWidth(), contentAlignment = Alignment.Center) { PanelContent(split.wheel) }
            }
            else -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Start) {
                // The smallest slot is the wheel's: only a theme narrower than the rest leaves more.
                val split = panelSplit(w, h, true, lcd, fill, sideWheel, sideWheel, pad)
                val wheel = min(split.wheel, h - strip)
                val screenMod = split.screen?.let { Modifier.width(dp(it)) } ?: Modifier.weight(1f)
                val slotMod = if (split.screen != null) Modifier.weight(1f) else Modifier.width(dp(split.slot))
                val panel = @Composable {
                    Column(slotMod.fillMaxHeight()) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { PanelContent(wheel) }
                        Strip(Modifier.fillMaxWidth().height(dp(strip)))
                    }
                }
                if (side == 1) panel()
                Box(screenMod.fillMaxHeight()) { moving() }
                if (side == 0) panel()
            }
        }
    }
}

/** The strip's height. */
private val STRIP = 32.dp
/** The smallest wheel a theme can make room for: below it the corner keys are under 48 dp. */
private val MIN_WHEEL = 290.dp

/** One dot per panel ([dots], else empty space): tap a dot or swipe the strip to switch. */
@Composable
private fun PanelStrip(panels: List<Panel>, shown: Panel?, dots: Boolean, pick: (Panel) -> Unit, modifier: Modifier) {
    if (!dots) { Box(modifier); return }
    val at = panels.indexOf(shown).coerceAtLeast(0)
    val latestAt by rememberUpdatedState(at)
    val threshold = with(LocalDensity.current) { 40.dp.toPx() }
    Row(modifier.pointerInput(panels) {
        var dx = 0f
        detectHorizontalDragGestures(onDragStart = { dx = 0f }, onDragEnd = {
            val to = latestAt + if (dx < -threshold) 1 else if (dx > threshold) -1 else 0
            panels.getOrNull(to)?.let(pick)
        }) { ch, d -> ch.consume(); dx += d }
    }, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        panels.forEachIndexed { i, p ->
            val name = tr(if (p == Panel.WHEEL) R.string.settings_click_wheel else R.string.settings_panel_playlist)
            Box(Modifier.width(48.dp).fillMaxHeight()
                .semantics { contentDescription = name; selected = i == at; role = Role.Tab }
                .clickable(role = Role.Tab) { pick(p) }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(if (i == at) 10.dp else 8.dp).background(if (i == at) Cabbie.Gold else Cabbie.Dim, CircleShape))
            }
        }
    }
}
