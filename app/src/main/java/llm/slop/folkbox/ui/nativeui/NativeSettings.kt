/*
 * Folkbox - https://github.com/greenjon/folkbox
 * Copyright (C) 2026 greenjon and the Folkbox contributors
 *
 * Derived from Rockbox (https://www.rockbox.org/):
 *   apps/menus/settings_menu.c - Copyright (C) 2007 Jonathan Gordon
 * and the other Rockbox contributors (third_party/rockbox/docs/CREDITS).
 *
 * This program is free software; you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by the Free
 * Software Foundation; either version 2 of the License, or (at your option)
 * any later version.
 *
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package llm.slop.folkbox.ui.nativeui

import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import llm.slop.folkbox.FolkboxSettings
import llm.slop.folkbox.PowerMgmt
import llm.slop.folkbox.R
import llm.slop.folkbox.RbCatalog
import llm.slop.folkbox.RbMenuItem
import llm.slop.folkbox.RbSetting
import llm.slop.folkbox.SettingsStore
import llm.slop.folkbox.Shortcuts
import llm.slop.folkbox.tr
import llm.slop.folkbox.ui.MusicTree
import llm.slop.folkbox.ui.Screen
import llm.slop.folkbox.ui.SettingsView
import llm.slop.folkbox.ui.ShortcutView
import llm.slop.folkbox.ui.Splash
import llm.slop.folkbox.ui.ThemeColours
import llm.slop.folkbox.ui.WpsContext
import llm.slop.folkbox.ui.db.TagDb
import llm.slop.folkbox.ui.nativeui.NativeSettingsMap.Action
import llm.slop.folkbox.ui.nativeui.NativeSettingsMap.Group
import llm.slop.folkbox.ui.nativeui.NativeSettingsMap.Header
import llm.slop.folkbox.ui.nativeui.NativeSettingsMap.Lang
import llm.slop.folkbox.ui.nativeui.NativeSettingsMap.Res
import llm.slop.folkbox.ui.nativeui.NativeSettingsMap.Row as MapRow

/** Rockbox's menu items and paths, looked up for [NativeSettingsMap]'s rows. */
class SettingsIndex(private val cat: RbCatalog) {
    /** Menu items that aren't settings, by [NativeSettingsMap.Action.key]. */
    val items = HashMap<String, RbMenuItem>()
    /** Where each setting (by .cfg name) and action (by key) is in Rockbox's menus: "General Settings › File View". */
    val paths = HashMap<String, String>()

    init {
        val textIds = listOf("LANG_TAGCACHE_EXPORT", "LANG_TAGCACHE_IMPORT", "LANG_TOUCHSCREEN_CALIBRATE",
            "LANG_TOUCHSCREEN_RESET_CALIBRATION", "LANG_HOTKEY_FILE_BROWSER")
        fun walk(m: RbMenuItem, path: List<String>) {
            for (c in m.items) {
                if (c.isMenu) { walk(c, path + c.text); continue }
                val where = path.joinToString(" › ")
                if (c.isSetting) { cat.settings.getOrNull(c.setting)?.cfg?.let { paths[it] = where + " › " + c.text } ; continue }
                val key = NativeSettingsMap.keyOf(c.function, c.param, c.textFn) { textIds.firstOrNull { cat.str(it) == c.text } }
                    ?: continue
                items[key] = c
                paths[key] = where.ifEmpty { c.text }
            }
        }
        walk(cat.menu, emptyList())
    }

    fun header(h: Header): String = when (h) {
        is Lang -> cat.str(h.id)
        is Res -> tr(h.id)
    }
}

/** One search hit: a row and where it is. */
private class Hit(val group: Group, val row: MapRow, val title: String, val where: String, val old: String)

/**
 * Settings in the Native interface: groups, each one page with headings; two panes when the
 * window is wide. Values, titles and the .cfg file are Rockbox's ([SettingsStore]); Rockbox's
 * editors (EQ, colours, themes...) open as Classic screens.
 */
