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
package llm.slop.folkbox

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Keeps playback going in the background and publishes the MediaSession:
 * the media notification, lock screen controls, headset and Bluetooth buttons.
 * Media3 runs it in the foreground while something plays. Android Auto and the like browse the music
 * through it ([MediaTree]).
 */
@UnstableApi
class PlaybackService : MediaLibraryService() {
    private var session: MediaLibrarySession? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val tree by lazy { MediaTree(applicationContext) }
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private var power: PowerMgmt.Target? = null
    /** Rockbox's battery announcements, while Folkbox is playing (Announce Battery Level). */
    private var battery: Talk.BatteryWatch? = null
    /** One, two or three presses of a headset button: play/pause, next, previous. */
    private val headset = HeadsetButton { SettingsStore.get(this) }

    override fun onCreate() {
        super.onCreate()
        SettingsStore.get(this) // the user's Rockbox settings, applied to the engine
        Pitch.init(this)        // global_status resume_pitch / resume_speed
        battery = Talk.BatteryWatch(this).also { it.start() }
        llm.slop.folkbox.ui.db.TagDb.load(this) // for the runtime database
        val player = SlopPlayer(this)
        player.onAbChanged = { a, b ->
            session?.setSessionExtras(android.os.Bundle().apply {
                putLong(EXTRA_AB_A, a)
                putLong(EXTRA_AB_B, b)
            })
        }
        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        power = object : PowerMgmt.Target {
            override val isPlaying get() = player.isPlayingNow
            override fun sleepPause() = player.sleepPause()
            override fun powerOff() = player.powerOff { stopSelf() }
        }.also { PowerMgmt.attach(this, it) }
        // Rockbox's yes/no and bookmark-list prompts, asked through the app's screen.
        player.askUi = ask@{ kind, payload, answer ->
            val s = session ?: return@ask false
            val ui = s.connectedControllers.firstOrNull {
                it.packageName == packageName && !s.isMediaNotificationController(it)
            } ?: return@ask false
            val args = android.os.Bundle().apply {
                putString(ARG_KIND, kind)
                putStringArrayList(ARG_LINES, ArrayList(payload))
            }
            val f = s.sendCustomCommand(ui, SessionCommand(CMD_ASK, android.os.Bundle.EMPTY), args)
            f.addListener({
                val r = runCatching { f.get() }.getOrNull()
                answer(if (r?.resultCode == SessionResult.RESULT_SUCCESS) r.extras.getInt(ARG_CHOICE, -1) else -1)
            }, androidx.core.content.ContextCompat.getMainExecutor(this))
            true
        }
        session = MediaLibrarySession.Builder(this, player, object : MediaLibrarySession.Callback {
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                ): MediaSession.ConnectionResult {
                    // A-B and bookmark commands write files and change the
                    // queue: only Folkbox's own controllers (same app) get them.
                    val own = controller.packageName == packageName && controller.uid == android.os.Process.myUid()
                    // Android checks the name a framework browser gives; a Media3 one only says it.
                    val named = controller.controllerVersion == MediaSession.ControllerInfo.LEGACY_CONTROLLER_VERSION ||
                        packageManager.getPackagesForUid(controller.uid)?.contains(controller.packageName) == true
                    val car = named && (session.isAutoCompanionController(controller) || session.isAutomotiveController(controller))
                    if (!own) {
                        if (car) player.wake()
                        // The library only for a car, and for apps Android trusts with media (its own
                        // screens, Bluetooth, those with notification access): not for every app.
                        val browse = car || (named && (controller.isTrusted || controller.packageName == "com.android.systemui"))
                        if (browse) CoverProvider.grant(this@PlaybackService, controller.packageName)
                        return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                            .setAvailableSessionCommands(if (browse) MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS
                                else MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS)
                            .build()
                    }
                    if (!session.isMediaNotificationController(controller)) player.appOpened()
                    // With the library: Media3 gives Android's media card the commands of its own notification
                    // controller, and without these the card can't be used to resume.
                    val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
                        .add(SessionCommand(CMD_AB_SET_A, android.os.Bundle.EMPTY))
                        .add(SessionCommand(CMD_AB_SET_B, android.os.Bundle.EMPTY))
                        .add(SessionCommand(CMD_AB_RESET, android.os.Bundle.EMPTY))
                        .add(SessionCommand(CMD_BOOKMARK_CREATE, android.os.Bundle.EMPTY))
                        .add(SessionCommand(CMD_BOOKMARK_PLAY, android.os.Bundle.EMPTY))
                        .build()
                    return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                        .setAvailableSessionCommands(commands)
                        .build()
                }

                // Every command from a controller (UI, notification, headset) is a
                // key press for the sleep timer and idle poweroff.
                override fun onPlayerCommandRequest(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    playerCommand: Int,
                ): Int {
                    PowerMgmt.userActivity()
                    return super.onPlayerCommandRequest(session, controller, playerCommand)
                }

                override fun onMediaButtonEvent(
                    session: MediaSession,
                    controllerInfo: MediaSession.ControllerInfo,
                    intent: Intent,
                ): Boolean = headset.onMediaButton(session, controllerInfo, intent)

                // Rockbox's WPS A-B actions (ACTION_WPS_ABSETA_PREVDIR etc.).
                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: android.os.Bundle,
                ): ListenableFuture<SessionResult> {
                    when (customCommand.customAction) {
                        CMD_AB_SET_A -> player.setAbA()
                        CMD_AB_SET_B -> player.setAbB()
                        CMD_AB_RESET -> player.resetAb()
                        CMD_BOOKMARK_CREATE -> player.createBookmark(toFile = true)
                        CMD_BOOKMARK_PLAY -> args.getString(ARG_LINE)?.let { player.playBookmark(it) }
                        else -> return Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_NOT_SUPPORTED))
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }

