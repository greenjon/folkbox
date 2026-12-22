/*
 * Folkbox - https://github.com/greenjon/folkbox
 * Copyright (C) 2026 greenjon and the Folkbox contributors
 *
 * Derived from Rockbox (https://www.rockbox.org/):
 *   apps/misc.c - Copyright (C) 2002 by Daniel Stenberg
 *   firmware/powermgmt.c - Copyright (C) 2002 by Heikki Hannikainen, Uwe Freese
 *   apps/settings.c - Copyright (C) 2002 by Stuart Martin
 * and the other Rockbox contributors (third_party/rockbox/docs/CREDITS).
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
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/**
 * Rockbox's sleep timer and idle poweroff (firmware/powermgmt.c,
 * apps/misc.c). On a phone, "power off" means what Rockbox's clean shutdown
 * does to playback: stop it (fading if Fade on Stop/Pause says so), save the
 * resume point, and end the playback service. See docs/DIFFERENCES.md.
 *
 * One per process; the playback service attaches the player to it.
 */
object PowerMgmt {
    interface Target {
        /** Playing, not paused (Rockbox AUDIO_STATUS_PLAY without PAUSE). */
        val isPlaying: Boolean
        /** Sleep timer ran out on the charger: just pause. */
        fun sleepPause()
        /** Power off: stop playback, save, end the service. */
        fun powerOff()
    }

    private val handler = Handler(Looper.getMainLooper())
    private var target: Target? = null
    private var context: Context? = null
    private var sleepEndMs = 0L
    private var lastEventMs = SystemClock.elapsedRealtime()
    /** Minutes the timer was last set to (Rockbox sleeptimer_duration), for "Key Press Restarts Sleep Timer". */
    private var lastSleepMinutes = 0
    /** "Boot" happened in this process (the service comes and goes, the process is Rockbox's boot). */
    private var booted = false

    private fun setting(cfg: String) = context?.let { SettingsStore.get(it).int(cfg) } ?: 0

