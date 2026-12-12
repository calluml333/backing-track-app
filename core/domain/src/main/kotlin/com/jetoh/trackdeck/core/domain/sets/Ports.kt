package com.jetoh.trackdeck.core.domain.sets

import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.library.TrackUsage
import kotlinx.coroutines.flow.Flow

/**
 * Where sets are kept (a port; spec 005). Every write is saved the moment it's made (SET-7), and a failed write
 * throws. It also answers which sets a track is in, for deleting a track (spec 003, AC-14).
 */
interface SetRepository : TrackUsage {
    fun observeSummaries(): Flow<List<SetSummary>>

    /** The active set with its tracks, live; `null` when no set is active (AC-11, AC-12). */
    fun observeActive(): Flow<SetDetail?>

    suspend fun all(): List<TrackSet>

    suspend fun create(set: TrackSet)

    suspend fun rename(
        id: SetId,
        name: String,
    )

    /** Makes [to] with [from]'s tracks in the same order, in one transaction (AC-3). */
    suspend fun duplicate(
        from: SetId,
        to: TrackSet,
    )

    /** Deletes the set and its rows; the tracks stay. If it was active, no set is (AC-4). */
    suspend fun delete(id: SetId)

    /** Adds [tracks] to the end, in order, skipping any already in the set (AC-6, AC-7). */
    suspend fun addTracks(
        id: SetId,
        tracks: List<TrackId>,
    )

    /** Removes the track; returns its position, for Undo, or `null` if it wasn't there (AC-8). */
    suspend fun removeTrack(
        id: SetId,
        track: TrackId,
    ): Int?

    /** Puts a removed track back at [position] (AC-8). */
    suspend fun restoreTrack(
        id: SetId,
        track: TrackId,
        position: Int,
    )

    /** The active set, remembered across restarts (AC-13); `null` for none. */
    suspend fun setActive(id: SetId?)
}

/** Makes new set ids. The app uses random UUIDs; tests use a fixed sequence. */
fun interface SetIdGenerator {
    fun newId(): SetId
}
