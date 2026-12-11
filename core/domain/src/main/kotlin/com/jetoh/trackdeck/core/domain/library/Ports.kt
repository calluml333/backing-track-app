package com.jetoh.trackdeck.core.domain.library

import kotlinx.coroutines.flow.Flow

// Ports: what the library rules need from the outside world. Adapters live in :core:data and :core:playback
// (ADR-0006). Every method that touches storage suspends; adapters choose the background dispatcher (LIVE-5).

/** A picked file, as the system picker gave it (a `content://` URI on Android). Opaque to the domain. */
@JvmInline
value class SourceRef(
    val value: String,
)

/** What the picker's provider says about a source. [sizeBytes] is `null` when the provider doesn't know. */
data class SourceInfo(
    val displayName: String,
    val sizeBytes: Long?,
)

/** Reads facts about picked files. */
fun interface SourceFiles {
    /** Returns `null` when the source can't be read at all (permission revoked, provider gone). */
    suspend fun describe(source: SourceRef): SourceInfo?
}

/** A file copied into private storage but not yet visible as a track's file (a `.part` file). */
data class StagedFile(
    val fileName: String,
    val sizeBytes: Long,
    val sha256: String,
)

/** The result of copying a source into private storage. */
sealed interface StageResult {
    data class Staged(
        val file: StagedFile,
    ) : StageResult

    /** The source couldn't be read during the copy. Nothing is left behind. */
    data object Unreadable : StageResult

    /** The device ran out of space during the copy. Nothing is left behind. */
    data object NoSpace : StageResult
}

/** The size of a track's private file, if it exists. */
data class FileStat(
    val sizeBytes: Long,
)

/** Private track storage: `tracks/` inside the app's own files (LIB-2). */
interface TrackFileStore {
    /** Streams [source] into a staged copy named after [fileName], hashing it on the way (AC-4c). */
    suspend fun stage(
        source: SourceRef,
        fileName: String,
    ): StageResult

    /** Makes a staged copy the track's file, atomically. */
    suspend fun commit(staged: StagedFile)

    /** Deletes a staged copy. Safe to call more than once. */
    suspend fun discard(staged: StagedFile)

    /** The path an [AudioProbe] can open, for a staged or committed file. */
    fun pathOf(fileName: String): String

    /** The track file's size, or `null` if it doesn't exist. */
    suspend fun stat(fileName: String): FileStat?

    /** Deletes every staged copy, and every file not named in [keep] (AC-6). */
    suspend fun cleanUp(keep: Set<String>)

    /** Deletes a track's file. A file that doesn't exist is not an error (spec 003, AC-17). */
    suspend fun delete(fileName: String)
}

/** Free space. */
fun interface StorageSpace {
    /** Whether [bytes] more would fit, or `null` if Android can't tell in advance. */
    suspend fun canFit(bytes: Long): Boolean?
}

/** What reading a file as audio found. */
sealed interface ProbeResult {
    data class Audio(
        val durationMs: Long,
    ) : ProbeResult

    /** Not audio, or audio in a format the player doesn't support. */
    data object Unsupported : ProbeResult

    /** Looks like a supported format, but can't be read through. */
    data object Damaged : ProbeResult
}

/** Reads a file the way the player will (Media3; ADR-0006). */
fun interface AudioProbe {
    suspend fun probe(path: String): ProbeResult
}

/** The library's tracks. */
interface TrackRepository {
    fun observeAll(): Flow<List<Track>>

    suspend fun all(): List<Track>

    suspend fun insert(track: Track)

    /** A track whose file has this SHA-256, if any. */
    suspend fun findByHash(sha256: String): Track?

    /** The track with this id, if it's in the library. */
    suspend fun find(id: TrackId): Track?

    /**
     * Saves a track's title, colour, text colour and note together, in one write (spec 003, AC-11). Returns
     * `false` if there's no such track.
     */
    suspend fun updateDetails(
        id: TrackId,
        title: String,
        colour: TileColour,
        textColour: TileText?,
        note: String?,
    ): Boolean

    /** Removes a track from the library and returns it, or `null` if there was no such track (spec 003, AC-15). */
    suspend fun delete(id: TrackId): Track?
}

/**
 * What the player knows about a track, for deleting it (spec 004, AC-24). Implemented by the player, so delete
 * doesn't depend on the whole of it.
 */
interface TrackInPlayback {
    /** Playing or paused: deleting it would stop a song. */
    fun isBusy(id: TrackId): Boolean

    /** Unloads the track, or drops it from Up next, so it can be deleted. */
    fun release(id: TrackId)
}

/**
 * Which sets use a track, for the delete confirmation (spec 003, AC-14). Sets arrive in spec 005; until then
 * the adapter always answers "none".
 */
fun interface TrackUsage {
    /** The names of the sets this track is in, in display order. */
    suspend fun setsContaining(id: TrackId): List<String>
}
