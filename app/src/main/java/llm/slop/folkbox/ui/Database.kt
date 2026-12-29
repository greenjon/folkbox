/*
 * Folkbox - https://github.com/greenjon/folkbox
 * Copyright (C) 2026 greenjon and the Folkbox contributors
 *
 * Derived from Rockbox (https://www.rockbox.org/):
 *   apps/tagtree.c - Copyright (C) 2005 by Miika Pekkarinen
 * and the other Rockbox contributors (third_party/rockbox/docs/CREDITS).
 *
 * This program is free software; you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by the Free
 * Software Foundation; either version 2 of the License, or (at your option)
 * any later version.
 *
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package llm.slop.folkbox.ui

import llm.slop.folkbox.tr
import llm.slop.folkbox.R
import llm.slop.folkbox.SlopText
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import llm.slop.folkbox.FileOps
import llm.slop.folkbox.ui.db.Level
import llm.slop.folkbox.ui.db.Query
import llm.slop.folkbox.ui.db.TagDb
import llm.slop.folkbox.ui.db.wholeAlbumFolder
import llm.slop.folkbox.ui.db.TagNavi
import llm.slop.folkbox.ui.db.Track

/** Where the database browser is; kept while other screens are on top. */
class DatabaseState {
    sealed interface Node {
        data class InMenu(val menu: TagNavi.Menu) : Node
        data class InLevel(val level: Level) : Node
        /** Asking for the "" values of an entry's clauses, one at a time. */
        data class Ask(val entry: TagNavi.Entry.Chain, val clauses: List<TagNavi.Clause>, val answers: Map<TagNavi.Clause, String>) : Node
    }

    var navi by mutableStateOf<TagNavi?>(null)
        private set
    val stack = mutableStateListOf<Node>()
    /** Last line picked per list, for the selector bar. */
    val cursor = HashMap<String, Int>()
    /** Scroll position per list, so going back returns to where you were. */
    val scroll = HashMap<String, Pair<Int, Int>>()

    /**
     * tagtree.c initialize_tagtree(): tagnavi_user.config if there is one,
     * else Rockbox's tagnavi.config. Rockbox's /.rockbox/ files, such as
     * tagnavi_custom.config, are looked for at the top of the music folder.
     * [reload] re-reads them (an entry of `%reload`) and goes back to the top.
     */
    private var loadedRevision = -1
    private var loadedRoot: String? = null

    suspend fun load(ctx: Context, reload: Boolean = false) {
        // Read the menus again when Folkbox wrote tagnavi_custom.config (a smart playlist)
        // or the music folder changed, since the tagnavi files are looked for in it.
        val rev = llm.slop.folkbox.ui.db.SmartPlaylists.revision
        val root = MusicTree.root(ctx)?.toString()
        if (navi != null && !reload && rev == loadedRevision && root == loadedRoot) return
        loadedRevision = rev
        loadedRoot = root
        val n = withContext(Dispatchers.IO) {
            val tree = MusicTree.root(ctx)
            fun user(name: String) = tree?.let { FileOps.readTopText(ctx, it, name) }
            fun stock() = runCatching { ctx.assets.open("rockbox/$STOCK_CONFIG").bufferedReader().use { it.readText() } }.getOrDefault("")
            TagNavi.parse(user(USER_CONFIG) ?: stock()) { path ->
                val name = path.substringAfterLast('/')
                // A file of your own can include Rockbox's, which is always there on a player.
                user(name) ?: if (name == STOCK_CONFIG) stock() else null
            }
        }
        navi = n
        stack.clear()
        cursor.clear()
        scroll.clear()
        (n.root?.let { n.menu(it) })?.let { stack += Node.InMenu(it) }
    }

    private companion object {
        const val USER_CONFIG = "tagnavi_user.config"
        const val STOCK_CONFIG = "tagnavi.config"
    }
}

private fun Track.toItem(ctx: Context): MediaItem? {
    val tree = MusicTree.root(ctx) ?: return null
    val base = MusicTree.item(tree, Doc(id, name, false), Doc(dir, dirName, true))
    return base.buildUpon().setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(title.ifEmpty { name.substringBeforeLast('.') })
            .setArtist(artist.ifEmpty { null })
            .setAlbumTitle(album.ifEmpty { null })
            .build()
    ).build()
}

