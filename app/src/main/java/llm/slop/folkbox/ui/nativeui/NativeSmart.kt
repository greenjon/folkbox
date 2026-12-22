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

import android.content.Context
import android.provider.DocumentsContract
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.media3.session.MediaController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import llm.slop.folkbox.FileOps
import llm.slop.folkbox.PlaybackMemory
import llm.slop.folkbox.R
import llm.slop.folkbox.tr
import llm.slop.folkbox.ui.MusicTree
import llm.slop.folkbox.ui.PlaylistsView
import llm.slop.folkbox.ui.Screen
import llm.slop.folkbox.ui.Splash
import llm.slop.folkbox.ui.db.SmartPlaylists
import llm.slop.folkbox.ui.db.SmartPlaylists.Field
import llm.slop.folkbox.ui.db.SmartPlaylists.Op
import llm.slop.folkbox.ui.db.SmartPlaylists.Order
import llm.slop.folkbox.ui.db.SmartPlaylists.Playlist
import llm.slop.folkbox.ui.db.SmartPlaylists.Rule
import llm.slop.folkbox.ui.db.TagDb

/** The smart playlists in tagnavi_custom.config at the top of the music folder. */
object SmartStore {
    var lists by mutableStateOf<List<Playlist>>(emptyList())
        private set

    private class Read(val text: String?, val ok: Boolean)

    /** The file's text: null if there is none; not ok if it is there but can't be read. */
    private fun readFile(ctx: Context): Read {
        val tree = MusicTree.root(ctx) ?: return Read(null, false)
        val doc = FileOps.children(ctx, tree, MusicTree.rootId(tree)).firstOrNull { !it.isDir && it.name == SmartPlaylists.FILE }
            ?: return Read(null, true)
        val text = runCatching {
            ctx.contentResolver.openInputStream(MusicTree.docUri(tree, doc.id))!!.bufferedReader().use { it.readText() }
        }.getOrNull()
        return Read(text, text != null)
    }

    suspend fun load(ctx: Context) {
        lists = withContext(Dispatchers.IO) { SmartPlaylists.read(readFile(ctx).text) }
    }

    /** Writes [new] into the file, keeping everything outside Folkbox's block. False if it couldn't. */
    suspend fun save(ctx: Context, new: List<Playlist>): Boolean = withContext(Dispatchers.IO) {
        val tree = MusicTree.root(ctx) ?: return@withContext false
        val old = readFile(ctx)
        if (!old.ok) return@withContext false
        val bytes = SmartPlaylists.replaceBlock(old.text, new).toByteArray()
        val ok = runCatching {
            val root = MusicTree.rootId(tree)
            val doc = FileOps.children(ctx, tree, root).firstOrNull { !it.isDir && it.name == SmartPlaylists.FILE }
            if (doc != null && bytes.isEmpty()) {
                // Nothing left in it (the last list deleted, no lines of the user's own): remove the file.
                DocumentsContract.deleteDocument(ctx.contentResolver, MusicTree.docUri(tree, doc.id))
            } else if (doc != null) FileOps.replaceDocument(ctx, tree, doc.id, bytes) != null
            else if (bytes.isEmpty()) true
            else {
                val uri = DocumentsContract.createDocument(ctx.contentResolver, MusicTree.docUri(tree, root),
                    "application/octet-stream", SmartPlaylists.FILE)!!
                ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(bytes) }
                true
            }
        }.getOrDefault(false)
        if (ok) {
            lists = new
            SmartPlaylists.revision++
        }
        ok
    }
}

private fun Field.label(): String = tr(when (this) {
    Field.TITLE -> R.string.smart_field_title
    Field.ARTIST -> R.string.smart_field_artist
    Field.ALBUM_ARTIST -> R.string.smart_field_albumartist
    Field.ALBUM -> R.string.smart_field_album
    Field.GENRE -> R.string.smart_field_genre
    Field.COMPOSER -> R.string.smart_field_composer
    Field.PATH -> R.string.smart_field_path
    Field.RATING -> R.string.smart_field_rating
    Field.PLAYCOUNT -> R.string.smart_field_playcount
    Field.AUTOSCORE -> R.string.smart_field_autoscore
    Field.YEAR -> R.string.smart_field_year
    Field.LENGTH -> R.string.smart_field_length
    Field.BITRATE -> R.string.smart_field_bitrate
    Field.AGE -> R.string.smart_field_age
})

