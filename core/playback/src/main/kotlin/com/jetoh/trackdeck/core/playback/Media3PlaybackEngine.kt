package com.jetoh.trackdeck.core.playback

import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.jetoh.trackdeck.core.domain.playback.EngineEvent
import com.jetoh.trackdeck.core.domain.playback.EnginePhase
import com.jetoh.trackdeck.core.domain.playback.EngineState
import com.jetoh.trackdeck.core.domain.playback.PlaybackEngine
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The app's one audio engine: a Media3 `ExoPlayer` behind the domain's [PlaybackEngine] port (spec 004;
 * ADR-0008). It's built for the stage:
 * - **audio focus is ignored**, so other apps, notifications and calls never pause or lower it (AC-16);
 * - **unplugging doesn't pause** it (AC-17);
 * - it holds a **wake lock** while playing, so the screen can turn off (AC-12);
 * - loading **prepares** the file, so Play only has to start the sound (AC-8).
 *
 * Every call is on the main thread, as `ExoPlayer` requires; it decodes and plays on its own thread, so work on
 * the screen never touches the audio (LIVE-5). The [PlaybackService] shows the same player to Android.
 */
@Singleton
class Media3PlaybackEngine
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : PlaybackEngine {
        private val mutableState = MutableStateFlow(EngineState())
        override val state: StateFlow<EngineState> = mutableState.asStateFlow()
        private var listener: (EngineEvent) -> Unit = {}
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private var ticker: Job? = null

        /** Built on first use, on the main thread. The service and the device tests reach it here. */
        internal val player: ExoPlayer by lazy { buildPlayer().also { it.addListener(events) } }

        override fun setEventListener(listener: (EngineEvent) -> Unit) {
            this.listener = listener
        }

        override fun load(path: String) {
            startService()
            player.setMediaItem(MediaItem.fromUri(File(path).toURI().toString()))
            player.playWhenReady = false
            player.prepare()
            publish(EnginePhase.READY)
        }

        override fun play() {
            if (player.mediaItemCount == 0) return
            startService()
            // After a failure the player is idle: get it ready again first.
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            player.play()
            publish(EnginePhase.PLAYING)
            tick()
        }

        override fun pause() {
            player.pause()
            publish(EnginePhase.PAUSED)
        }

        /** Pause and back to 0:00. Not `ExoPlayer.stop()`, which lets go of the file and would make Play slow. */
        override fun stop() {
            player.pause()
            player.seekTo(0)
            publish(EnginePhase.READY)
        }

        override fun seekTo(positionMs: Long) {
            player.seekTo(positionMs)
            publish(mutableState.value.phase)
        }

        override fun unload() {
            player.pause()
            player.clearMediaItems()
            mutableState.value = EngineState()
        }

        @OptIn(UnstableApi::class) // setWakeMode and the unplug switch are Media3 @UnstableApi (CLAUDE.md).
        private fun buildPlayer(): ExoPlayer =
            ExoPlayer
                .Builder(context)
                .setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .build(),
                    // handleAudioFocus = false: never paused or lowered by other sounds (LIVE-3; ADR-0008).
                    false,
                ).setHandleAudioBecomingNoisy(false) // LIVE-4: unplugging doesn't pause.
                .setWakeMode(C.WAKE_MODE_LOCAL)
                .build()

        private val events =
            object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    publish(mutableState.value.phase)
                    if (playbackState == Player.STATE_ENDED) {
                        publish(EnginePhase.READY)
                        listener(EngineEvent.ENDED)
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    player.pause()
                    publish(EnginePhase.READY)
                    listener(EngineEvent.FAILED)
                }

                // The notification, lock screen or headphones can play and pause too (AC-18).
                override fun onPlayWhenReadyChanged(
                    playWhenReady: Boolean,
                    reason: Int,
                ) {
                    val phase = mutableState.value.phase
                    when {
                        playWhenReady && (phase == EnginePhase.READY || phase == EnginePhase.PAUSED) -> {
                            publish(EnginePhase.PLAYING)
                            tick()
                        }

                        !playWhenReady && phase == EnginePhase.PLAYING -> {
                            publish(EnginePhase.PAUSED)
                        }
                    }
                }
            }

        private fun publish(phase: EnginePhase) {
            mutableState.update {
                EngineState(
                    phase = phase,
                    positionMs = player.currentPosition.coerceAtLeast(0),
                    durationMs = player.duration.takeIf { it != C.TIME_UNSET } ?: 0,
                )
            }
        }

        /** The position, 10 times a second while playing (AC-10). */
        private fun tick() {
            if (ticker?.isActive == true) return
            ticker =
                scope.launch {
                    while (isActive && mutableState.value.phase == EnginePhase.PLAYING) {
                        publish(EnginePhase.PLAYING)
                        delay(TICK_MS)
                    }
                }
        }

        /** Starts the service while the app is in front, so Android lets it go to the foreground when playing. */
        private fun startService() {
            context.startService(Intent(context, PlaybackService::class.java))
        }

        private companion object {
            const val TICK_MS = 100L
        }
    }
