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

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import llm.slop.folkbox.ui.initial
import llm.slop.folkbox.ui.rememberHaptics

/** How far down a list is (0 to 1), and how many of its [items] fit the screen. */
data class ScrollSpan(val progress: Float, val items: Int, val shown: Float) {
    /** The item at the top of the screen when the list is [progress] of the way down. */
    fun itemAt(progress: Float): Int = (progress * (items - shown)).roundToInt().coerceIn(0, (items - 1).coerceAtLeast(0))
}

/**
 * The span of a list of [items], [perLine] on each line of [linePx], scrolled to [offset] pixels
 * into [firstLine]. Null when it's too short for a fast scroller.
 */
fun scrollSpan(items: Int, perLine: Int, linePx: Float, firstLine: Int, offset: Int, viewport: Int): ScrollSpan? {
    if (linePx <= 0 || viewport <= 0 || perLine <= 0) return null
    val lines = (items + perLine - 1) / perLine
    val height = lines * linePx
    if (height < viewport * MIN_SCREENS) return null
    return ScrollSpan(((firstLine * linePx + offset) / (height - viewport)).coerceIn(0f, 1f), items, viewport / linePx * perLine)
}

/** The fast scroller's letter for a name's sort [key]: "#" for the digits and signs that sort first. */
fun scrollLetter(key: String): String = if (key.firstOrNull()?.isLetter() == true) initial(key)!! else "#"

private const val MIN_SCREENS = 4
private val THUMB = 56.dp

private fun LazyListState.span(): ScrollSpan? {
    val rows = layoutInfo.visibleItemsInfo
    if (rows.isEmpty()) return null
    return scrollSpan(layoutInfo.totalItemsCount, 1, rows.sumOf { it.size }.toFloat() / rows.size, firstVisibleItemIndex, firstVisibleItemScrollOffset,
        layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset)
}

private fun LazyGridState.span(): ScrollSpan? {
    val cells = layoutInfo.visibleItemsInfo
    if (cells.isEmpty()) return null
    val perLine = cells.maxOf { it.column } + 1
    val linePx = cells.maxOf { it.size.height } + layoutInfo.mainAxisItemSpacing.toFloat()
    return scrollSpan(layoutInfo.totalItemsCount, perLine, linePx, firstVisibleItemIndex / perLine, firstVisibleItemScrollOffset,
        layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset)
}

/** A fast scroller over [list]; [letter] gives the big letter for the item at an index. */
@Composable
fun BoxScope.FastScroller(list: LazyListState, letter: (Int) -> String) =
    FastScroller({ list.span() }, { list.isScrollInProgress }, letter) { list.scrollToItem(it) }

@Composable
fun BoxScope.FastScroller(grid: LazyGridState, letter: (Int) -> String) =
    FastScroller({ grid.span() }, { grid.isScrollInProgress }, letter) { grid.scrollToItem(it) }

/**
 * A handle at the end edge of a long list. It shows while the list scrolls and a moment after, so
 * it isn't in the way of the rows' menu buttons; dragging it shows the letter it has reached.
 * TalkBack scrolls the list itself.
 */
@Composable
private fun BoxScope.FastScroller(read: () -> ScrollSpan?, scrolling: () -> Boolean, letter: (Int) -> String, scrollTo: suspend (Int) -> Unit) {
    val spanNow = remember { derivedStateOf(read) }
    val span = spanNow.value ?: return
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    var height by remember { mutableIntStateOf(0) }
    var held by remember { mutableStateOf<Float?>(null) }
    var recent by remember { mutableStateOf(false) }
    val moving by remember { derivedStateOf { held != null || scrolling() } }
    LaunchedEffect(moving) { if (moving) recent = true else { delay(1500); recent = false } }
    val shown by animateFloatAsState(if (recent) 1f else 0f, label = "fast scroller")
    val go by rememberUpdatedState(scrollTo)
    val room = (height - with(density) { THUMB.toPx() }).coerceAtLeast(1f)
    val roomNow by rememberUpdatedState(room)
    val top = ((held ?: span.progress) * room).roundToInt()
    val at = held?.let { letter(span.itemAt(it)) }
    LaunchedEffect(at) { if (at != null) haptics.tick() }

    Box(Modifier.align(Alignment.TopEnd).fillMaxHeight().onSizeChanged { height = it.height }) {
        if (shown > 0f) Box(
            Modifier.offset { IntOffset(0, top) }.size(40.dp, THUMB).alpha(shown).systemGestureExclusion().clearAndSetSemantics {}
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        var p = spanNow.value?.progress ?: return@awaitEachGesture
                        held = p
                        while (true) {
                            val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) { ch.consume(); break }
                            val dy = ch.positionChangeIgnoreConsumed().y
                            ch.consume()
                            if (dy == 0f) continue
                            p = (p + dy / roomNow).coerceIn(0f, 1f)
                            held = p
                            spanNow.value?.itemAt(p)?.let { i -> scope.launch { go(i) } }
                        }
                        held = null
                    }
                },
            contentAlignment = Alignment.CenterEnd,
        ) {
            Box(Modifier.padding(end = 4.dp).size(if (held != null) 10.dp else 6.dp, 44.dp)
                .background(if (held != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, RoundedCornerShape(5.dp)))
        }
    }
    if (at != null) Box(
        Modifier.align(Alignment.TopEnd).offset { IntOffset(-56.dp.roundToPx(), (top - 12.dp.roundToPx()).coerceAtMost(height - 72.dp.roundToPx()).coerceAtLeast(0)) }
            .size(72.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(24.dp)).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) { Text(at, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onPrimaryContainer) }
}
