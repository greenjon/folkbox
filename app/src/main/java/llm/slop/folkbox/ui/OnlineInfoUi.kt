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
package llm.slop.folkbox.ui

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import llm.slop.folkbox.FolkboxSettings
import llm.slop.folkbox.R
import llm.slop.folkbox.RockboxTagFile
import llm.slop.folkbox.SettingsStore
import llm.slop.folkbox.online.MusicInfo
import llm.slop.folkbox.online.Online
import llm.slop.folkbox.tr

/** The three things Online Info tells about (docs/online-info-plan.md). */
enum class InfoPart { ARTIST, ALBUM, SONG }

/**
 * What to look up: names from the database or the tags. [uri] is a track whose tags fill in
 * what's missing (the album artist, the MusicBrainz ID) when the lookup starts.
 */
data class InfoRequest(
    val artist: String,
    val album: String = "",
    val albumArtist: String = "",
    val title: String = "",
    val musicBrainzId: String = "",
    val uri: Uri? = null,
) {
    /** The parts there are names for. */
    val parts: List<InfoPart> get() = listOfNotNull(
        InfoPart.ARTIST.takeIf { artist.isNotBlank() || albumArtist.isNotBlank() },
        InfoPart.ALBUM.takeIf { album.isNotBlank() },
        InfoPart.SONG.takeIf { title.isNotBlank() },
    )

    /** The track's own tags, where it has them (a file's media item is titled by its name). */
    fun withTags(ctx: Context): InfoRequest {
        val t = uri?.let { RockboxTagFile.read(ctx, it)?.tags } ?: return this
        return copy(
            artist = t.artist.ifBlank { artist }, album = t.album.ifBlank { album },
            albumArtist = t.albumArtist.ifBlank { albumArtist }, title = t.title.ifBlank { title },
            musicBrainzId = t.musicBrainzTrackId.ifBlank { musicBrainzId },
        )
    }

    companion object {
        private val FEATURING = Regex("\\s+(feat\\.?|ft\\.|featuring)\\s+.*$", RegexOption.IGNORE_CASE)

        /** "Artist feat. Guest" is looked up as "Artist". */
        fun mainArtist(a: String): String = a.replace(FEATURING, "").trim()

        fun of(item: MediaItem): InfoRequest {
            val md = item.mediaMetadata
            return InfoRequest(
                artist = md.artist?.toString().orEmpty(), album = md.albumTitle?.toString().orEmpty(),
                albumArtist = md.albumArtist?.toString().orEmpty(), title = md.title?.toString().orEmpty(),
                uri = item.requestMetadata.mediaUri,
            )
        }
    }
}

/** A part's lookup: still going, found, nothing found, or no connection. */
sealed interface InfoState {
    data object Loading : InfoState
    data object Nothing : InfoState
    data object Failed : InfoState
    data object Off : InfoState
    class Found(val entry: MusicInfo.Entry) : InfoState
}

/** Looks [part] up off the main thread; [retry] changes to look again. */
@Composable
fun rememberInfo(req: InfoRequest, part: InfoPart, retry: Int): State<InfoState> {
    val ctx = LocalContext.current
    return produceState<InfoState>(InfoState.Loading, req, part, retry) {
        value = InfoState.Loading
        value = withContext(Dispatchers.IO) {
            val info = Online.musicInfo(ctx) ?: return@withContext InfoState.Off
            val r = req.withTags(ctx)
            runCatching {
                when (part) {
                    InfoPart.ARTIST -> info.artist(InfoRequest.mainArtist(r.artist.ifBlank { r.albumArtist }))
                    InfoPart.ALBUM -> info.album(InfoRequest.mainArtist(r.albumArtist.ifBlank { r.artist }), r.album)
                    InfoPart.SONG -> info.track(InfoRequest.mainArtist(r.artist), r.title, r.musicBrainzId)
                }
            }.fold({ e -> e?.let { InfoState.Found(it) } ?: InfoState.Nothing }, { InfoState.Failed })
        }
    }
}

fun infoPartLabel(p: InfoPart): String = tr(when (p) {
    InfoPart.ARTIST -> R.string.online_artist
    InfoPart.ALBUM -> R.string.online_album
    InfoPart.SONG -> R.string.online_song
})

fun infoFactLabel(f: MusicInfo.Fact): String = tr(when (f) {
    MusicInfo.Fact.AREA -> R.string.online_fact_area
    MusicInfo.Fact.ACTIVE -> R.string.online_fact_active
    MusicInfo.Fact.GENRES -> R.string.online_fact_genres
    MusicInfo.Fact.RELEASED -> R.string.online_fact_released
    MusicInfo.Fact.COMPOSERS -> R.string.online_fact_composers
    MusicInfo.Fact.LYRICISTS -> R.string.online_fact_lyricists
})

