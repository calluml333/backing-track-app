package com.jetoh.trackdeck.core.domain.playback

import kotlinx.coroutines.flow.StateFlow

/** What the audio engine is doing. */
enum class EnginePhase {
    /** Nothing loaded. */
    EMPTY,

    /** Loaded and silent: ready to play at once (spec 004, AC-1, AC-8). */
    READY,
    PLAYING,
    PAUSED,
}

/** The engine's live state, read by the [Player]. Positions are in milliseconds. */
data class EngineState(
    val phase: EnginePhase = EnginePhase.EMPTY,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
)

/** Things that happen to the engine on their own, rather than because the [Player] asked. */
enum class EngineEvent {
    /** The track played to its end (spec 004, AC-7). */
    ENDED,

    /** The file couldn't be read, before or during playback (AC-23). The engine is left silent. */
    FAILED,
}

/**
 * The audio engine: a port, so the rules in [Player] are tested without Android (ADR-0006, ADR-0008). Media3
 * implements it on Android; AVFoundation can on iOS. Every call is made on the main thread, and returns at
 * once: the engine does its work on its own thread, so nothing here blocks the screen (LIVE-5).
 */
interface PlaybackEngine {
    val state: StateFlow<EngineState>

    /** Receives [EngineEvent]s, on the main thread. Set once, by the [Player]. */
    fun setEventListener(listener: (EngineEvent) -> Unit)

    /**
     * Opens the file at [path] and gets it ready to play, at 0:00, without sound (AC-1). [title] is what the
     * notification and the lock screen show (AC-12).
     */
    fun load(
        path: String,
        title: String,
    )

    fun play()

    fun pause()

    /** Silences the track and returns to 0:00, keeping it loaded (AC-6). */
    fun stop()

    fun seekTo(positionMs: Long)

    /** Lets go of the loaded file. */
    fun unload()
}
