package com.jetoh.trackdeck.core.domain.sets

import com.jetoh.trackdeck.core.domain.library.Track
import kotlin.time.Instant

/** A set's identity: a random UUID. */
@JvmInline
value class SetId(
    val value: String,
)

/** A named, ordered list of tracks: one show or rehearsal (scope §5; spec 005). */
data class TrackSet(
    val id: SetId,
    val name: String,
    val createdAt: Instant,
    val updatedAt: Instant,
)

/**
 * One row of a set. [position] only orders the rows: removing a track leaves a gap, so Undo can put it back
 * where it was (spec 005, AC-8). The number shown is the row's place in the list.
 */
data class SetEntry(
    val track: Track,
    val position: Int,
)

/** A set with its tracks in order: what the main screen shows (AC-11). */
data class SetDetail(
    val set: TrackSet,
    val entries: List<SetEntry>,
) {
    /** The set's running time: every track's length, flagged ones included (AC-14). */
    val totalMs: Long get() = entries.sumOf { it.track.durationMs }
}

/** One set in the list of sets (AC-5). */
data class SetSummary(
    val set: TrackSet,
    val trackCount: Int,
    val totalMs: Long,
    val active: Boolean,
)