private fun Op.label(): String = tr(when (this) {
    Op.IS -> R.string.smart_op_is
    Op.IS_NOT -> R.string.smart_op_is_not
    Op.CONTAINS -> R.string.smart_op_contains
    Op.NOT_CONTAINS -> R.string.smart_op_not_contains
    Op.STARTS -> R.string.smart_op_starts
    Op.ENDS -> R.string.smart_op_ends
    Op.ONE_OF -> R.string.smart_op_one_of
    Op.MORE -> R.string.smart_op_more
    Op.AT_LEAST -> R.string.smart_op_at_least
    Op.LESS -> R.string.smart_op_less
    Op.AT_MOST -> R.string.smart_op_at_most
})

private fun Order.label(): String = tr(when (this) {
    Order.ARTIST -> R.string.smart_order_artist
    Order.RATING -> R.string.smart_order_rating
    Order.MOST_PLAYED -> R.string.smart_order_most_played
    Order.LEAST_PLAYED -> R.string.smart_order_least_played
    Order.RECENT -> R.string.smart_order_recent
    Order.LEAST_RECENT -> R.string.smart_order_least_recent
    Order.SCORE -> R.string.smart_order_score
    Order.NEWEST -> R.string.smart_order_newest
    Order.OLDEST -> R.string.smart_order_oldest
    Order.ADDED -> R.string.smart_order_added
    Order.RANDOM -> R.string.smart_order_random
})

private fun Playlist.summary(): String {
    val rules = rules.filter { it.usable }
    if (rules.isEmpty()) return order.label()
    return rules.joinToString(if (any) " · " else ", ") { "${it.field.label()} ${it.op.label()} ${it.value}" }
}

/** The Library's Smart chip: the smart playlists, with New at the top. */
@Composable
fun SmartList(nnav: NativeNav) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { SmartStore.load(ctx) }
    val lists = SmartStore.lists
    LazyColumn(Modifier.fillMaxSize()) {
        item { IconRow(NIcons.Plus, tr(R.string.smart_new), onClick = { nnav.push(NPage.SmartEdit(null)) }) }
        if (lists.isEmpty()) item {
            Text(tr(R.string.smart_empty_body), Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(lists, key = { it.name }) { p ->
            IconRow(NIcons.Sort, p.name, p.summary(), onClick = { nnav.push(NPage.Smart(p.name)) }, onLongClick = {
                nnav.groupMenu = GroupRef(p.name, p.summary(), null, NIcons.Sort, { ctx -> SmartPlaylists.tracks(p, TagDb.tracks, TagDb.commits).toItems(ctx) })
            })
        }
    }
}

/** One smart playlist's tracks, with Edit and Save as Playlist. */
@Composable
fun SmartPage(name: String, controller: MediaController?, nnav: NativeNav) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { if (SmartStore.lists.isEmpty()) SmartStore.load(ctx) }
    val p = SmartStore.lists.firstOrNull { it.name == name }
    @Suppress("UNUSED_VARIABLE") val statsRev = TagDb.statsRevision
    // A random list is drawn once per visit, not again each time a play count changes.
    val tracks = remember(p, TagDb.tracks, if (p?.order == Order.RANDOM) 0 else statsRev) { p?.let { SmartPlaylists.tracks(it, TagDb.tracks, TagDb.commits) }.orEmpty() }
    NTopBar(name, onBack = { nnav.back() }) {
        if (p != null) {
            IconButton(onClick = {
                PlaylistsView.addPaths = tracks.toItems(ctx).mapNotNull { it.requestMetadata.mediaUri }.map { PlaybackMemory.pathOf(it) }
                PlaylistsView.addTitle = name
                nnav.classic = ClassicRequest(Screen.AddToPlaylist)
            }) { Icon(NIcons.Save, tr(R.string.smart_save_playlist)) }
            TextButton(onClick = { nnav.push(NPage.SmartEdit(name)) }) { Text(tr(R.string.smart_edit)) }
        }
    }
    if (p == null) { EmptyState(NIcons.Sort, tr(R.string.native_nothing_here)); return }
    TrackList(tracks, controller, nnav, header = {
        Text(llm.slop.folkbox.SlopText.plural(R.plurals.native_song_count, tracks.size), Modifier.padding(start = 16.dp, top = 12.dp),
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    })
}

/** A button that opens a menu of [options]. */
@Composable
private fun <T> Picker(current: T, options: List<T>, label: (T) -> String, modifier: Modifier = Modifier, onPick: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(onClick = { open = true }) { Text(label(current), maxLines = 1) }
        DropdownMenu(open, { open = false }) {
            for (o in options) DropdownMenuItem(text = { Text(label(o)) }, onClick = { open = false; onPick(o) })
        }
    }
}

