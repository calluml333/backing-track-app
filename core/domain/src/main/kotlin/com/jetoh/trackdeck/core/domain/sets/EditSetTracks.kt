package com.jetoh.trackdeck.core.domain.sets

import com.jetoh.trackdeck.core.domain.library.TrackId
import kotlin.coroutines.cancellation.CancellationException

/**
 * Adding tracks to a set, removing them, and Undo (spec 005, SET-2, SET-4; AC-6 to AC-8). Each is saved straight
 * away (SET-7). None of them touches playback (AC-18).
 */
class EditSetTracks(
    private val sets: SetRepository,
) {
    /** Adds tracks to the end of the set, in this order; any already in it are skipped (AC-6, AC-7). */
    suspend fun add(
        set: SetId,
        tracks: List<TrackId>,
    ): TrackEdit = saving { sets.addTracks(set, tracks).let { TrackEdit.Done } }

    /** Removes a track; [TrackEdit.Removed] carries what Undo needs (AC-8). */
    suspend fun remove(
        set: SetId,
        track: TrackId,
    ): TrackEdit =
        saving {
            sets.removeTrack(set, track)?.let { TrackEdit.Removed(Removal(set, track, it)) } ?: TrackEdit.Done
        }

    /** Puts a removed track back where it was (AC-8). */
    suspend fun undo(removal: Removal): TrackEdit =
        saving { sets.restoreTrack(removal.set, removal.track, removal.position).let { TrackEdit.Done } }

    // Any storage error becomes "Couldn't save the change"; the screen shows what's stored (spec edge cases).
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private inline fun saving(write: () -> TrackEdit): TrackEdit =
        try {
            write()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failed: Exception) {
            TrackEdit.Failed
        }
}

/** A track taken out of a set, and where it was, for Undo. */
data class Removal(
    val set: SetId,
    val track: TrackId,
    val position: Int,
)

sealed interface TrackEdit {
    data object Done : TrackEdit

    data class Removed(
        val undo: Removal,
    ) : TrackEdit

    /** "Couldn't save the change." */
    data object Failed : TrackEdit
}