@Composable
fun NativeSettingsScreen(nnav: NativeNav, pickRoot: () -> Unit) {
    val ctx = LocalContext.current
    val store = remember { SettingsStore.get(ctx) }
    val rev = rememberSettingsRevision(store)
    val cat = store.catalog
    val index = remember(cat) { SettingsIndex(cat) }
    var query by remember { mutableStateOf(nnav.settingsQuery) }
    var focus by remember { mutableStateOf<MapRow?>(null) }
    val groupId = nnav.settings ?: ""
    var confirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var picking by remember { mutableStateOf<RbSetting?>(null) }
    var saveMode by remember { mutableIntStateOf(SettingsStore.SAVE_ALL) }

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ok = runCatching { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(store.toCfg(saveMode).toByteArray()) } }.isSuccess
        Splash.show(ctx, if (ok) cat.str("LANG_SETTINGS_SAVED") else tr(R.string.settings_cant_save))
    }
    val backups = llm.slop.folkbox.ui.rememberBackupActions()
    val loader = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching { ctx.contentResolver.openInputStream(uri)!!.bufferedReader().readText() }.getOrNull()
        if (text == null) Splash.show(ctx, tr(R.string.settings_cant_read))
        // AutoEq's ParametricEQ.txt loads as the preset it describes (ParametricEq.kt).
        else { store.loadCfg(llm.slop.folkbox.ParametricEq.toCfg(text) ?: text); Splash.show(ctx, cat.str("LANG_SETTINGS_LOADED")) }
    }

    fun classic(item: RbMenuItem) { nnav.classic = ClassicRequest(Screen.Settings) { SettingsView.run = item } }

    fun runAction(key: String, item: RbMenuItem) {
        val tree = MusicTree.root(ctx)
        when (key) {
            "eq_reset_defaults" -> { store.resetEq(); Splash.show(ctx, item.text) }
            "reset_color" -> { ThemeColours.reset(store); Splash.show(ctx, item.text) }
            "reset_settings" -> confirm = cat.str("LANG_ARE_YOU_SURE") to { store.resetAll() }
            llm.slop.folkbox.ui.BackupActions.BACKUP -> backups.backup()
            llm.slop.folkbox.ui.BackupActions.RESTORE -> confirm = llm.slop.folkbox.ui.BackupActions.confirmText() to { backups.restore() }
            "toggle_sleeptimer" -> PowerMgmt.toggleSleepTimer()
            "reset_wps_items" -> { WpsContext.reset(store); Splash.show(ctx, item.text) }
            "clear_start_directory" -> { cat.byCfg["start directory"]?.let { store.setText(it, "/") }; Splash.show(ctx, cat.str("LANG_RESET_DONE_CLEAR")) }
            "dirs_to_scan" -> pickRoot()
            "tagcache_update_with_splash", "tagcache_rebuild_with_splash" ->
                if (tree == null) pickRoot()
                else {
                    val full = key == "tagcache_rebuild_with_splash"
                    val go = { TagDb.scan(ctx, tree, full = full); Splash.show(ctx, cat.str("LANG_TAGCACHE_FORCE_UPDATE_SPLASH")) }
                    if (full) confirm = tr(R.string.browse_initialize_warning) + " " + cat.str("LANG_ARE_YOU_SURE") to go else go()
                }
            "text:LANG_TAGCACHE_EXPORT" -> if (tree == null) pickRoot() else {
                Splash.show(ctx, cat.str("LANG_CREATING"))
                llm.slop.folkbox.AppScope.launch {
                    val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { TagDb.exportChangelog(ctx) }
                    if (!ok) Splash.show(ctx, cat.str("LANG_FAILED"))
                }
            }
            "text:LANG_TAGCACHE_IMPORT" -> if (tree == null) pickRoot() else llm.slop.folkbox.AppScope.launch {
                val text = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val f = llm.slop.folkbox.FileOps.children(ctx, tree, MusicTree.rootId(tree)).firstOrNull { it.name == TagDb.CHANGELOG }
                    f?.let { runCatching { ctx.contentResolver.openInputStream(MusicTree.docUri(tree, it.id))!!.bufferedReader().use { r -> r.readText() } }.getOrNull() }
                }
                if (text == null) Splash.show(ctx, cat.str("LANG_FAILED")) else TagDb.importChangelog(ctx, text)
            }
            "eq_save_preset" -> { saveMode = SettingsStore.SAVE_EQ; saver.launch("eq.cfg") }
            "write_settings_file:?1" -> { saveMode = SettingsStore.SAVE_ALL; saver.launch("config.cfg") }
            "write_settings_file:?2" -> { saveMode = SettingsStore.SAVE_THEME; saver.launch("theme.cfg") }
            "write_settings_file:?3" -> { saveMode = SettingsStore.SAVE_SOUND; saver.launch("sound.cfg") }
            "browse_folder:config", "browse_folder:eqs" -> loader.launch(arrayOf("*/*"))
            else -> classic(item)
        }
    }

    fun openSetting(s: RbSetting) {
        when (s.cfg) {
            // "Custom" asks which folders (Rockbox autoresume_nexttrack_callback()): Classic's screen does that.
            "autoresume next track" -> nnav.classic = ClassicRequest(Screen.Settings) { ShortcutView.setting = s.cfg }
            else -> picking = s
        }
    }

    fun setValue(s: RbSetting, v: Int) {
        store.set(s, v)
        // Rockbox sleeptimer_duration_cb(): a running timer restarts with the new length.
        if (s.cfg == "sleeptimer duration" && PowerMgmt.sleepTimerSeconds > 0) PowerMgmt.setSleepTimer(v)
    }

    val hits = remember(query, rev, cat) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) emptyList() else NativeSettingsMap.GROUPS.flatMap { g ->
            g.sections.flatMap { sec ->
                sec.rows.mapNotNull { r ->
                    val title = rowTitle(r, cat, store, index) ?: return@mapNotNull null
                    if (!rowShown(r, cat, store, index)) return@mapNotNull null
                    val key = (r as? NativeSettingsMap.Setting)?.cfg ?: (r as? Action)?.key ?: ""
                    val path = index.paths[key].orEmpty()
                    val value = (r as? NativeSettingsMap.Setting)?.let { cat.byCfg[it.cfg] }?.takeIf { !it.isText }?.let { it.label(store.int(it)) }.orEmpty()
                    if ((title + " " + path + " " + value + " " + index.header(sec.header)).lowercase().contains(q))
                        Hit(g, r, title, tr(g.title) + " › " + index.header(sec.header), if (path.isEmpty()) "" else tr(R.string.native_rockbox_path, path))
                    else null
                }
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        val wide = maxWidth >= 600.dp
        val shownGroup = NativeSettingsMap.GROUPS.firstOrNull { it.id == groupId } ?: if (wide) NativeSettingsMap.GROUPS.first() else null
        BackHandler(enabled = query.isNotEmpty() || (!wide && shownGroup != null)) {
            if (query.isNotEmpty()) query = "" else nnav.settings = ""
        }
        Column(Modifier.fillMaxSize()) {
            val atGroup = !wide && shownGroup != null && query.isEmpty()
            TopAppBar(
                title = { Text(if (atGroup) tr(shownGroup!!.title) else tr(R.string.native_settings), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = { if (atGroup) nnav.settings = "" else nnav.settings = null }) {
                        Icon(NIcons.Back, tr(R.string.native_back))
                    }
                },
                actions = { if (wide) SearchField(query, { query = it }, Modifier.width(360.dp).padding(end = 8.dp)) },
                windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
            if (!wide && !atGroup) SearchField(query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp))
            val sideInsets = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            if (query.isNotEmpty()) {
                SearchResults(hits) { h -> focus = h.row; query = ""; nnav.settings = h.group.id }
            } else if (wide) {
                Row(Modifier.fillMaxSize().then(sideInsets)) {
                    LazyColumn(Modifier.width(280.dp).fillMaxHeight(), contentPadding = PaddingValues(start = 12.dp, end = 4.dp, bottom = 12.dp)) {
                        items(NativeSettingsMap.GROUPS) { g ->
                            val sel = g.id == shownGroup?.id
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                                .background(if (sel) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                                .selectable(sel, role = Role.Tab) { nnav.settings = g.id }
                                .padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(groupIcon(g.id), null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(14.dp))
                                Text(tr(g.title), style = MaterialTheme.typography.labelLarge,
                                    color = if (sel) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                    Surface(Modifier.weight(1f).fillMaxHeight().padding(end = 12.dp), shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        GroupPage(shownGroup!!, cat, store, index, rev, focus, { focus = null }, ::openSetting, ::setValue, ::runAction, nnav, showTitle = true)
                    }
                }
            } else if (shownGroup != null) {
                Box(sideInsets) { GroupPage(shownGroup, cat, store, index, rev, focus, { focus = null }, ::openSetting, ::setValue, ::runAction, nnav, showTitle = false) }
            } else {
                LazyColumn(Modifier.fillMaxSize().then(sideInsets), contentPadding = PaddingValues(bottom = 16.dp)) {
                    items(NativeSettingsMap.GROUPS) { g ->
                        ListItem(
                            headlineContent = { Text(tr(g.title)) },
                            supportingContent = { Text(tr(g.summary)) },
                            leadingContent = {
                                Box(Modifier.size(40.dp).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.secondaryContainer),
                                    contentAlignment = Alignment.Center) {
                                    Icon(groupIcon(g.id), null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                }
                            },
                            modifier = Modifier.combinedClickable(onClick = { nnav.settings = g.id }),
                        )
                    }
                }
            }
        }
    }

    picking?.let { s ->
        ChoiceDialog(s.title, s.labels, store.int(s), onDismiss = { picking = null }) { v -> setValue(s, v); picking = null }
    }
    confirm?.let { (text, action) ->
        AlertDialog(onDismissRequest = { confirm = null },
            text = { Text(text) },
            confirmButton = { TextButton({ action(); confirm = null }) { Text(cat.str("LANG_SET_BOOL_YES")) } },
            dismissButton = { TextButton({ confirm = null }) { Text(cat.str("LANG_SET_BOOL_NO")) } })
    }
}

fun groupIcon(id: String) = when (id) {
    "sound" -> NIcons.Speaker
    "playback" -> NIcons.PlayCircle
    "queue" -> NIcons.Queue
    "library" -> NIcons.Folder
    "look" -> NIcons.Palette
    "sleep" -> NIcons.Moon
    "voice" -> NIcons.Mic
    "system" -> NIcons.Backup
    else -> NIcons.Wheel
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit, modifier: Modifier) {
    TextField(query, onChange, modifier.heightIn(min = 52.dp), singleLine = true,
        placeholder = { Text(tr(R.string.native_search_settings)) },
        leadingIcon = { Icon(NIcons.Search, null) },
        trailingIcon = { if (query.isNotEmpty()) IconButton({ onChange("") }) { Icon(NIcons.Close, tr(R.string.native_close)) } },
        shape = RoundedCornerShape(28.dp),
        colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh, unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh))
}

@Composable
private fun SearchResults(hits: List<Hit>, onPick: (Hit) -> Unit) {
    LazyColumn(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars), contentPadding = PaddingValues(bottom = 16.dp)) {
        if (hits.isEmpty()) item { Text(tr(R.string.native_no_setting_matches), Modifier.padding(24.dp), style = MaterialTheme.typography.bodyLarge) }
        items(hits) { h ->
            ListItem(
                headlineContent = { Text(h.title) },
                supportingContent = {
                    Column {
                        Text(h.where)
                        if (h.old.isNotEmpty()) Text(h.old, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                trailingContent = { Icon(NIcons.Chevron, null) },
                modifier = Modifier.combinedClickable(onClick = { onPick(h) }),
            )
        }
    }
}

/** A row's title, or null when the row can't be shown (its setting or menu item isn't there). */
private fun rowTitle(r: MapRow, cat: RbCatalog, store: SettingsStore, index: SettingsIndex): String? = when (r) {
    is NativeSettingsMap.Setting -> cat.byCfg[r.cfg]?.title
    is Action -> {
        val item = index.items[r.key]
        when {
            item == null -> null
            r.key.startsWith("ctx:") -> WpsContext.label(store, r.key.removePrefix("ctx:").toInt())
            r.key == "toggle_sleeptimer" -> sleepLabel(cat, store)
            else -> item.text
        }
    }
    is NativeSettingsMap.Screen -> index.header(r.title)
}

private fun rowShown(r: MapRow, cat: RbCatalog, store: SettingsStore, index: SettingsIndex): Boolean = when (r) {
    is NativeSettingsMap.Setting -> cat.byCfg[r.cfg]?.let { store.isLive(it) } == true
    is Action -> index.items[r.key] != null
    is NativeSettingsMap.Screen -> true
}

/** Rockbox string_sleeptimer(): "Start Sleep Timer (0:30)" / "Cancel Sleep Timer (0:12)". */
private fun sleepLabel(cat: RbCatalog, store: SettingsStore): String {
    val sec = PowerMgmt.sleepTimerSeconds
    val minutes = if (sec > 0) (sec + 10) / 60 else store.int("sleeptimer duration")
    val time = if (minutes > 0) "%d:%02d".format(minutes / 60, minutes % 60) else cat.str("LANG_OFF")
    return "%s (%s)".format(cat.str(if (sec > 0) "LANG_SLEEP_TIMER_CANCEL_CURRENT" else "LANG_SLEEP_TIMER_START_CURRENT"), time)
}

/** Many numeric values: a slider; a few named ones: a dialog. */
private fun RbSetting.slider() = kind in setOf("int", "sound") && labels.size > 8

@Composable
private fun GroupPage(
    g: Group, cat: RbCatalog, store: SettingsStore, index: SettingsIndex, rev: Int,
    focus: MapRow?, focused: () -> Unit,
    openSetting: (RbSetting) -> Unit, setValue: (RbSetting, Int) -> Unit, runAction: (String, RbMenuItem) -> Unit,
    nnav: NativeNav, showTitle: Boolean,
) {
    val ctx = LocalContext.current
    // Ticks once a second while open, for the sleep timer's label.
    var clock by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(1000); clock++ } }
    val entries = remember(g, rev, clock) {
        buildList {
            for (sec in g.sections) {
                val rows = sec.rows.filter { rowShown(it, cat, store, index) }
                if (rows.isEmpty()) continue
                add(sec.header to null)
                rows.forEach { add(sec.header to it) }
            }
        }
    }
    val state = rememberLazyListState()
    LaunchedEffect(focus, g) {
        val i = entries.indexOfFirst { it.second == focus }
        if (focus != null && i >= 0) { state.scrollToItem((i - 1).coerceAtLeast(0) + if (showTitle) 1 else 0); focused() }
    }
    LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = PaddingValues(bottom = 24.dp)) {
        if (showTitle) item {
            Text(tr(g.title), Modifier.padding(start = 24.dp, top = 20.dp, bottom = 4.dp), style = MaterialTheme.typography.headlineSmall)
        }
        if (g.id == "classic") item {
            Text(tr(R.string.native_classic_only), Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        itemsIndexed(entries) { _, (header, r) ->
            if (r == null) {
                Text(index.header(header), Modifier.padding(start = 24.dp, top = 20.dp, bottom = 6.dp),
                    style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                return@itemsIndexed
            }
            val enabled = r.dep?.let { d -> store.int(d) != 0 } ?: true
            val title = rowTitle(r, cat, store, index) ?: return@itemsIndexed
            val indent = if (r.dep != null) 16.dp else 0.dp
            when (r) {
                is NativeSettingsMap.Setting -> {
                    val s = cat.byCfg[r.cfg] ?: return@itemsIndexed
                    val list = Customize.of(s.cfg)
                    if (list != null) ListItem(
                        headlineContent = { Text(title) },
                        supportingContent = { Text(list.shown(store).joinToString(", ") { list.label(it) }, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                        trailingContent = { Icon(NIcons.Chevron, null, Modifier.size(20.dp)) },
                        modifier = Modifier.combinedClickable { nnav.customize = list },
                        colors = rowColors(true),
                    ) else SettingRow(s, title, store, enabled, indent, rev, openSetting, setValue, ctx)
                }
                is Action -> {
                    val item = index.items[r.key] ?: return@itemsIndexed
                    val danger = r.key == "reset_settings"
                    ListItem(
                        headlineContent = { Text(title, color = if (danger) MaterialTheme.colorScheme.error else Color.Unspecified) },
                        trailingContent = { Icon(NIcons.Chevron, null, Modifier.size(20.dp)) },
                        modifier = Modifier.padding(start = indent).combinedClickable(enabled = enabled) { runAction(r.key, item) },
                        colors = rowColors(enabled),
                    )
                }
                is NativeSettingsMap.Screen -> ListItem(
                    headlineContent = { Text(title) },
                    trailingContent = { Icon(NIcons.Chevron, null, Modifier.size(20.dp)) },
                    modifier = Modifier.combinedClickable { nnav.classic = ClassicRequest(r.screen) },
                    colors = rowColors(true),
                )
            }
        }
    }
}

@Composable
private fun rowColors(enabled: Boolean) = ListItemDefaults.colors(
    containerColor = Color.Transparent,
    headlineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f),
    supportingColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.38f),
)

@Composable
private fun SettingRow(
    s: RbSetting, title: String, store: SettingsStore, enabled: Boolean, indent: androidx.compose.ui.unit.Dp, rev: Int,
    openSetting: (RbSetting) -> Unit, setValue: (RbSetting, Int) -> Unit, ctx: android.content.Context,
) {
    var menu by remember { mutableStateOf(false) }
    val value = remember(rev, s) { store.int(s) }
    val extra = when (s.cfg) {
        FolkboxSettings.INTERFACE -> tr(R.string.native_interface_about)
        FolkboxSettings.ONLINE_INFO -> tr(R.string.online_setting_about)
        else -> null
    }
    Box {
        val long = buzzing { menu = true }
        when {
            s.kind == "bool" -> ListItem(
                headlineContent = { Text(title) },
                supportingContent = extra?.let { { Text(it) } },
                trailingContent = { Switch(value != 0, null, enabled = enabled) },
                modifier = Modifier.padding(start = indent)
                    .combinedClickable(enabled = enabled, role = Role.Switch, onLongClick = long) { setValue(s, if (value != 0) 0 else 1) },
                colors = rowColors(enabled),
            )
            s.slider() -> {
                val idx = s.labels.indexOfFirst { it.first == value }.coerceAtLeast(0)
                var drag by remember(rev, s) { mutableFloatStateOf(idx.toFloat()) }
                val shown = s.labels.getOrNull(drag.toInt())?.second?.trim() ?: ""
                Column(Modifier.padding(start = indent).fillMaxWidth()
                    .combinedClickable(enabled = enabled, onClick = { openSetting(s) }, onLongClick = long)
                    .padding(start = 16.dp, end = 24.dp, top = 8.dp, bottom = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f))
                        Text(shown, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Slider(drag, { drag = it }, enabled = enabled, valueRange = 0f..(s.labels.size - 1).toFloat(),
                        onValueChangeFinished = { s.labels.getOrNull(drag.toInt())?.let { setValue(s, it.first) } })
                }
            }
            else -> ListItem(
                headlineContent = { Text(title) },
                supportingContent = {
                    Column {
                        Text(s.label(value).trim())
                        extra?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                },
                modifier = Modifier.padding(start = indent).combinedClickable(enabled = enabled, onLongClick = long) { openSetting(s) },
                colors = rowColors(enabled),
            )
        }
        DropdownMenu(menu, { menu = false }) {
            if (s.cfg != "volume") DropdownMenuItem(text = { Text(tr(R.string.native_reset_setting)) }, onClick = { store.reset(s); menu = false })
            if (s.quickscreenable) DropdownMenuItem(text = { Text(tr(R.string.native_pin_setting)) }, onClick = {
                Shortcuts(ctx).add(Shortcuts.Shortcut(Shortcuts.Type.SETTING, data = s.cfg ?: ""))
                Splash.show(ctx, tr(R.string.native_pinned_done))
                menu = false
            })
        }
    }
}

/** A list of values to pick one from (Rockbox's option screen as a Material dialog). */
@Composable
fun ChoiceDialog(title: String, labels: List<Pair<Int, String>>, current: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            val start = labels.indexOfFirst { it.first == current }.coerceAtLeast(0)
            LazyColumn(Modifier.heightIn(max = 420.dp), state = rememberLazyListState((start - 3).coerceAtLeast(0))) {
                items(labels) { (v, label) ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .selectable(v == current, role = Role.RadioButton) { onPick(v) }
                        .padding(vertical = 12.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(v == current, null)
                        Spacer(Modifier.width(16.dp))
                        Text(label.trim(), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(tr(R.string.native_cancel)) } },
    )
}
