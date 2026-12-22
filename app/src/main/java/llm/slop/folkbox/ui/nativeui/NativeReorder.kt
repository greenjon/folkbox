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

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import llm.slop.folkbox.ui.rememberHaptics

/** Where one row is in the list's window: its index, top and height in pixels. */
data class RowSpan(val index: Int, val top: Int, val height: Int)

/** The row a dragged row's middle [y] is over; past either end of [rows] (in list order), the nearest one. Null with no rows. */
fun reorderTarget(rows: List<RowSpan>, y: Float): Int? {
    if (rows.isEmpty()) return null
    return (rows.lastOrNull { it.top <= y } ?: rows.first()).index
}

/** How far a row at [index] moves aside while the row [from] ([height] tall) is held over [to]. */
fun reorderShift(index: Int, from: Int, to: Int, height: Int): Int = when (index) {
    in (from + 1)..to -> -height
    in to until from -> height
    else -> 0
}

/**
 * Reordering a list by its rows' handles. The list itself watches the touch, not the row: a row
 * scrolled out of sight while it's held would take its gesture with it.
 */
class ReorderState(val list: LazyListState) {
    /** The row being held, or null. */
    var from by mutableStateOf<Int?>(null)
        internal set
    /** Where it would land now. */
    var to by mutableIntStateOf(0)
        internal set
    /** The held row's top in the list's window, following the finger. */
    var top by mutableFloatStateOf(0f)
        internal set
    var height by mutableIntStateOf(0)
        internal set

    internal fun rows() = list.layoutInfo.visibleItemsInfo.map { RowSpan(it.index, it.offset, it.size) }
    internal fun retarget() { reorderTarget(rows(), top + height / 2f)?.let { to = it } }
    fun shift(index: Int): Int = from?.let { reorderShift(index, it, to, height) } ?: 0
    fun cancel() { from = null }
}

/** [revision] changes when the list's contents do: a row held then is let go of, since its index may be another's. */
@Composable
fun rememberReorder(list: LazyListState, revision: Any?): ReorderState {
    val state = remember(list) { ReorderState(list) }
    LaunchedEffect(revision) { state.cancel() }
    val edge = with(LocalDensity.current) { 56.dp.toPx() }
    val haptics = rememberHaptics()
    LaunchedEffect(state.from, state.to) { state.from?.let { if (state.to != it) haptics.tick() } }
    // Held near the top or bottom, the list scrolls under the row, faster nearer the edge.
    LaunchedEffect(state.from != null) {
        while (state.from != null) {
            withFrameNanos { }
            val end = list.layoutInfo.viewportEndOffset
            val into = when {
                state.top < edge -> state.top - edge
                state.top + state.height > end - edge -> state.top + state.height - (end - edge)
                else -> 0f
            }
            if (into != 0f) { list.scrollBy((into / edge).coerceIn(-1f, 1f) * edge / 5); state.retarget() }
        }
    }
    return state
}

/** On the list: a press in the [handle]-wide strip at the start of a row holds that row at once. */
@Composable
fun Modifier.reorderHandles(state: ReorderState, handle: Dp, onMove: (from: Int, to: Int) -> Unit): Modifier {
    val move by rememberUpdatedState(onMove)
    val haptics = rememberHaptics()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    return pointerInput(state, handle, rtl) {
        awaitEachGesture {
            // Before the rows and the sheet see it: neither may take it for a tap, a swipe or a scroll.
            val down = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.pressed && !it.previousPressed }
                ?: return@awaitEachGesture
            val x = if (rtl) size.width - down.position.x else down.position.x
            val row = state.rows().firstOrNull { down.position.y >= it.top && down.position.y < it.top + it.height }
            if (x > handle.toPx() || row == null) return@awaitEachGesture
            down.consume()
            val grab = down.position.y - row.top
            state.height = row.height; state.top = row.top.toFloat(); state.to = row.index; state.from = row.index
            haptics.press()
            while (true) {
                val ch = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                if (ch == null) { state.cancel(); break }
                ch.consume()
                if (!ch.pressed) {
                    val f = state.from; val t = state.to
                    state.cancel()
                    if (f != null && f != t) move(f, t)
                    break
                }
                state.top = ch.position.y - grab
                state.retarget()
            }
        }
    }
}