/** These items, made from [tracks], marked with the folder of the album they are, if they're one whole album. */
internal fun List<MediaItem>.startingFrom(tracks: List<Track>): List<MediaItem> =
    wholeAlbumFolder(tracks, TagDb.tracks)?.let { MusicTree.fromFolder(this, Doc(it.dir, it.dirName, true)) } ?: this

/** A list's scroll state, restored from and saved to [DatabaseState.scroll] under [key]. */
@Composable
private fun rememberScroll(state: DatabaseState, key: String): LazyListState {
    val listState = remember(key) { state.scroll[key].let { LazyListState(it?.first ?: 0, it?.second ?: 0) } }
    DisposableEffect(key) {
        onDispose { state.scroll[key] = listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
    }
    return listState
}

/** Rockbox Interpret Numbers: natural order for the database's lists. */
internal fun interpretNumbers(ctx: Context) = llm.slop.folkbox.SettingsStore.get(ctx).int("sort interpret number") == 1

private enum class DbAction { Play, InsertNext, InsertLast }

@Composable
fun DatabaseScreen(controller: MediaController?, nav: Nav, state: DatabaseState, browser: BrowserState) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) {
        TagDb.load(ctx)
        state.load(ctx)
    }
    val navi = state.navi
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf<Pair<String, List<Track>>?>(null) }
    var playingNext by remember { mutableStateOf(false) }
    var dbMenu by remember { mutableStateOf(false) }

    BackHandler(enabled = menu == null && !dbMenu && state.stack.size > 1) { state.stack.removeAt(state.stack.lastIndex) }
    BackHandler(enabled = menu != null || dbMenu) { if (playingNext) playingNext = false else menu = null; dbMenu = false }

    fun act(a: DbAction, tracks: List<Track>) {
        val c = controller ?: return
        val items = tracks.mapNotNull { it.toItem(ctx) }.startingFrom(tracks)
        when (a) {
            DbAction.Play -> { Queue.play(c, items, 0); nav.toNowPlaying() }
            DbAction.InsertNext -> Queue.insertNext(c, items)
            DbAction.InsertLast -> Queue.insertLast(c, items)
        }
    }

    // Full-screen menus, as in Rockbox: the context menu (tree_onplay_menu in
    // CONTEXT_ID3DB: Playing Next, Add to Playlist, Show Track Info, Show in Files).
    menu?.let { (title, tracks) ->
        if (playingNext) {
            PlayingNextMenu(title, folderLike = tracks.size > 1, recursable = false, onBack = { playingNext = false }) { choice, _ ->
                menu = null; playingNext = false
                val made = tracks.mapNotNull { it.toItem(ctx) }
                val items = if (tracks.size > 1) made.startingFrom(tracks) else made   // a song by itself stops
                val p = llm.slop.folkbox.SlopPlayer.current
                if (p != null) p.addToPlaylist(items, choice.position, choice.queue, choice.replace)
                else controller?.let { Queue.play(it, items, 0) }
                if (choice.replace) nav.toNowPlaying()
            }
            return
        }
        val cat = llm.slop.folkbox.SettingsStore.get(ctx).catalog
        val single = tracks.singleOrNull()
        Column(Modifier.fillMaxSize()) {
            TitleBar(title, onBack = { menu = null })
            RockRow(cat.str("LANG_PLAYING_NEXT"), icon = G.Cursor) { playingNext = true }
            RockRow(cat.str("LANG_ADD_TO_PL"), icon = G.Cursor) {
                PlaylistsView.addPaths = tracks.mapNotNull { it.toItem(ctx)?.requestMetadata?.mediaUri }
                    .map { llm.slop.folkbox.PlaybackMemory.pathOf(it) }
                PlaylistsView.addTitle = title
                menu = null
                nav.push(Screen.AddToPlaylist)
            }
            if (single != null) {
                RockRow(cat.str("LANG_MENU_SHOW_ID3_INFO"), icon = G.Cursor) {
                    TrackInfoView.item = single.toItem(ctx)
                    menu = null
                    nav.push(Screen.TrackInfo)
                }
                RockRow(cat.str("LANG_SHOW_IN_FILES"), icon = G.Cursor) {
                    val tree = MusicTree.root(ctx)
                    menu = null
                    if (tree != null && browser.reveal(ctx, tree, single.id)) nav.toFiles()
                    else Splash.show(ctx, cat.str("LANG_FILE_NOT_FOUND"))
                }
            }
        }
        return
    }
    if (dbMenu) {
        DatabaseSettings(onBack = { dbMenu = false }, nav = nav)
        return
    }

    val node = state.stack.lastOrNull()
    val title = when (node) {
        is DatabaseState.Node.InMenu -> node.menu.title
        is DatabaseState.Node.InLevel -> node.level.title
        is DatabaseState.Node.Ask -> node.entry.label
        null -> tr(R.string.browse_database)
    }
    Column(Modifier.fillMaxSize()) {
        TitleBar(title, onBack = { if (state.stack.size > 1) state.stack.removeAt(state.stack.lastIndex) else nav.pop() }) {
            BarButton(G.ListC, rememberSay().contextMenu) { dbMenu = true }
            NowPlayingButton(nav)
        }
        TagDb.progress?.let { ListNote(it) }
        if (TagDb.scanFailed) ListNote(tr(R.string.browse_scan_failed))
        when {
            navi == null || !TagDb.loaded -> ListNote(tr(R.string.browse_loading))
            node == null -> ListNote(tr(R.string.browse_no_db_menus))
            TagDb.tracks.isEmpty() && !TagDb.scanning -> EmptyDatabase(nav)
            node is DatabaseState.Node.Ask -> AskScreen(node) { answers ->
                state.stack.removeAt(state.stack.lastIndex)
                open(ctx, controller, nav, state, node.entry, answers) { act(DbAction.Play, it) }
            }
            node is DatabaseState.Node.InMenu -> {
                val entries = node.menu.entries.filter { it !is TagNavi.Entry.Sub || navi.menu(it.menuId) != null }
                RockList(Modifier.fillMaxSize(), state = rememberScroll(state, "menu\u0001" + node.menu.id)) {
                    itemsIndexed(entries) { i, e ->
                        RockRow(e.label, icon = G.TangoFolder, selected = state.cursor[node.menu.id] == i) {
                            state.cursor[node.menu.id] = i
                            when (e) {
                                is TagNavi.Entry.Sub -> navi.menu(e.menuId)?.let { state.stack += DatabaseState.Node.InMenu(it) }
                                is TagNavi.Entry.Chain -> if (e.isReload) {
                                    scope.launch { state.load(ctx, reload = true) }
                                } else {
                                    val asks = e.steps.flatMap { it.cond?.clauses.orEmpty() }.filter { it.asksUser }
                                    if (asks.isNotEmpty()) state.stack += DatabaseState.Node.Ask(e, asks, emptyMap())
                                    else open(ctx, controller, nav, state, e, emptyMap()) { act(DbAction.Play, it) }
                                }
                            }
                        }
                    }
                }
            }
            node is DatabaseState.Node.InLevel -> LevelList(controller, node.level, state, navi, onPlayed = { nav.toNowPlaying() }) { t, tracks -> menu = t to tracks }
        }
    }
}

