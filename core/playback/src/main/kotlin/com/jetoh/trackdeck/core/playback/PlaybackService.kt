package com.jetoh.trackdeck.core.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommands
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Shows the app's one player to Android (spec 004, LIVE-1; ADR-0008). Media3 moves this service to the
 * foreground while playing, with the media notification, so the OS doesn't stop it with the screen off or in
 * another app (AC-12). Outside controls can only play and pause ([OUTSIDE_COMMANDS], AC-18).
 */
@AndroidEntryPoint
class PlaybackService : MediaSessionService() {
    @Inject
    lateinit var engine: Media3PlaybackEngine

    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val builder = MediaSession.Builder(this, OutsidePlayer(engine.player)).setCallback(OnlyPlayPause)
        openApp()?.let { builder.setSessionActivity(it) }
        // Hand the session to the service now. Media3 only puts a service it manages in the foreground, with a
        // notification, and otherwise waits for another app to connect (found on the tablet in T5; AC-12).
        session = builder.build().also { addSession(it) }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /** Swiped away from recent apps: a song carries on; otherwise the service goes (AC-12, AC-14). */
    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!engine.player.playWhenReady) stopSelf()
    }

    override fun onDestroy() {
        // The player belongs to the app, not the service: only the session goes.
        session?.release()
        session = null
        super.onDestroy()
    }

    /** Tapping the notification opens TrackDeck, whichever edition this is (AC-13). */
    private fun openApp(): PendingIntent? =
        packageManager.getLaunchIntentForPackage(packageName)?.let {
            PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }

    /** Every outside controller gets play/pause and nothing else (AC-18). */
    private object OnlyPlayPause : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult =
            MediaSession.ConnectionResult.accept(SessionCommands.EMPTY, outsideCommands())
    }
}

/** [OUTSIDE_COMMANDS] for Media3. Spelt out, because Android Lint checks each is a real command. */
@OptIn(UnstableApi::class) // Player.Commands.Builder is Media3 @UnstableApi (CLAUDE.md).
private fun outsideCommands(): Player.Commands =
    Player.Commands
        .Builder()
        .add(Player.COMMAND_PLAY_PAUSE)
        .add(Player.COMMAND_GET_CURRENT_MEDIA_ITEM)
        .add(Player.COMMAND_GET_TIMELINE)
        .add(Player.COMMAND_GET_METADATA)
        .build()
        .also { commands -> check(OUTSIDE_COMMANDS.all { commands.contains(it) }) }

/**
 * The player as outside controls see it: a second guard, so a stop, skip or seek that gets through is ignored
 * (AC-18). The app itself drives the real player directly.
 */
@OptIn(UnstableApi::class) // ForwardingPlayer is Media3 @UnstableApi (CLAUDE.md).
private class OutsidePlayer(
    player: Player,
) : ForwardingPlayer(player) {
    override fun getAvailableCommands(): Player.Commands = outsideCommands()

    override fun isCommandAvailable(command: Int): Boolean = isAllowedFromOutside(command)

    override fun stop() = Unit

    override fun seekToNext() = Unit

    override fun seekToPrevious() = Unit

    override fun seekToNextMediaItem() = Unit

    override fun seekToPreviousMediaItem() = Unit

    override fun seekForward() = Unit

    override fun seekBack() = Unit

    override fun seekTo(positionMs: Long) = Unit

    override fun seekTo(
        mediaItemIndex: Int,
        positionMs: Long,
    ) = Unit
}
