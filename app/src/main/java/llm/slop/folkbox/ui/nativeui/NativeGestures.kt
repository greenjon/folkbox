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

import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import llm.slop.folkbox.R
import llm.slop.folkbox.tr
import llm.slop.folkbox.ui.Haptics
import llm.slop.folkbox.ui.Queue
import llm.slop.folkbox.ui.rememberHaptics

/** The directions a drag can go; it keeps the one it started in until it's let go. */
enum class DragWay { SIDE, UP, DOWN }

/** Which way a drag that has just passed the touch slop goes, or null if that way isn't [allowed]. */
fun dragWay(dx: Float, dy: Float, allowed: Set<DragWay>): DragWay? = when {
    abs(dx) > abs(dy) -> DragWay.SIDE
    dy < 0 -> DragWay.UP
    else -> DragWay.DOWN
}.takeIf { it in allowed }

/**
 * Whether a drag let go of now does its thing: far enough, or thrown. [moved] and [speed] are
 * positive the way it's meant to go, so a drag thrown back is called off.
 */
fun dragDone(moved: Float, speed: Float, distance: Float, fling: Float): Boolean = when {
    speed <= -fling -> false
    speed >= fling -> moved > 0
    else -> moved >= distance
}

/** The Album Cover Size a pinch by [zoom] gives, one size at a time. */
fun pinchStep(size: Int, zoom: Float, sizes: Int): Int = when {
    zoom >= 1.25f -> size + 1
    zoom <= 0.8f -> size - 1
    else -> size
}.coerceIn(0, sizes - 1)

/** Where to take an added song out of the queue again: the copy nearest [at], or null if none was added beyond [before]. */
fun addedIndex(ids: List<String>, id: String, at: Int, before: Int): Int? {
    val copies = ids.indices.filter { ids[it] == id }
    return if (copies.size <= before) null else copies.minBy { abs(it - at) }
}

/**
 * How fast a drag is going: its average over the last moment. Compose's VelocityTracker fits a
 * curve, which can point backwards when few reports came in (Now Playing's slow first frame), and
 * a drag that seems thrown back is called off.
 */
class DragSpeed {
    private class At(val ms: Long, val x: Float, val y: Float)
    private val places = ArrayDeque<At>()

    fun add(ms: Long, x: Float, y: Float) {
        places += At(ms, x, y)
        while (places.first().ms < ms - RECENT_MS) places.removeFirst()
    }

    /** Pixels per second across and down; 0 for a finger that had stopped. */
    fun now(): Pair<Float, Float> {
        val a = places.firstOrNull() ?: return 0f to 0f
        val b = places.last()
        if (b.ms <= a.ms) return 0f to 0f
        val seconds = (b.ms - a.ms) / 1000f
        return (b.x - a.x) / seconds to (b.y - a.y) / seconds
    }

    private companion object { const val RECENT_MS = 100L }
}

private val DISTANCE = 64.dp
/** A throw, per second. */
private val FLING = 600.dp

/**
 * Drags in the [allowed] directions. The direction is decided once, at the touch slop; a drag in
 * another direction is left to whatever scrolls. Distances are from there, and speeds per second.
 */
@Composable
fun Modifier.drags(allowed: Set<DragWay>, onMove: (DragWay, Offset) -> Unit, onEnd: (DragWay, Offset, Offset) -> Unit, onCancel: (DragWay) -> Unit): Modifier {
    val ways by rememberUpdatedState(allowed)
    val move by rememberUpdatedState(onMove)
    val end by rememberUpdatedState(onEnd)
    val cancel by rememberUpdatedState(onCancel)
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            // Added up from the changes, not read as positions: what's dragged moves under the finger.
            var total = Offset.Zero
            var start = Offset.Zero
            var way: DragWay? = null
            val speed = DragSpeed().apply { add(down.uptimeMillis, 0f, 0f) }
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                val held = way
                if (change == null || change.isConsumed) { held?.let(cancel); break }
                total += change.positionChangeIgnoreConsumed()
                speed.add(change.uptimeMillis, total.x, total.y)
                if (change.changedToUpIgnoreConsumed()) {
                    if (held != null) {
                        change.consume()
                        end(held, total - start, speed.now().let { (x, y) -> Offset(x, y) })
                    }
                    break
                }
                if (held == null) {
                    if (total.getDistance() <= viewConfiguration.touchSlop) continue
                    way = dragWay(total.x, total.y, ways) ?: break
                    // From the slop, not from here: a fast drag's first report is already far past it.
                    start = total * (viewConfiguration.touchSlop / total.getDistance())
                }
                change.consume()
                way?.let { move(it, total - start) }
            }
        }
    }
}

/**
 * Now Playing as a layer that slides over the tabs: 0 is out of sight, 1 is open. A finger or an
 * animation moves it; [NativeNav.nowPlaying] says where it's going. With Android's animations off
 * it's there at once (Compose's animations follow that setting).
 */
@Stable
class NowPlayingSlide(private val nnav: NativeNav, private val scope: CoroutineScope) {
    private val at = Animatable(if (nnav.nowPlaying) 1f else 0f, 0.0005f).apply { updateBounds(0f, 1f) }
    /** The layer's height in pixels. */
    var height = 1f
    val position: Float get() = at.value
    val visible: Boolean by derivedStateOf { at.value > 0f }
    private var from = 0f

