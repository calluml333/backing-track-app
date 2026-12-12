package com.jetoh.trackdeck.core.domain.sets

import com.jetoh.trackdeck.core.domain.library.LibraryHealthMonitor
import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.playback.Cursor
import com.jetoh.trackdeck.core.domain.playback.PlaybackCursor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first

/**
 * Next and Previous through the active set (PLAY-3; spec 005, AC-19 to AC-22). They count from Up next, or the
 * loaded track, and **tap** the track they land on: when nothing is playing that loads it, silent; during a song
 * it becomes Up next. So they never interrupt a song. Flagged tracks are stepped over, and named.
 */
class StepThroughSet(
    private val sets: SetRepository,
    private val health: LibraryHealthMonitor,
    private val player: PlaybackCursor,
) : SetStepper {
    override val steps: Flow<Steps> =
        combine(sets.observeActive(), player.cursorChanges, health.health) { set, cursor, health ->
            Steps(
                canGoBack = target(set, cursor, health, forward = false) != null,
                canGoForward = target(set, cursor, health, forward = true) != null,
            )
        }.distinctUntilChanged()

    override suspend fun next(): Step = step(forward = true)

    override suspend fun previous(): Step = step(forward = false)

    private suspend fun step(forward: Boolean): Step {
        val set = sets.observeActive().first()
        val cursor = player.cursor()
        val target = target(set, cursor, health.health.value, forward) ?: return Step.Nowhere
        if (cursor.playing && target.id == cursor.loaded) {
            // Back onto the song that's playing: nothing is Up next any more.
            player.cancelUpNext()
        } else {
            player.tap(target.id)
        }
        return Step.Moved(target.title, target.skipped)
    }

    private fun target(
        set: SetDetail?,
        cursor: Cursor,
        health: Map<TrackId, TrackHealth>,
        forward: Boolean,
    ): Target? {
        val entries = set?.entries.orEmpty()
        val from = entries.indexOfFirst { it.track.id == cursor.reference }
        // Outside the set, or nothing loaded: both buttons start from the top (AC-22).
        val order =
            when {
                from < 0 -> entries
                forward -> entries.drop(from + 1)
                else -> entries.take(from).asReversed()
            }
        val skipped = mutableListOf<SkippedTrack>()
        val hit =
            order.firstOrNull { entry ->
                val flag = health[entry.track.id]?.takeIf { it == TrackHealth.MISSING || it == TrackHealth.DAMAGED }
                if (flag != null) skipped += SkippedTrack(entry.track.title, flag)
                flag == null
            }
        return hit?.let { Target(it.track.id, it.track.title, skipped) }
    }

    private data class Target(
        val id: TrackId,
        val title: String,
        val skipped: List<SkippedTrack>,
    )
}

/** Next and Previous through the active set, as the player bar sees them (a port). */
interface SetStepper {
    /** Whether each button has somewhere to go, for enabling them (AC-22). */
    val steps: Flow<Steps>

    suspend fun next(): Step

    suspend fun previous(): Step
}

/** A flagged track that Next or Previous stepped over: "Skipped “…”: file missing" (AC-22). */
data class SkippedTrack(
    val title: String,
    val health: TrackHealth,
)

/** Whether Previous and Next have somewhere to go. */
data class Steps(
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
)

/** What a press of Next or Previous did. */
sealed interface Step {
    /** Loaded or cued [title]; [skipped] are the flagged tracks stepped over on the way. */
    data class Moved(
        val title: String,
        val skipped: List<SkippedTrack>,
    ) : Step

    /** At the end of the set, or no set: nothing happens. */
    data object Nowhere : Step
}