fun openLink(ctx: Context, url: String) {
    runCatching {
        ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(url))
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

fun turnOnOnlineInfo(ctx: Context) {
    val store = SettingsStore.get(ctx)
    store.catalog.byCfg[FolkboxSettings.ONLINE_INFO]?.let { store.set(it, 1) }
}

/** What the Classic Online Info screen is about: null = the playing track. */
object OnlineInfoView {
    var item by mutableStateOf<MediaItem?>(null)
}

/**
 * Folkbox: Online Info in the Classic interface, from the While Playing and file context
 * menus: the artist, album and song, each a few facts and the Wikipedia introduction.
 */
@Composable
fun OnlineInfoScreen(controller: MediaController?, nav: Nav) {
    val ctx = LocalContext.current
    val item = OnlineInfoView.item ?: controller?.currentMediaItem
    var on by remember { mutableStateOf(Online.enabled(ctx)) }
    var retry by remember { mutableIntStateOf(0) }
    val req = remember(item?.mediaId) { item?.let { InfoRequest.of(it) } }
    Column(Modifier.fillMaxSize()) {
        TitleBar(tr(R.string.settings_online_info), onBack = { OnlineInfoView.item = null; nav.pop() })
        when {
            !on -> RockList(Modifier.fillMaxSize()) {
                item { ListNote(tr(R.string.online_off)) }
                item { RockRow(tr(R.string.online_turn_on), icon = G.Config) { turnOnOnlineInfo(ctx); on = Online.enabled(ctx) } }
            }
            req == null -> ListNote(tr(R.string.online_nothing))
            else -> {
                // The tags fill in names the media item lacks; the parts follow from them.
                var full by remember(req) { mutableStateOf<InfoRequest?>(null) }
                LaunchedEffect(req) { full = withContext(Dispatchers.IO) { req.withTags(ctx) } }
                val r = full
                if (r == null) { ListNote(tr(R.string.online_loading)); return@Column }
                val states = r.parts.map { it to rememberInfo(r, it, retry) }
                RockList(Modifier.fillMaxSize()) {
                    for ((part, st) in states) {
                        val s = st.value
                        val name = when (part) {
                            InfoPart.ARTIST -> r.artist.ifBlank { r.albumArtist }
                            InfoPart.ALBUM -> r.album
                            InfoPart.SONG -> r.title
                        }
                        item(key = "h$part") {
                            RockRow((s as? InfoState.Found)?.entry?.name ?: name, label = infoPartLabel(part), passive = true)
                        }
                        when (s) {
                            InfoState.Loading -> item(key = "l$part") { ListNote(tr(R.string.online_loading)) }
                            InfoState.Nothing, InfoState.Off -> item(key = "n$part") { ListNote(tr(R.string.online_nothing)) }
                            InfoState.Failed -> {
                                item(key = "f$part") { ListNote(tr(R.string.online_failed)) }
                                item(key = "r$part") { RockRow(tr(R.string.online_retry), icon = G.Cursor) { retry++ } }
                            }
                            is InfoState.Found -> {
                                val e = s.entry
                                for ((i, f) in e.facts.withIndex()) item(key = "x$part$i") {
                                    RockRow(f.second, label = infoFactLabel(f.first), passive = true)
                                }
                                e.article?.let { a ->
                                    for ((i, para) in a.text.split('\n').filter { it.isNotBlank() }.withIndex()) item(key = "p$part$i") {
                                        BasicText(para, Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), style = Cabbie.small)
                                    }
                                    item(key = "w$part") { RockRow(tr(R.string.online_read_more), icon = G.Cursor) { openLink(ctx, a.url) } }
                                }
                                item(key = "m$part") { RockRow(tr(R.string.online_musicbrainz), icon = G.Cursor) { openLink(ctx, e.musicBrainzUrl) } }
                            }
                        }
                    }
                    if (states.any { (it.second.value as? InfoState.Found)?.entry?.article != null }) item(key = "credit") {
                        BasicText(tr(R.string.online_wikipedia_credit), Modifier.fillMaxWidth().padding(10.dp),
                            style = Cabbie.small.copy(color = Cabbie.Dim))
                    }
                    item(key = "clear") {
                        RockRow(tr(R.string.online_clear_cache), icon = G.Cursor) {
                            Online.clearCache(ctx); Splash.show(ctx, tr(R.string.online_cache_cleared))
                        }
                    }
                }
            }
        }
    }
}