    /** The finger is [dy] pixels below where it took hold, with the layer open or closed then. */
    fun drag(dy: Float) {
        from = if (nnav.nowPlaying) 1f else 0f
        val to = (from - dy / height).coerceIn(0f, 1f)
        scope.launch { at.snapTo(to) }
    }

    /** Let go: opens or closes if [done], and otherwise goes back. [speed] is downwards. */
    fun release(done: Boolean, speed: Float = 0f) {
        val open = nnav.nowPlaying != done
        scope.launch { at.animateTo(if (open) 1f else 0f, SPEC, -speed / height) }
        nnav.nowPlaying = open
    }

    suspend fun follow() { at.animateTo(if (nnav.nowPlaying) 1f else 0f, SPEC) }

    private companion object { val SPEC = spring(dampingRatio = 1f, stiffness = 500f, visibilityThreshold = 0.0005f) }
}

@Composable
fun rememberNowPlayingSlide(nnav: NativeNav): NowPlayingSlide {
    val scope = rememberCoroutineScope()
    val slide = remember(nnav) { NowPlayingSlide(nnav, scope) }
    LaunchedEffect(nnav.nowPlaying) { slide.follow() }
    return slide
}

/**
 * A swipe sideways that changes track, on Now Playing's cover and on the mini-player: what's shown
 * follows the finger, leaves, and the next track comes in from the other side. When the skip
 * doesn't change the track (the queue's end, Skip Length, the start of this track) it comes back.
 */
@Stable
class SkipSwipe(private val scope: CoroutineScope, private val haptics: Haptics, private val distance: Float, private val fling: Float) {
    internal val offset = Animatable(0f)
    internal var width = 1f
    /** The track shown, and what's shown of it (its cover comes a moment later). */
    internal var track: () -> Any? = { null }
    internal var shown: () -> Any? = { null }
    internal var skip: (forward: Boolean) -> Unit = {}
    private var job: Job? = null

    fun drag(dx: Float) { job?.cancel(); job = scope.launch { offset.snapTo(dx) } }
    fun back() { job?.cancel(); job = scope.launch { offset.animateTo(0f) } }

    fun release(dx: Float, speed: Float) {
        val side = sign(dx)
        if (!dragDone(abs(dx), speed * side, distance, fling)) return back()
        haptics.press()
        val was = track()
        val had = shown()
        skip(dx < 0)
        job?.cancel()
        job = scope.launch {
            offset.animateTo(side * width, tween(140))
            if (withTimeoutOrNull(600) { snapshotFlow { track() }.first { it != was } } != null) {
                withTimeoutOrNull(400) { snapshotFlow { shown() }.first { it !== had } }
                offset.snapTo(-side * width)
            }
            offset.animateTo(0f, spring(stiffness = 500f))
        }
    }
}

@Composable
fun rememberSkipSwipe(controller: MediaController?, track: Any?, shown: Any?): SkipSwipe {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    val swipe = remember(density, haptics) { with(density) { SkipSwipe(scope, haptics, DISTANCE.toPx(), FLING.toPx()) } }
    val c by rememberUpdatedState(controller)
    val t = rememberUpdatedState(track)
    val s = rememberUpdatedState(shown)
    swipe.track = { t.value }
    swipe.shown = { s.value }
    swipe.skip = { forward -> c?.let { NativeSkip.go(ctx, it, forward, swipe = true) } }
    return swipe
}

/** Moves with a [SkipSwipe], fading out as it leaves. */
fun Modifier.skipping(swipe: SkipSwipe): Modifier = graphicsLayer {
    swipe.width = size.width.coerceAtLeast(1f)
    translationX = swipe.offset.value
    val out = (abs(swipe.offset.value) / swipe.width).coerceIn(0f, 1f)
    alpha = 1f - out * out
}

/** Whether a drag of [moved] pixels at [speed] is enough to open or close Now Playing or open the queue. */
@Composable
fun rememberDragDone(): (moved: Float, speed: Float) -> Boolean {
    val density = LocalDensity.current
    return remember(density) { with(density) { val d = DISTANCE.toPx(); val f = FLING.toPx(); { m, s -> dragDone(m, s, d, f) } } }
}

/** What a [SwipeRow] does one way: the [icon] and colours behind the row. [leaves]: the row goes away with it. */
class SwipeAction(val icon: ImageVector, val ground: Color, val tint: Color, val leaves: Boolean = false, val run: () -> Unit)

/**
 * A list row that can be swiped to the [right] or [left]. A way with no action only gives a
 * little and comes back; the drag is still taken, so it doesn't end as a tap. [ground] is the
 * row's own colour, drawn under it while it moves.
 */
