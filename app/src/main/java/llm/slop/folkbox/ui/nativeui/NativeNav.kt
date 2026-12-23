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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.media3.common.MediaItem
import llm.slop.folkbox.ui.Screen

/** The Native interface's tabs. */
enum class Tab { Home, Library, Files, Search }

/** A page inside a tab, above its root. */
sealed interface NPage {
    /** An album: its tracks from the database, by album artist and album name. */
    data class Album(val artist: String, val album: String) : NPage
    /** An artist's albums and songs. */
    data class Artist(val name: String) : NPage
    /** Tracks with one value of a tag (a genre, a composer, a year), or one of the fixed lists. */
    data class Tracks(val kind: TrackList, val value: String = "") : NPage
    /** A smart playlist's tracks (SmartPlaylists), by name. */
    data class Smart(val name: String) : NPage
    /** The smart playlist editor; [name] null makes a new one. */
    data class SmartEdit(val name: String?) : NPage
}

enum class TrackList { Genre, Composer, Year, TopRated, Unrated, MostPlayed, RecentlyPlayed, RecentlyAdded }

/** A track the track menu is about: a queue line ([queueIndex]) or a track in a list. [fromNowPlaying]: with the buttons hidden there. */
data class TrackRef(val item: MediaItem, val queueIndex: Int? = null, val fromNowPlaying: Boolean = false)

/** A Classic screen shown inside Native (an editor or a plugin Native has no screen of its own for). */
data class ClassicRequest(val screen: Screen, val setup: () -> Unit = {})

/**
 * Where the Native interface is: the tab, a page stack per tab, and the layers drawn over
 * them (Now Playing, its queue, Settings, a Classic screen, the track menu). Back closes the
 * top layer, then pops the tab's stack, then goes to the start tab; it returns false when there's
 * nothing left, so the app goes to the background.
 */
class NativeNav {
    var tab by mutableStateOf(Tab.Home)
    /** Where the app starts, and where Back ends up before leaving it (the setting Start Tab). */
    var startTab = Tab.Home
    private val stacks: Map<Tab, SnapshotStateList<NPage>> = Tab.entries.associateWith { mutableStateListOf() }
    var nowPlaying by mutableStateOf(false)
    var queue by mutableStateOf(false)
    /** Settings is open, at this group's id ("" for the list of groups). */
    var settings by mutableStateOf<String?>(null)
    /** Text to search Settings for when it opens (Search's "Search settings for …"). */
    var settingsQuery by mutableStateOf("")
    private var classicState by mutableStateOf<ClassicRequest?>(null)
    /** A Classic screen drawn over Native. Opening one closes the sheets, which would cover it. */
    var classic: ClassicRequest?
        get() = classicState
        set(v) { if (v != null) { queue = false; trackMenu = null; groupMenu = null }; classicState = v }
    var trackMenu by mutableStateOf<TrackRef?>(null)
    /** The menu for an album, artist, folder, genre, composer or smart playlist. */
    var groupMenu by mutableStateOf<GroupRef?>(null)
    /** Online Info, over everything but the track menu (it opens from there). */
    var info by mutableStateOf<llm.slop.folkbox.ui.InfoRequest?>(null)
    /** The Customize page, open at one of its lists. */
    var customize by mutableStateOf<Customize?>(null)
    /** Now Playing shows lyrics in the cover's place; its sleep sheet is open. Both end with the screen. */
    var lyrics by mutableStateOf(false)
    var sleepSheet by mutableStateOf(false)
    /** The Library tab's list (Albums, Artists, ...), by its chip's name; "" for the first one shown. */
    var libraryChip by mutableStateOf("")
    /** What the Search tab is searching for, kept while you look at a result. */
    var searchQuery by mutableStateOf("")
    /** The field the Search tab searches (its chips), kept for the session. */
    var searchField by mutableStateOf(SearchField.Any)
    /** How a one-field search's songs are sorted, kept for the session. */
    var searchSort by mutableStateOf(SearchSort.Found)
    var searchDescending by mutableStateOf(false)
    /** Something just done that can be taken back, shown over the open tab for a few seconds. */
    var undo by mutableStateOf<UndoLine?>(null)
    /** A yes/no question over everything: its text and what Yes does. */
    var confirm by mutableStateOf<Pair<String, () -> Unit>?>(null)

    fun stack(t: Tab = tab): List<NPage> = stacks.getValue(t)
    val page: NPage? get() = stacks.getValue(tab).lastOrNull()

    /** A key for tab [t]'s own screen and for each page on it, bottom to top: what its scroll place is kept under. */
    fun placeKeys(t: Tab): List<String> = listOf(t.name) + stack(t).mapIndexed { i, p -> "${t.name}/$i/$p" }

    fun select(t: Tab) {
        // Tapping the tab you're on goes back to its top.
        if (t == tab) stacks.getValue(t).clear()
        tab = t
    }

    fun push(p: NPage) {
        info = null
        stacks.getValue(tab).add(p)
        nowPlaying = false
        queue = false
    }

    /** Open [p] in tab [t] (from Now Playing's "Go to album", say). */
    fun open(t: Tab, p: NPage) {
        info = null
        tab = t
        // Already there: closing the layers over it is enough.
        if (stack(t).lastOrNull() != p) stacks.getValue(t).add(p)
        nowPlaying = false
        queue = false
        trackMenu = null
        groupMenu = null
    }

    fun openNowPlaying() { nowPlaying = true }

    fun openSettings(group: String = "", query: String = "") {
        settingsQuery = query
        settings = group
    }

    val canBack: Boolean
        get() = confirm != null || trackMenu != null || groupMenu != null || info != null || classic != null || customize != null || queue || nowPlaying || settings != null ||
            stacks.getValue(tab).isNotEmpty() || tab != startTab

    fun back(): Boolean {
        when {
            confirm != null -> confirm = null
            trackMenu != null -> trackMenu = null
            groupMenu != null -> groupMenu = null
            info != null -> info = null
            classic != null -> classic = null
            customize != null -> customize = null
            queue -> queue = false
            // Settings opens over Now Playing (its Sound button), so it closes first.
            settings != null -> settings = null
            nowPlaying -> nowPlaying = false
            stacks.getValue(tab).isNotEmpty() -> stacks.getValue(tab).removeAt(stacks.getValue(tab).lastIndex)
            tab != startTab -> tab = startTab
            else -> return false
        }
        return true
    }
}
