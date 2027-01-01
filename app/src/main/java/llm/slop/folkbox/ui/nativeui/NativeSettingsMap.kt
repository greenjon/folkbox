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

import llm.slop.folkbox.FolkboxSettings
import llm.slop.folkbox.R

/**
 * How the Native interface groups Rockbox's settings: groups, each one page of sections, each
 * a list of rows. Rows name settings by their .cfg name and actions by Rockbox's menu
 * function, so nothing is defined twice: values, titles and translations stay Rockbox's
 * (and Folkbox's). NativeSettingsMapTest checks that every setting Folkbox uses has a place.
 */
object NativeSettingsMap {
    /** A section heading: a Rockbox string by its LANG_ id, or Folkbox's own string. */
    sealed interface Header
    data class Lang(val id: String) : Header
    data class Res(val id: Int) : Header

    sealed interface Row { val dep: String? }
    /** A setting, by .cfg name. [dep]: the setting this one needs on (not 0) to mean anything. */
    data class Setting(val cfg: String, override val dep: String? = null) : Row
    /**
     * An item of Rockbox's Settings menu that isn't a setting (an editor or an action), by [key]:
     * its function, ":" and its parameter if it has one (`browse_folder:eqs`); `ctx:N` for the
     * While Playing Screen's items; `text:LANG_…` for the few with no function.
     */
    data class Action(val key: String, override val dep: String? = null) : Row
    /** A Classic screen of its own (Plugins, say), with a Folkbox title. */
    data class Screen(val screen: llm.slop.folkbox.ui.Screen, val title: Header, override val dep: String? = null) : Row

    data class Section(val header: Header, val rows: List<Row>)
    data class Group(val id: String, val title: Int, val summary: Int, val sections: List<Section>)

    private fun s(vararg cfg: String, dep: String? = null) = cfg.map { Setting(it, dep) }
    private fun a(vararg key: String, dep: String? = null) = key.map { Action(it, dep) }