@Composable
fun SwipeRow(right: SwipeAction?, left: SwipeAction?, ground: Color, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val offset = remember { Animatable(0f) }
    var width by remember { mutableStateOf(1f) }
    val side by remember { derivedStateOf { sign(offset.value) } }
    // Far enough that letting go does it.
    val armed by remember { derivedStateOf { abs(offset.value) >= width * SWIPE_PART } }
    val action = if (side > 0) right else if (side < 0) left else null
    fun actionFor(dx: Float) = if (dx > 0) right else left
    fun reach(dx: Float) = if (actionFor(dx) != null) dx else dx * 0.12f
    Box(modifier.onSizeChanged { width = it.width.coerceAtLeast(1).toFloat() }.drags(
        setOf(DragWay.SIDE),
        onMove = { _, d ->
            val to = reach(d.x)
            if (actionFor(d.x) != null && abs(to) >= width * SWIPE_PART && !armed) haptics.tick()
            scope.launch { offset.snapTo(to) }
        },
        onEnd = { _, d, _ ->
            val a = actionFor(d.x)
            if (a != null && abs(d.x) >= width * SWIPE_PART) {
                haptics.press()
                a.run()
                scope.launch {
                    // A removed row is gone before this ends; one that stays comes back.
                    if (a.leaves) { offset.animateTo(sign(d.x) * width, tween(120)); delay(500) }
                    offset.animateTo(0f)
                }
            } else scope.launch { offset.animateTo(0f) }
        },
        onCancel = { scope.launch { offset.animateTo(0f) } },
    )) {
        if (action != null) Box(Modifier.matchParentSize().background(action.ground),
            contentAlignment = if (side > 0) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight) {
            Icon(action.icon, null, Modifier.padding(horizontal = 24.dp).graphicsLayer {
                val s = if (armed) 1.25f else 1f; scaleX = s; scaleY = s; alpha = if (armed) 1f else 0.6f
            }, tint = action.tint)
        }
        Box(Modifier.graphicsLayer { translationX = offset.value }.then(if (side != 0f) Modifier.background(ground) else Modifier)) { content() }
    }
}

/** How much of its width a row is swiped before it does something. */
private const val SWIPE_PART = 0.3f

/** Song rows' Play Next and Add to Queue: by swiping if [swipe] (Swipe Songs to Queue), and always for TalkBack. */
class SongSwipes(val swipe: Boolean, val add: (MediaItem, next: Boolean) -> Unit)

val LocalSongSwipes = compositionLocalOf { SongSwipes(false) { _, _ -> } }

/** Something just done that can be taken back, for a few seconds. */
class UndoLine(val text: String, val undo: () -> Unit)

/** Adds [item] after the playing track ([next]) or at the end of the queue, and offers Undo. */
fun queueSong(c: MediaController, nnav: NativeNav, item: MediaItem, next: Boolean) {
    // With nothing in the queue, adding plays (Queue); taking that back would stop the music.
    val empty = c.mediaItemCount == 0
    fun ids() = (0 until c.mediaItemCount).map { c.getMediaItemAt(it).mediaId }
    val before = ids().count { it == item.mediaId }
    val at = if (next) c.currentMediaItemIndex + 1 else c.mediaItemCount
    if (next) Queue.insertNext(c, listOf(item)) else Queue.insertLast(c, listOf(item))
    if (empty) return
    val title = item.mediaMetadata.title?.toString() ?: item.mediaId.substringAfterLast('/').substringBeforeLast('.')
    nnav.undo = UndoLine(tr(R.string.native_added) + " · " + title) {
        // Playing by now: leave it, since removing it would skip.
        addedIndex(ids(), item.mediaId, at, before)?.takeIf { it != c.currentMediaItemIndex }?.let { c.removeMediaItem(it) }
    }
}

/** The bar that offers to take [line] back; [onDone] when it's been used or its time is up. */
@Composable
fun UndoBar(line: UndoLine, modifier: Modifier = Modifier, onDone: () -> Unit) {
    // Longer when Android's "time to take action" asks for it.
    val a11y = LocalAccessibilityManager.current
    LaunchedEffect(line) {
        delay(a11y?.calculateRecommendedTimeoutMillis(5000, containsText = true, containsControls = true) ?: 5000)
        onDone()
    }
    Snackbar(
        modifier.padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite },
        action = {
            TextButton(onClick = { line.undo(); onDone() },
                colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.inversePrimary)) {
                Text(tr(R.string.native_undo))
            }
        },
    ) { Text(line.text, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

/** Two fingers on a grid step its size ([size] of [sizes]) up or down. One finger still scrolls. */
@Composable
fun Modifier.pinchSize(size: Int, sizes: Int, onSize: (Int) -> Unit): Modifier {
    val now by rememberUpdatedState(size)
    val set by rememberUpdatedState(onSize)
    return pointerInput(sizes) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var zoom = 1f
            var pinching = false
            do {
                val e = awaitPointerEvent(PointerEventPass.Initial)
                if (e.changes.count { it.pressed } >= 2) {
                    pinching = true
                    zoom *= e.calculateZoom()
                    val to = pinchStep(now, zoom, sizes)
                    if (to != now) { zoom = 1f; set(to) }
                }
                // To the last finger up, so a pinch doesn't end as a tap or a scroll.
                if (pinching) e.changes.forEach { it.consume() }
            } while (e.changes.any { it.pressed })
        }
    }
}