                // Items arrive from controllers without their URI (it isn't sent
                // across); MainActivity puts it in requestMetadata.mediaUri.
                override fun onAddMediaItems(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    mediaItems: MutableList<MediaItem>,
                ): ListenableFuture<MutableList<MediaItem>> = Futures.immediateFuture(
                    // Only files and content documents: a controller from another app can't make
                    // Folkbox open a network address or any other kind of URI.
                    mediaItems.mapNotNull { item ->
                        val uri = item.localConfiguration?.uri ?: item.requestMetadata.mediaUri
                        if (uri == null || !playableScheme(uri.scheme)) null else item.buildUpon().setUri(uri).build()
                    }.toMutableList()
                )

                // A song chosen in the library comes as its ID alone, a spoken request as its words.
                override fun onSetMediaItems(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    mediaItems: MutableList<MediaItem>,
                    startIndex: Int,
                    startPositionMs: Long,
                ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
                    val one = mediaItems.singleOrNull()
                    val words = one?.requestMetadata?.searchQuery
                    if (one == null || (words == null && !BrowseId.isSong(one.mediaId))) {
                        return super.onSetMediaItems(mediaSession, controller, mediaItems, startIndex, startPositionMs)
                    }
                    PowerMgmt.userActivity()
                    if (words != null && words.isBlank() && player.mediaItemCount > 0) {
                        // "Play music": go on with what's there.
                        androidx.media3.common.util.Util.handlePlayButtonAction(player)
                        return Futures.immediateFailedFuture(UnsupportedOperationException("resumed"))
                    }
                    return future {
                        val (items, start) = (if (words != null) tree.spoken(words) else tree.queueFor(one.mediaId))
                            ?: throw IllegalArgumentException("nothing to play")
                        MediaSession.MediaItemsWithStartPosition(items, start, 0)
                    }
                }