private fun playing(controller: MediaController?): Track? {
    val id = controller?.currentMediaItem?.mediaId ?: return null
    return TagDb.tracks.firstOrNull { it.id == id }
}

private fun open(
    ctx: Context, controller: MediaController?, nav: Nav, state: DatabaseState,
    entry: TagNavi.Entry.Chain, inputs: Map<TagNavi.Clause, String>, play: (List<Track>) -> Unit,
) {
    val level = Level(entry, 0, emptyList(), inputs, entry.label)
    if (entry.shuffle) {
        // "Shuffle Songs": everything the entry matches, shuffled, playing now.
        val q = Query(state.navi ?: return, TagDb.tracks, TagDb.commits, playing(controller), natural = interpretNumbers(ctx))
        play(q.allTracks(level).shuffled())
        return
    }
    state.stack += DatabaseState.Node.InLevel(level)
}

@Composable
private fun LevelList(
    controller: MediaController?,
    level: Level,
    state: DatabaseState,
    navi: TagNavi,
    onPlayed: () -> Unit,
    onMenu: (String, List<Track>) -> Unit,
) {
    val ctx = LocalContext.current
    val tracks = TagDb.tracks
    val playingTrack = playing(controller)
    val statsRev = TagDb.statsRevision
    val query = remember(tracks, navi, playingTrack?.id, statsRev) { Query(navi, tracks, TagDb.commits, playingTrack, natural = interpretNumbers(ctx)) }
    val key = level.entry.label + "/" + level.step + (if (level.byAlbum) "/album" else "") + "/" + level.picks.joinToString("\u0001")
    val listState = rememberScroll(state, "level\u0001" + key)

    if (level.isTrackList) {
        // Tagged with their level: until this level's arrive, the last level's are still here, and the
        // list mustn't show them (a short one would clamp the restored scroll position to the top).
        val lines by produceState<Pair<String, List<Pair<String, Track>>>?>(null, query, key) {
            value = key to withContext(Dispatchers.Default) { query.trackLines(level) }
        }
        val l = lines?.takeIf { it.first == key }?.second
        when {
            l == null -> ListNote(tr(R.string.browse_loading))
            l.isEmpty() -> ListNote(tr(R.string.browse_no_tracks))
            else -> RockList(Modifier.fillMaxSize(), state = listState) {
                itemsIndexed(l) { i, (label, t) ->
                    RockRow(
                        label, icon = if (t.id == playingTrack?.id) G.Cursor else G.TangoNote,
                        selected = state.cursor[key] == i,
                        onLongClick = { state.cursor[key] = i; onMenu(label, listOf(t)) },
                    ) {
                        state.cursor[key] = i
                        val c = controller ?: return@RockRow
                        // Rockbox: picking a track plays the whole list from there.
                        val all = l.map { it.second }
                        Queue.play(c, all.mapNotNull { it.toItem(ctx) }.startingFrom(all), i)
                        onPlayed()
                    }
                }
            }
        }
        return
    }

    // Tagged with their level, as the track lines above.
    val values by produceState<Pair<String, List<String>>?>(null, query, key) {
        value = key to withContext(Dispatchers.Default) { query.values(level) }
    }
    val v = values?.takeIf { it.first == key }?.second ?: run { ListNote(tr(R.string.browse_loading)); return }
    fun next(value: String?) = Level(
        level.entry, level.step + 1, level.picks + value, level.inputs, value ?: level.title,
    )
    // tagtree.c: an album list also has "All tracks (sorted by album)" first.
    val sortedByAlbum = level.entry.steps[level.step].tag == "album"
    val special = if (sortedByAlbum) 3 else 2
    // Two lines ([All tracks], [Random]) come before the values.
    RockList(Modifier.fillMaxSize(), state = listState, label = { i -> v.getOrNull((i - special).coerceAtLeast(0))?.let(::initial) }) {
        // tagtree.c puts these first in every non-track list.
        if (sortedByAlbum) item {
            val label = llm.slop.folkbox.SettingsStore.get(ctx).catalog.str("LANG_TAGNAVI_ALL_TRACKS_SORTED_BY_ALBUM")
            val last = level.entry.steps.lastIndex
            fun byAlbum() = Level(level.entry, last, level.picks + List(last - level.picks.size) { null }, level.inputs, level.title, byAlbum = true)
            RockRow(label, icon = G.TangoNote, selected = state.cursor[key] == -3,
                onLongClick = { onMenu(level.title, query.allTracks(byAlbum())) }) {
                state.cursor[key] = -3
                state.stack += DatabaseState.Node.InLevel(byAlbum())
            }
        }
        item {
            RockRow(tr(R.string.browse_all_tracks), icon = G.TangoNote, selected = state.cursor[key] == -1,
                onLongClick = { onMenu(level.title, query.allTracks(next(null))) }) {
                state.cursor[key] = -1
                val last = level.entry.steps.lastIndex
                state.stack += DatabaseState.Node.InLevel(
                    Level(level.entry, last, level.picks + List(last - level.picks.size) { null }, level.inputs, level.title)
                )
            }
        }
        item {
            RockRow(tr(R.string.browse_random), icon = G.TangoNote, selected = state.cursor[key] == -2) {
                state.cursor[key] = -2
                v.randomOrNull()?.let { state.stack += DatabaseState.Node.InLevel(next(it)) }
            }
        }
        itemsIndexed(v) { i, value ->
            RockRow(
                value, icon = G.TangoFolder, selected = state.cursor[key] == i,
                onLongClick = { state.cursor[key] = i; onMenu(value, query.allTracks(next(value))) },
            ) {
                state.cursor[key] = i
                state.stack += DatabaseState.Node.InLevel(next(value))
            }
        }
    }
}

