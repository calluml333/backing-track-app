package com.jetoh.trackdeck.core.domain.library

import kotlin.time.Instant

/** A track's identity: a random UUID, also the base of its private file name (ADR-0006). */
@JvmInline
value class TrackId(
    val value: String,
)

/**
 * A tile colour. Stored by name, never as a hex value, so each edition draws [DEFAULT] in its own shade
 * (deep amber in Lite, deep violet in Pro; spec 002, AC-12a). Spec 003 adds the rest of the palette.
 */
enum class TileColour { DEFAULT, }

/**
 * A backing track in the library (scope §5, plus [sizeBytes] and [contentHash] from spec 002).
 *
 * @property fileName the private copy's name inside the tracks folder, for example `3f2a….flac`.
 * @property originalName the picked file's display name, kept for messages such as the duplicate question.
 * @property sizeBytes the private copy's size at import; the health check compares against it (AC-13).
 * @property contentHash SHA-256 of the file's bytes, lower-case hex; finds duplicates (AC-4c).
 */
data class Track(
    val id: TrackId,
    val title: String,
    val fileName: String,
    val originalName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val contentHash: String,
    val importedAt: Instant,
    val trimStartMs: Long = 0,
    val trimEndMs: Long? = null,
    val colour: TileColour = TileColour.DEFAULT,
    val note: String? = null,
)

/** The result of the startup health check for one track (LIB-7). Held in memory, never stored. */
enum class TrackHealth { CHECKING, OK, MISSING, DAMAGED }

/** Why a picked file wasn't imported, each shown to the user as a plain-language reason (AC-4). */
enum class ImportFailureReason { UNSUPPORTED_FORMAT, DAMAGED, NO_SPACE, UNREADABLE }