/** Make or change a smart playlist ([name] null: a new one). */
@Composable
fun SmartEditor(name: String?, nnav: NativeNav) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val start = remember(name) { SmartStore.lists.firstOrNull { it.name == name } ?: Playlist("", listOf(Rule(Field.RATING, Op.AT_LEAST, "4"))) }
    var title by remember(name) { mutableStateOf(start.name) }
    var any by remember(name) { mutableStateOf(start.any) }
    var order by remember(name) { mutableStateOf(start.order) }
    var limit by remember(name) { mutableStateOf(if (start.limit > 0) start.limit.toString() else "") }
    val rules = remember(name) { mutableStateListOf<Rule>().apply { addAll(start.rules) } }
    val draft = Playlist(SmartPlaylists.cleanName(title), rules.toList(), any, order, limit.toIntOrNull()?.coerceAtLeast(0) ?: 0)
    @Suppress("UNUSED_VARIABLE") val statsRev = TagDb.statsRevision
    val count = remember(draft, TagDb.tracks, statsRev) { SmartPlaylists.tracks(draft, TagDb.tracks, TagDb.commits).size }

    fun save() {
        val others = SmartStore.lists.filter { it.name != name }
        when {
            draft.name.isEmpty() -> { Splash.show(ctx, tr(R.string.smart_name_needed)); return }
            others.any { it.name.equals(draft.name, true) } -> { Splash.show(ctx, tr(R.string.smart_name_taken)); return }
            MusicTree.root(ctx) == null -> { Splash.show(ctx, tr(R.string.smart_choose_folder)); return }
        }
        val clean = draft.copy(rules = draft.rules.filter { it.usable })
        val i = SmartStore.lists.indexOfFirst { it.name == name }
        val new = if (i < 0) SmartStore.lists + clean else SmartStore.lists.toMutableList().also { it[i] = clean }
        scope.launch {
            if (SmartStore.save(ctx, new)) {
                nnav.back()
                if (name == null) nnav.push(NPage.Smart(clean.name))
                else if (name != clean.name) { nnav.back(); nnav.push(NPage.Smart(clean.name)) }
            } else Splash.show(ctx, tr(R.string.smart_cant_write))
        }
    }

    Column(Modifier.fillMaxSize()) {
        NTopBar(tr(R.string.smart_edit_title), onBack = { nnav.back() }) {
            TextButton(onClick = { save() }) { Text(tr(R.string.smart_save)) }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text(tr(R.string.smart_name)) }, singleLine = true)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!any, { any = false }, label = { Text(tr(R.string.smart_match_all)) })
                FilterChip(any, { any = true }, label = { Text(tr(R.string.smart_match_any)) })
            }
            rules.forEachIndexed { i, r ->
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Picker(r.field, Field.entries, { it.label() }) { f ->
                        val op = if (r.op in f.ops) r.op else f.ops.first()
                        rules[i] = Rule(f, op, if (f.numeric != r.field.numeric) "" else r.value)
                    }
                    Picker(r.op, r.field.ops, { it.label() }) { rules[i] = r.copy(op = it) }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { rules.removeAt(i) }) { Icon(NIcons.Trash, tr(R.string.smart_remove_rule)) }
                }
                OutlinedTextField(r.value, { rules[i] = r.copy(value = it) }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(tr(R.string.smart_value)) },
                    supportingText = if (r.op == Op.ONE_OF) ({ Text(tr(R.string.smart_one_of_hint)) }) else null,
                    isError = r.value.isNotEmpty() && !r.usable,
                    keyboardOptions = KeyboardOptions(keyboardType = if (r.field.numeric) KeyboardType.Number else KeyboardType.Text))
            }
            TextButton(onClick = { rules += Rule(Field.GENRE, Op.IS, "") }) {
                Icon(NIcons.Plus, null)
                Spacer(Modifier.width(8.dp))
                Text(tr(R.string.smart_add_rule))
            }
            Spacer(Modifier.height(8.dp))
            Text(tr(R.string.smart_order), style = MaterialTheme.typography.labelLarge)
            Picker(order, Order.entries, { it.label() }) { order = it }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(limit, { s -> limit = s.filter { it.isDigit() }.take(5) }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(tr(R.string.smart_limit)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Spacer(Modifier.height(12.dp))
            Text(llm.slop.folkbox.SlopText.plural(R.plurals.native_song_count, count), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { save() }) { Text(tr(R.string.smart_save)) }
                if (name != null) OutlinedButton(onClick = {
                    nnav.confirm = tr(R.string.smart_delete_confirm, name) to {
                        scope.launch {
                            if (SmartStore.save(ctx, SmartStore.lists.filter { it.name != name })) { nnav.back(); nnav.back() }
                            else Splash.show(ctx, tr(R.string.smart_cant_write))
                        }
                        Unit
                    }
                }) { Text(tr(R.string.smart_delete)) }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}