@Composable
private fun AskScreen(node: DatabaseState.Node.Ask, onDone: (Map<TagNavi.Clause, String>) -> Unit) {
    var answers by remember(node) { mutableStateOf(node.answers) }
    val current = node.clauses.firstOrNull { it !in answers } ?: return
    var text by remember(current) { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(current) { runCatching { focus.requestFocus() } }
    val opWord = when (current.op) {
        "~" -> tr(R.string.browse_op_contains); "^" -> tr(R.string.browse_op_begins); "$" -> tr(R.string.browse_op_ends)
        ">" -> tr(R.string.browse_op_greater); ">=" -> tr(R.string.browse_op_from); "<" -> tr(R.string.browse_op_less); "<=" -> tr(R.string.browse_op_up_to)
        else -> tr(R.string.browse_op_is)
    }
    fun submit() {
        val next = answers + (current to text.trim())
        if (node.clauses.all { it in next }) onDone(next) else answers = next
    }
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        BasicText(tr(R.string.browse_ask_prompt, current.tag.replaceFirstChar { it.uppercase() }, opWord), style = Cabbie.body)
        BasicTextField(
            text, { text = it },
            Modifier.fillMaxWidth().padding(vertical = 10.dp)
                .background(Cabbie.Track, RoundedCornerShape(6.dp)).padding(12.dp).focusRequester(focus),
            textStyle = Cabbie.body,
            cursorBrush = SolidColor(Cabbie.SelTop),
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (current.tag in TagNavi.NUMERIC) KeyboardType.Number else KeyboardType.Text,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { submit() }),
        )
        RockRow(tr(R.string.browse_ok), icon = G.Cursor, selected = true) { submit() }
    }
}

