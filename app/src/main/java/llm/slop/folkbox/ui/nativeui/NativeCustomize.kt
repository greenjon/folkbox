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

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab as MaterialTab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import llm.slop.folkbox.FolkboxSettings
import llm.slop.folkbox.OrderList
import llm.slop.folkbox.R
import llm.slop.folkbox.SettingsStore
import llm.slop.folkbox.tr
import llm.slop.folkbox.ui.rememberHaptics
import llm.slop.folkbox.ui.rememberSay

/** One thing that can be shown, hidden or moved: its name in the setting, and what it's called. */
class Part(val name: String, @StringRes val label: Int)

/** The lists the Customize page arranges, each kept in its own setting [cfg] (OrderList). */
enum class Customize(val cfg: String, @StringRes val title: Int, val parts: List<Part>) {
    NowPlaying(FolkboxSettings.NP_BUTTONS, R.string.native_section_now_playing, listOf(
        Part("queue", R.string.native_queue), Part("sound", R.string.native_sound), Part("sleep", R.string.native_sleep),
        Part("lyrics", R.string.native_lyrics), Part("rate", R.string.native_rate_mode), Part("bookmark", R.string.native_bookmark))),
    Home(FolkboxSettings.HOME_SECTIONS, R.string.native_tab_home, listOf(
        Part("continue", R.string.native_continue), Part("recently played", R.string.native_recently_played),
        Part("recently added", R.string.native_recently_added), Part("pinned", R.string.native_pinned),
        Part("plugins", R.string.native_plugins_row))),
    Library(FolkboxSettings.LIBRARY_LISTS, R.string.native_tab_library, Chip.entries.map { Part(it.cfg, it.label) });

    fun items(store: SettingsStore): List<OrderList.Item> =
        OrderList.parse(store.catalog.byCfg[cfg]?.let { store.text(it) }.orEmpty(), parts.map { it.name })

    /** The names shown, in order. */
    fun shown(store: SettingsStore): List<String> = items(store).filter { it.shown }.map { it.name }

    fun set(store: SettingsStore, items: List<OrderList.Item>) {
        store.catalog.byCfg[cfg]?.let { store.setText(it, OrderList.format(items)) }
    }

    fun label(name: String): String = parts.firstOrNull { it.name == name }?.let { tr(it.label) }.orEmpty()

    /** Whether [name] may be hidden: the Library keeps one list of its own (Playlists only opens a Classic screen). */
    fun canHide(items: List<OrderList.Item>, name: String): Boolean =
        this != Library || items.any { it.shown && it.name != name && it.name != Chip.Playlists.cfg }

    companion object {
        fun of(cfg: String?): Customize? = entries.firstOrNull { it.cfg == cfg }
    }
}

private val HANDLE = 56.dp

/** The Customize page: a tab for each list, its rows with a handle to move them and a switch to show or hide. */
@Composable
fun CustomizeScreen(nnav: NativeNav, at: Customize) {
    val ctx = LocalContext.current
    val store = remember { SettingsStore.get(ctx) }
    val rev = rememberSettingsRevision(store)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            NTopBar(tr(R.string.native_customize), onBack = { nnav.customize = null }) {
                TextButton(onClick = { store.catalog.byCfg[at.cfg]?.let { store.reset(it) } }) { Text(tr(R.string.native_reset_setting)) }
            }
            TabRow(at.ordinal) {
                for (c in Customize.entries) MaterialTab(c == at, onClick = { nnav.customize = c },
                    text = { Text(tr(c.title), textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis) })
            }
            if (at == Customize.NowPlaying) Text(tr(R.string.native_customize_buttons_about), Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            key(at) { OrderEditor(at, remember(rev) { at.items(store) }) { at.set(store, it) } }
        }
    }
}

@Composable
private fun OrderEditor(at: Customize, items: List<OrderList.Item>, set: (List<OrderList.Item>) -> Unit) {
    val list = rememberLazyListState()
    val reorder = rememberReorder(list, items)
    val say = rememberSay()
    // Not a local function: references to one count as equal, and the handles would keep the first list.
    val move = { from: Int, to: Int -> set(items.toMutableList().apply { add(to, removeAt(from)) }) }
    Box(Modifier.fillMaxSize().clipToBounds(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(Modifier.widthIn(max = 640.dp).fillMaxSize().reorderHandles(reorder, HANDLE, move), state = list) {
            items(items.size, key = { items[it].name }) { i ->
                val item = items[i]
                val shift by animateIntAsState(reorder.shift(i), if (reorder.from != null) spring() else snap(), label = "reorder")
                val actions = buildList {
                    if (i > 0) add(CustomAccessibilityAction(say.moveUp) { move(i, i - 1); true })
                    if (i < items.size - 1) add(CustomAccessibilityAction(say.moveDown) { move(i, i + 1); true })
                }
                OrderRow(at.label(item.name), item.shown, !item.shown || at.canHide(items, item.name),
                    Modifier.offset { IntOffset(0, shift) }.graphicsLayer { alpha = if (reorder.from == i) 0f else 1f }
                        .semantics { customActions = actions }) { on ->
                    set(items.map { if (it.name == item.name) it.copy(shown = on) else it })
                }
            }
        }
        reorder.from?.let { items.getOrNull(it) }?.let { held ->
            OrderRow(at.label(held.name), held.shown, true, Modifier.widthIn(max = 640.dp).offset { IntOffset(0, reorder.top.roundToInt()) }
                .shadow(6.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest).clearAndSetSemantics {}) {}
        }
    }
}

@Composable
private fun OrderRow(label: String, on: Boolean, enabled: Boolean, modifier: Modifier, onChange: (Boolean) -> Unit) {
    Row(modifier.fillMaxWidth().toggleable(on, enabled = enabled, role = Role.Switch, onValueChange = onChange)
        .heightIn(min = 56.dp).padding(end = 24.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(HANDLE), contentAlignment = Alignment.Center) { Icon(NIcons.Drag, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
            color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
        Switch(on, null, enabled = enabled)
    }
}

/** Holding something whose own component only knows taps (a chip): [action] instead of the tap. */
@Composable
fun Modifier.onHold(action: () -> Unit): Modifier {
    val act by rememberUpdatedState(action)
    val haptics = rememberHaptics()
    return pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            // Let go, or taken by a scroll, before the time is up.
            if (withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation(PointerEventPass.Initial); true } != null)
                return@awaitEachGesture
            haptics.press()
            act()
            do {
                val e = awaitPointerEvent(PointerEventPass.Initial)
                e.changes.forEach { it.consume() }
            } while (e.changes.any { it.pressed })
        }
    }
}