    /** Called when the playback service starts (Rockbox boot). */
    fun attach(ctx: Context, t: Target) {
        context = ctx.applicationContext
        target = t
        lastEventMs = SystemClock.elapsedRealtime()
        // "Start Sleep Timer on Boot" (settings.c settings_apply).
        if (!booted) {
            booted = true
            if (setting("sleeptimer on startup") != 0) setSleepTimer(setting("sleeptimer duration"))
        }
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, TICK_MS)
    }

    fun detach(t: Target) {
        if (target === t) {
            target = null
            handler.removeCallbacks(tick)
        }
    }

    /** Rockbox set_sleeptimer_duration(): 0 cancels. Either way Stop After This Track is off. */
    fun setSleepTimer(minutes: Int) {
        if (minutes > 0) lastSleepMinutes = minutes
        sleepEndMs = if (minutes > 0) SystemClock.elapsedRealtime() + minutes * 60_000L else 0L
        setFade(0)
        setStopAfterTrack(false)
    }

    /** Debug builds: a timer in seconds, for tests. */
    fun setSleepTimerSecondsForTest(seconds: Int) {
        sleepEndMs = SystemClock.elapsedRealtime() + seconds * 1000L
        setFade(0)
    }

    // ---- Folkbox: Stop After This Track and the sleep timer's fade-out (Rockbox has neither) ----

    /** Pause when the track playing now ends (SlopPlayer does it, as Single Mode would). */
    @Volatile var stopAfterTrack = false
        private set
    /** SlopPlayer: Stop After This Track changed, so the following track is queued again (or not). */
    var onStopAfterTrackChange: (() -> Unit)? = null

    /** Turning it on cancels the sleep timer: one way of stopping at a time. */
    fun setStopAfterTrack(on: Boolean) {
        if (on) { sleepEndMs = 0L; setFade(0) }
        if (stopAfterTrack == on) return
        stopAfterTrack = on
        onStopAfterTrackChange?.invoke()
    }

    /** The playlist paused where Stop After This Track asked (or ended): it's done. */
    fun stoppedAfterTrack() {
        stopAfterTrack = false
    }

    private var fadeCb = 0
    private fun setFade(cb: Int) {
        if (cb == fadeCb) return
        fadeCb = cb
        Engine.setSleepFade(cb)
    }

    /**
     * Folkbox Sleep Timer Fade-Out: over the timer's last [FADE_SECONDS] seconds the volume falls
     * evenly in dB, from 0 to [FADE_FLOOR_CB], before the timer stops playback as Rockbox's does.
     */
    private fun fadeTick(now: Long) {
        val secs = FADE_SECONDS.getOrElse(setting(FolkboxSettings.SLEEP_FADE)) { 0 }
        if (sleepEndMs == 0L || secs == 0) { setFade(0); return }
        val left = sleepEndMs - now
        val span = secs * 1000L
        setFade(if (left >= span) 0 else (FADE_FLOOR_CB * (span - left.coerceAtLeast(0)) / span).toInt())
    }

    /** Seconds left, 0 when no timer runs (Rockbox get_sleep_timer()). */
    val sleepTimerSeconds: Int
        get() = if (sleepEndMs == 0L) 0
        else ((sleepEndMs - SystemClock.elapsedRealtime()) / 1000).toInt().coerceAtLeast(0)

    /** Rockbox sys_poweroff() from a "shutdown" shortcut. */
    fun powerOffNow() { target?.powerOff() }

    /** Rockbox toggle_sleeptimer(): cancel a running timer, else start the default one. */
    fun toggleSleepTimer() {
        setSleepTimer(if (sleepTimerSeconds > 0) 0 else setting("sleeptimer duration"))
    }

    /** Rockbox reset_poweroff_timer(): any key press (here: any user action). */
    fun userActivity() {
        lastEventMs = SystemClock.elapsedRealtime()
        if (sleepEndMs != 0L && setting("keypress restarts sleeptimer") != 0) {
            setSleepTimer(lastSleepMinutes.takeIf { it > 0 } ?: setting("sleeptimer duration"))
        }
    }

    private fun charging(): Boolean =
        context?.getSystemService(BatteryManager::class.java)?.isCharging == true

    /** Rockbox handle_auto_poweroff() + handle_sleep_timer(), once a second. */
    private val tick = object : Runnable {
        override fun run() {
            val t = target ?: return
            val now = SystemClock.elapsedRealtime()
            val charging = charging()
            runtimeTick(now, charging)
            if (t.isPlaying || charging) lastEventMs = now
            val timeoutMs = setting("idle poweroff") * 60_000L
            if (timeoutMs > 0 && !t.isPlaying && now - lastEventMs > timeoutMs) {
                t.powerOff()
                lastEventMs = now // once; the service may stay up while the app's screen is open
                handler.postDelayed(this, TICK_MS)
                return
            }
            fadeTick(now)
            if (sleepEndMs != 0L && now >= sleepEndMs) {
                sleepEndMs = 0L
                if (charging) t.sleepPause() else t.powerOff()
                // The fade stays down through the stop's own fade, then lifts for whatever plays next.
                handler.postDelayed({ if (sleepEndMs == 0L) setFade(0) }, FADE_LIFT_MS)
            }
            // A fade in progress gets small steps, so it doesn't sound like a staircase.
            val fading = fadeCb != 0 && sleepEndMs != 0L
            handler.postDelayed(this, if (fading) FADE_TICK_MS else TICK_MS)
        }
    }

    private const val TICK_MS = 1000L
    private const val FADE_TICK_MS = 100L
    private const val FADE_LIFT_MS = 1500L
    /** Sleep Timer Fade-Out's choices, in seconds (FolkboxSettings.SLEEP_FADE). */
    val FADE_SECONDS = listOf(0, 10, 30, 60)
    /** Where the fade ends, in centibels: quiet enough that the stop after it isn't heard. */
    private const val FADE_FLOOR_CB = -600

    // ---- Running Time (Rockbox misc.c SYS_CHARGER_DISCONNECTED -> reset_runtime(); topruntime as in settings.c) ----

    private var lastRuntimeMs = 0L
    private var wasCharging: Boolean? = null
    private fun status() = context?.getSharedPreferences("global_status", Context.MODE_PRIVATE)

    /** Seconds Folkbox has run since the charger was last unplugged, and the most ever. */
    val runtime: Long get() = status()?.getLong("runtime", 0L) ?: 0L
    val topRuntime: Long get() = status()?.getLong("topruntime", 0L) ?: 0L

    private fun runtimeTick(now: Long, charging: Boolean) {
        val prefs = status() ?: return
        // Rockbox resets the running time when the charger is disconnected.
        if (wasCharging == true && !charging) {
            prefs.edit().putLong("runtime", 0L).apply()
            lastRuntimeMs = now
        }
        wasCharging = charging
        if (lastRuntimeMs == 0L) { lastRuntimeMs = now; return }
        val secs = (now - lastRuntimeMs) / 1000
        if (secs < 10) return
        lastRuntimeMs += secs * 1000
        val rt = prefs.getLong("runtime", 0L) + secs
        prefs.edit().putLong("runtime", rt).putLong("topruntime", maxOf(rt, prefs.getLong("topruntime", 0L))).apply()
    }

    /** "Clear Time?" on the Running Time screen. */
    fun clearRuntime(top: Boolean) {
        status()?.edit()?.putLong(if (top) "topruntime" else "runtime", 0L)?.apply()
    }
}
