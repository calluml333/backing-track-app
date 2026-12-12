package com.jetoh.trackdeck.core.domain.playback

import com.jetoh.trackdeck.core.domain.library.LibraryHealthMonitor
import com.jetoh.trackdeck.core.domain.library.Track
import com.jetoh.trackdeck.core.domain.library.TrackFileStore
import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.library.TrackInPlayback
import com.jetoh.trackdeck.core.domain.library.TrackRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the player bar shows as the status, with an icon and a word (spec 004, AC-9). */
enum class PlayerStatus { READY, PLAYING, PAUSED, STOPPED }

/** Why the player bar shows a problem. */
sealed interface PlayerProblem {
    /** The file failed to read, before or during playback (AC-23). */
    data class PlaybackFailed(
        val title: String,
    ) : PlayerProblem
}

/** What the player bar shows (spec 004). Positions are in milliseconds. */
data class PlayerState(
    /** The loaded track, as it is now in the library, so a rename shows at once (AC-24). */
    val loaded: Track? = null,
    val status: PlayerStatus = PlayerStatus.READY,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    /** The track tapped while another was playing (AC-3). */
    val upNext: Track? = null,
    val problem: PlayerProblem? = null,
)

/** What a tap on a track did (AC-1 to AC-3, AC-22). */
sealed interface TapResult {
    /** Loaded, ready and silent. */
    data object Loaded : TapResult

    /** Something is playing, so the track is Up next. */
    data object Cued : TapResult

    /** It was already loaded or Up next, or it's gone. */
    data object Unchanged : TapResult

    /** Flagged "File missing" or "File damaged" by the startup check, so it can't play. */
    data class Refused(
        val title: String,
        val health: TrackHealth,
    ) : TapResult
}

/** Loads a tapped track: the library's view of the [Player] (spec 004, AC-1 to AC-3, AC-22). */
fun interface TrackLoader {
    suspend fun tap(id: TrackId): TapResult
}

/**
 * The player's rules (spec 004, PLAY-2 to PLAY-5): a tap loads, or cues while playing; nothing plays without
 * Play; Stop and the end go back to 0:00 and load Up next; a failure stops cleanly. One for the whole app,
 * driving a [PlaybackEngine]. Its methods are called on the main thread.
 *
 * @param scope where the player reacts to the engine's events: the app's lifetime.
 */
class Player(
    private val engine: PlaybackEngine,
    private val tracks: TrackRepository,
    private val health: LibraryHealthMonitor,
    private val files: TrackFileStore,
    private val scope: CoroutineScope,
) : TrackInPlayback,
    PlaybackCursor,
    PlayerControls {
    private val session = MutableStateFlow(Session())

    init {
        engine.setEventListener { event ->
            when (event) {
                EngineEvent.ENDED -> {
                    engine.stop()
                    scope.launch { finish() }
                }

                EngineEvent.FAILED -> {
                    session.update { it.copy(stopped = true, failed = true) }
                }
            }
        }
    }

    override val state: Flow<PlayerState> =
        combine(session, engine.state, tracks.observeAll()) { session, engine, library ->
            val loaded = library.firstOrNull { it.id == session.loaded }
            PlayerState(
                loaded = loaded,
                status = session.status(engine.phase),
                positionMs = engine.positionMs,
                durationMs = engine.durationMs.takeIf { it > 0 } ?: loaded?.durationMs ?: 0,
                // A track deleted while it was Up next simply drops out (AC-24).
                upNext = library.firstOrNull { it.id == session.upNext },
                problem = loaded?.takeIf { session.failed }?.let { PlayerProblem.PlaybackFailed(it.title) },
            )
        }

    override fun cursor(): Cursor = session.value.cursor(engine.state.value.phase)

    override val cursorChanges: Flow<Cursor> =
        combine(session, engine.state) { session, engine -> session.cursor(engine.phase) }.distinctUntilChanged()

    override fun cancelUpNext() = session.update { it.copy(upNext = null) }

    /** A tap on a track in the library (AC-1 to AC-3, AC-22). */
    override suspend fun tap(id: TrackId): TapResult {
        val current = session.value
        val track = tracks.find(id)
        val flag = health.health.value[id]?.takeIf { it == TrackHealth.MISSING || it == TrackHealth.DAMAGED }
        return when {
            track == null || id == current.loaded || id == current.upNext -> TapResult.Unchanged
            flag != null -> TapResult.Refused(track.title, flag)
            isPlaying -> TapResult.Cued.also { session.update { it.copy(upNext = id) } }
            else -> TapResult.Loaded.also { load(track) }
        }
    }

    override fun play() {
        if (session.value.loaded == null) return
        session.update { it.copy(stopped = false, failed = false) }
        engine.play()
    }

    override fun pause() = engine.pause()

    /** Back to 0:00, still loaded; Up next, if any, takes its place (AC-3, AC-6). */
    override suspend fun stop() {
        if (session.value.loaded == null) return
        engine.stop()
        finish()
    }

    override fun seekTo(positionMs: Long) {
        val duration = engine.state.value.durationMs
        engine.seekTo(if (duration > 0) positionMs.coerceIn(0, duration) else positionMs.coerceAtLeast(0))
    }

    /** Playing or paused: it can't be deleted mid-song (AC-24). */
    override fun isBusy(id: TrackId): Boolean =
        session.value.loaded == id && engine.state.value.phase in setOf(EnginePhase.PLAYING, EnginePhase.PAUSED)

    /** Unloads [id], or drops it from Up next, before it's deleted (AC-24). */
    override fun release(id: TrackId) {
        val current = session.value
        if (current.loaded == id) {
            engine.unload()
            session.value = Session(upNext = current.upNext)
        } else if (current.upNext == id) {
            session.update { it.copy(upNext = null) }
        }
    }

    private val isPlaying get() = engine.state.value.phase == EnginePhase.PLAYING

    private fun load(track: Track) {
        engine.load(files.pathOf(track.fileName), track.title)
        session.value = Session(loaded = track.id)
    }

    /** After Stop or the end: Up next is loaded, ready and silent; otherwise the track shows as Stopped. */
    private suspend fun finish() {
        val next = session.value.upNext?.let { tracks.find(it) }
        val playable =
            next != null && health.health.value[next.id].let { it != TrackHealth.MISSING && it != TrackHealth.DAMAGED }
        if (next != null && playable) {
            load(next)
        } else {
            session.update { it.copy(upNext = null, stopped = true) }
        }
    }
}

/** What the player itself remembers; the rest comes from the engine and the library. */
private data class Session(
    val loaded: TrackId? = null,
    val upNext: TrackId? = null,
    /** Stopped, or played to the end, since it was loaded (AC-9: "Stopped", not "Ready"). */
    val stopped: Boolean = false,
    val failed: Boolean = false,
) {
    fun cursor(phase: EnginePhase) =
        Cursor(
            loaded = loaded,
            upNext = upNext,
            playing = phase == EnginePhase.PLAYING,
            paused = phase == EnginePhase.PAUSED,
        )

    fun status(phase: EnginePhase): PlayerStatus =
        when {
            phase == EnginePhase.PLAYING -> PlayerStatus.PLAYING
            phase == EnginePhase.PAUSED -> PlayerStatus.PAUSED
            stopped -> PlayerStatus.STOPPED
            else -> PlayerStatus.READY
        }
}