                // For Android's media card after a restart. A play button finds the queue already in the player.
                override fun onPlaybackResumption(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo,
                ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = future {
                    val (items, index, position) = tree.saved() ?: throw UnsupportedOperationException("no saved queue")
                    MediaSession.MediaItemsWithStartPosition(items, index, position)
                }

                override fun onGetLibraryRoot(
                    session: MediaLibrarySession,
                    browser: MediaSession.ControllerInfo,
                    params: LibraryParams?,
                ): ListenableFuture<LibraryResult<MediaItem>> = Futures.immediateFuture(LibraryResult.ofItem(tree.root(), params))

                override fun onGetChildren(
                    session: MediaLibrarySession,
                    browser: MediaSession.ControllerInfo,
                    parentId: String,
                    page: Int,
                    pageSize: Int,
                    params: LibraryParams?,
                ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = future {
                    tree.children(parentId)?.let { LibraryResult.ofItemList(BrowseId.slice(it, page, pageSize), params) }
                        ?: LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE)
                }

                override fun onSearch(
                    session: MediaLibrarySession,
                    browser: MediaSession.ControllerInfo,
                    query: String,
                    params: LibraryParams?,
                ): ListenableFuture<LibraryResult<Void>> {
                    scope.launch { session.notifySearchResultChanged(browser, query, tree.search(query).size, params) }
                    return Futures.immediateFuture(LibraryResult.ofVoid())
                }

                override fun onGetSearchResult(
                    session: MediaLibrarySession,
                    browser: MediaSession.ControllerInfo,
                    query: String,
                    page: Int,
                    pageSize: Int,
                    params: LibraryParams?,
                ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = future {
                    LibraryResult.ofItemList(BrowseId.slice(tree.search(query), page, pageSize), params)
                }
            })
            .setSessionActivity(openApp)
            .build()
    }

    private fun <T> future(work: suspend () -> T): ListenableFuture<T> {
        val f = SettableFuture.create<T>()
        scope.launch {
            try { f.set(work()) } catch (e: Exception) { f.setException(e) }
        }
        return f
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = session

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == Intent.ACTION_MEDIA_BUTTON) {
            handler.removeCallbacks(keepPromise)
            handler.postDelayed(keepPromise, PROMISE_MS)
        }
        return super.onStartCommand(intent, flags, startId)
    }

    /**
     * Android ends an app whose service was started for playback and never came to the foreground. When a
     * play button started it but nothing plays (a phone call, the card is out), show that briefly.
     */
    private val keepPromise = Runnable {
        if (session?.player?.isPlaying != false) return@Runnable
        runCatching {
            val nm = getSystemService(android.app.NotificationManager::class.java)
            nm.createNotificationChannel(android.app.NotificationChannel(PROMISE_CHANNEL, getString(R.string.app_name),
                android.app.NotificationManager.IMPORTANCE_LOW))
            val n = android.app.Notification.Builder(this, PROMISE_CHANNEL)
                .setSmallIcon(R.drawable.media3_notification_small_icon).setContentTitle(getString(R.string.app_name)).build()
            androidx.core.app.ServiceCompat.startForeground(this, PROMISE_ID, n,
                if (android.os.Build.VERSION.SDK_INT >= 29) android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0)
            stopForeground(STOP_FOREGROUND_REMOVE)
        }.onFailure { android.util.Log.w("PlaybackService", "foreground for a play button failed", it) }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Swiping the app away keeps music playing, but not a paused player.
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    companion object {
        /** Android allows 10 s at most; a headset's presses are counted for up to 1.6 s first. */
        private const val PROMISE_MS = 4_000L
        private const val PROMISE_ID = 2001
        private const val PROMISE_CHANNEL = "resume"

        /** A-B repeat, for controllers: send these as custom session commands. The
         *  markers come back in the session extras (ms, -1 when unset). */
        const val CMD_AB_SET_A = "folkbox.AB_SET_A"
        const val CMD_AB_SET_B = "folkbox.AB_SET_B"
        const val CMD_AB_RESET = "folkbox.AB_RESET"
        const val EXTRA_AB_A = "folkbox.abA"
        const val EXTRA_AB_B = "folkbox.abB"

        /** Bookmarks: create one for the current playlist; play one (ARG_LINE). */
        const val CMD_BOOKMARK_CREATE = "folkbox.BOOKMARK_CREATE"
        const val CMD_BOOKMARK_PLAY = "folkbox.BOOKMARK_PLAY"
        const val ARG_LINE = "line"
        /** Sent to the app's controller: ARG_KIND (SlopPlayer.ASK_*), ARG_LINES; the
         *  answer comes back as ARG_CHOICE (1 = yes / bookmark index, -1 = no). */
        const val CMD_ASK = "folkbox.ASK"
        const val ARG_KIND = "kind"
        const val ARG_LINES = "lines"
        const val ARG_CHOICE = "choice"
    }

    override fun onDestroy() {
        handler.removeCallbacks(keepPromise)
        scope.cancel()
        headset.release()
        battery?.stop()
        battery = null
        Talk.shutdown()
        power?.let { PowerMgmt.detach(it) }
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }
}

/** The URI schemes a media controller may add to the queue: files and content documents. */
fun playableScheme(scheme: String?): Boolean = scheme?.lowercase() in setOf("content", "file")