    val GROUPS: List<Group> = listOf(
        Group("sound", R.string.native_group_sound, R.string.native_group_sound_about, listOf(
            Section(Res(R.string.native_section_basics), s("volume", "bass", "treble", "balance", "channels", "stereo_width")),
            Section(Lang("LANG_EQUALIZER"), s("eq enabled") +
                a("eq_menu_graphical", dep = "eq enabled") + s("eq precut", dep = "eq enabled") +
                a("eq_do_simple_menu", "eq_do_advanced_menu", "browse_folder:eqs", "eq_save_preset", "eq_reset_defaults", dep = "eq enabled")),
            Section(Lang("LANG_CROSSFEED"), s("crossfeed") +
                s("crossfeed direct gain", "crossfeed cross gain", "crossfeed hf attenuation", "crossfeed hf cutoff", dep = "crossfeed")),
            Section(Lang("LANG_SURROUND"), s("surround enabled") +
                s("surround balance", "surround_fx1", "surround_fx2", "side only", "surround mix", dep = "surround enabled")),
            Section(Lang("LANG_PBE"), s("pbe") + s("pbe precut", dep = "pbe")),
            Section(Lang("LANG_COMPRESSOR"), s("compressor threshold") +
                s("compressor makeup gain", "compressor ratio", "compressor knee", "compressor attack time", "compressor release time",
                    dep = "compressor threshold")),
            Section(Res(R.string.native_section_more_sound), s("afr enabled", "timestretch enabled", "dithering enabled")),
            Section(Res(R.string.native_section_outputs), s("playback frequency", FolkboxSettings.SOUND_PER_OUTPUT)),
        )),
        Group("playback", R.string.native_group_playback, R.string.native_group_playback_about, listOf(
            Section(Res(R.string.native_section_order), s("shuffle", FolkboxSettings.SHUFFLE_BY, "repeat", "play selected", "single mode", "party mode")),
            Section(Res(R.string.native_section_between_tracks), s("crossfade") +
                s("crossfade fade in delay", "crossfade fade in duration", "crossfade fade out delay", "crossfade fade out duration",
                    "crossfade fade out mode", dep = "crossfade") + s("volume fade", "beep")),
            Section(Lang("LANG_REPLAYGAIN"), s("replaygain type", "replaygain noclip", "replaygain preamp")),
            Section(Res(R.string.native_section_skipping), s("skip length", "prevent track skip", "rewind across tracks",
                "resume rewind", "rewind duration on pause", "scan min step", "seek acceleration")),
            Section(Res(R.string.native_section_folders), s("folder navigation", "constrain next folder", "cuesheet support")),
            Section(Res(R.string.native_section_ratings), s(FolkboxSettings.MIN_STARS, FolkboxSettings.PLAY_UNRATED,
                FolkboxSettings.RATING_MODE) + s(FolkboxSettings.RATER_SKIP_RATED, FolkboxSettings.RATER_NEXT, dep = FolkboxSettings.RATING_MODE)),
            Section(Res(R.string.native_section_headset), s(FolkboxSettings.UNPLUG_MODE, FolkboxSettings.UNPLUG_AUTORESUME,
                FolkboxSettings.BT_AUTOPLAY, FolkboxSettings.HEADSET_MULTI_PRESS)),
        )),
        Group("queue", R.string.native_group_queue, R.string.native_group_queue_about, listOf(
            Section(Lang("LANG_CURRENT_PLAYLIST"), s("warn when erasing dynamic playlist", "keep current track when replacing playlist",
                "show shuffled adding options", "show queue options", "recursive directory insert")),
            Section(Lang("LANG_PLAYLISTS"), s("sort playlists", FolkboxSettings.PLAYLIST_DUPLICATES, "max files in playlist")),
            Section(Lang("LANG_PLAYLISTVIEWER_SETTINGS"), s("playlist viewer icons", "playlist viewer indices", "playlist viewer track display")),
        )),
        Group("library", R.string.native_group_library, R.string.native_group_library_about, listOf(
            Section(Lang("LANG_TAGCACHE"), s("tagcache_autoupdate") + a("dirs_to_scan", "tagcache_update_with_splash",
                "tagcache_rebuild_with_splash") + s("gather runtime data") + a("text:LANG_TAGCACHE_EXPORT", "text:LANG_TAGCACHE_IMPORT")),
            Section(Lang("LANG_FILE"), s("keep directory") + a("clear_start_directory") + s("follow playlist", "show files",
                "show filename exts", "show path in browser", "sort dirs", "sort files", "sort interpret number", "sort case")),
            Section(Res(R.string.native_section_advanced), s("max files in dir", "default codepage")),
            Section(Res(R.string.settings_online_info), s(FolkboxSettings.ONLINE_INFO)),
        )),
        Group("look", R.string.native_group_look, R.string.native_group_look_about, listOf(
            Section(Res(R.string.native_section_interface), s(FolkboxSettings.INTERFACE, FolkboxSettings.START_TAB, FolkboxSettings.GRID_SIZE)),
            Section(Res(R.string.native_customize), s(FolkboxSettings.NP_BUTTONS, FolkboxSettings.HOME_SECTIONS, FolkboxSettings.LIBRARY_LISTS)),
            Section(Res(R.string.native_section_colours), s(FolkboxSettings.COLOURS, FolkboxSettings.PURE_BLACK)),
            Section(Res(R.string.native_section_song_rows), s(FolkboxSettings.SONG_LINE, FolkboxSettings.SONG_RIGHT, FolkboxSettings.LIST_ROWS, FolkboxSettings.SWIPE_SONGS)),
            Section(Res(R.string.native_section_now_playing), s("album art", FolkboxSettings.NP_STARS, FolkboxSettings.NP_FORMAT,
                FolkboxSettings.NP_FROM, FolkboxSettings.OPEN_NOW_PLAYING, FolkboxSettings.SWIPE_TRACKS, FolkboxSettings.SWIPE_PLAYLIST,
                FolkboxSettings.DOUBLE_TAP, FolkboxSettings.LONG_PRESS)),
            Section(Res(R.string.native_section_feel), s(FolkboxSettings.HAPTICS)),
        )),
        Group("sleep", R.string.native_group_sleep, R.string.native_group_sleep_about, listOf(
            Section(Lang("LANG_SLEEP_TIMER"), a("toggle_sleeptimer") + s("sleeptimer duration", "sleeptimer on startup",
                "keypress restarts sleeptimer", FolkboxSettings.SLEEP_FADE)),
            Section(Lang("LANG_AUTORESUME"), s("autoresume enable", "autoresume next track")),
            Section(Lang("LANG_BOOKMARK_SETTINGS"), s("autocreate bookmarks", "autoupdate bookmarks", "autoload bookmarks",
                "use most-recent-bookmarks")),
            Section(Res(R.string.native_section_power), s("idle poweroff", "show shutdown message")),
        )),
        Group("voice", R.string.native_group_voice, R.string.native_group_voice_about, listOf(
            Section(Res(R.string.native_section_language), a("browse_folder:langs")),
            Section(Lang("LANG_VOICE"), s("talk menu", "talk filetype", "Announce Battery Level", "talk mixer level")),
        )),
        Group("system", R.string.native_group_system, R.string.native_group_system_about, listOf(
            Section(Lang("LANG_MANAGE_MENU"), a("write_settings_file:?1", "write_settings_file:?3", "write_settings_file:?2",
                "browse_folder:config", "reset_settings", llm.slop.folkbox.ui.BackupActions.BACKUP,
                llm.slop.folkbox.ui.BackupActions.RESTORE)),
            Section(Res(R.string.native_section_more), listOf(
                Screen(llm.slop.folkbox.ui.Screen.Plugins, Lang("LANG_PLUGINS")),
                Screen(llm.slop.folkbox.ui.Screen.Shortcuts, Lang("LANG_SHORTCUTS")),
                Screen(llm.slop.folkbox.ui.Screen.System, Lang("LANG_SYSTEM")),
            ) + s("play log")),
        )),
        Group("classic", R.string.native_group_classic, R.string.native_group_classic_about, listOf(
            Section(Res(R.string.native_section_classic_theme), a("browse_folder:themes", "browse_folder:fonts", "browse_folder:wps",
                "browse_folder:sbs") + s(FolkboxSettings.THEME_SCALING, FolkboxSettings.LANDSCAPE_THEME, FolkboxSettings.FLAT,
                FolkboxSettings.TEXT_SIZE, FolkboxSettings.BOTTOM_NAV, FolkboxSettings.ART_ACCENT) + a("main_menu_config") +
                s("start in screen")),
            Section(Lang("LANG_COLORS_MENU"), a("set_color_func:?2", "set_color_func:?3", "set_color_func:?4", "set_color_func:?5",
                "set_color_func:?1", "set_color_func", "reset_color")),
            Section(Res(R.string.native_section_lists), s("show icons", "selector type", "list separator height", "list wraparound",
                "scrollbar", "scrollbar width", "list padding", "scroll speed", "scroll delay", "scroll step", "bidir limit", "statusbar")),
            Section(Res(R.string.native_section_panels), s(FolkboxSettings.WHEEL, FolkboxSettings.PANEL_PLAYLIST,
                FolkboxSettings.WHEEL_SIDE, FolkboxSettings.WHEEL_SENSITIVITY)),
            Section(Lang("LANG_PM_MENU"), s("peak meter release", "peak meter hold", "peak meter clip hold") +
                a("peak_meter_scale", "peak_meter_min", "peak_meter_max")),
            Section(Lang("LANG_WHILE_PLAYING"), a("ctx:0", "ctx:1", "ctx:2", "ctx:3", "ctx:4", "reset_wps_items") +
                s("shortcuts instead of quickscreen", FolkboxSettings.EDGE_VOLUME)),
        )),
    )

    /**
     * Rockbox menu items Folkbox doesn't do, so neither interface shows
     * them: Time & Date, Clear Backdrop, touchscreen calibration, selective key lock,
     * the file browser hotkey and EQ Optimizer.
     */
    val NOT_AVAILABLE = setOf("time_screen", "clear_main_backdrop", "text:LANG_TOUCHSCREEN_CALIBRATE",
        "text:LANG_TOUCHSCREEN_RESET_CALIBRATION", "selectivesoftlock_set_mask", "text:LANG_HOTKEY_FILE_BROWSER", "eq_optimizer")

    /** The key of a Rockbox menu item, as [Action] names it; [langOf] gives a text's LANG_ id. */
    fun keyOf(function: String?, param: String?, textFn: String?, langOf: () -> String?): String? = when {
        textFn == "wps_context_menu_get_name" -> "ctx:" + (param?.removePrefix("?")?.toIntOrNull() ?: 0)
        function != null -> function + (param?.let { ":$it" } ?: "")
        else -> langOf()?.let { "text:$it" }
    }
}