/** Initialize Now erases every rating and play count, so it asks first. */
@Composable
internal fun ConfirmInitialize(onAnswer: (Boolean) -> Unit) {
    val cat = llm.slop.folkbox.SettingsStore.get(LocalContext.current).catalog
    YesNo(cat.str("LANG_TAGCACHE_FORCE_UPDATE"), listOf(tr(R.string.browse_initialize_warning), cat.str("LANG_ARE_YOU_SURE")), onAnswer)
}

@Composable
private fun EmptyDatabase(nav: Nav) {
    val ctx = LocalContext.current
    var ask by remember { mutableStateOf(false) }
    val askTree = MusicTree.root(ctx)
    if (ask && askTree != null) {
        ConfirmInitialize { yes -> ask = false; if (yes) TagDb.scan(ctx, askTree, full = true) }
        return
    }
    ListNote(tr(R.string.browse_db_empty))
    val tree = MusicTree.root(ctx)
    if (tree == null) {
        RockRow(tr(R.string.browse_choose_folder_first), icon = G.TangoFolder) { nav.toFiles() }
    } else {
        RockRow(tr(R.string.browse_initialize_now), icon = G.Cursor, selected = true) { ask = true }
    }
}

/** Settings › Database, Rockbox style. */
@Composable
fun DatabaseSettings(onBack: () -> Unit, nav: Nav) {
    val ctx = LocalContext.current
    val tree = MusicTree.root(ctx)
    var ask by remember { mutableStateOf(false) }
    if (ask && tree != null) {
        ConfirmInitialize { yes -> ask = false; if (yes) TagDb.scan(ctx, tree, full = true) }
        return
    }
    Column(Modifier.fillMaxSize()) {
        TitleBar(tr(R.string.browse_database), onBack = onBack)
        TagDb.progress?.let { ListNote(it) }
        if (TagDb.scanFailed) ListNote(tr(R.string.browse_scan_failed))
        if (tree == null) {
            RockRow(tr(R.string.browse_choose_folder_first), icon = G.TangoFolder) { nav.toFiles() }
        } else {
            RockRow(tr(R.string.browse_initialize_now), sub = tr(R.string.browse_initialize_sub), icon = G.Cursor, enabled = !TagDb.scanning) {
                ask = true
            }
            RockRow(llm.slop.folkbox.SettingsStore.get(LocalContext.current).catalog.str("LANG_TAGCACHE_UPDATE"), sub = tr(R.string.browse_update_sub), icon = G.Cursor, enabled = !TagDb.scanning) {
                TagDb.scan(ctx, tree, full = false)
            }
        }
        ListNote(SlopText.plural(R.plurals.browse_tracks_in_db, TagDb.tracks.size))
    }
}
