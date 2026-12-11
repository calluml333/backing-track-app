package com.jetoh.trackdeck.core.domain.library

/** What deleting a track did. */
sealed interface DeleteResult {
    /** The track is gone. [title] is for the "Deleted …" message. */
    data class Deleted(
        val title: String,
    ) : DeleteResult

    /** The track was already gone. */
    data object NotFound : DeleteResult

    /** The track is playing or paused, so it stays: "Stop the track before deleting it" (spec 004, AC-24). */
    data object InUse : DeleteResult
}

/**
 * Deletes a track (spec 003, LIB-6; ADR-0006, *Deleting a track*).
 *
 * The row goes first, then the private file. That's the mirror of import, which writes the file first: a track
 * is never in the library without its file because of a delete (AC-16). A file that's already missing, or that
 * can't be deleted, doesn't stop the delete: no track refers to it any more, so the startup cleanup
 * ([CleanUpTrackFiles]) removes it. The original picked file is never touched.
 *
 * A track that's playing or paused is never deleted; a loaded one that's silent is unloaded first (spec 004,
 * AC-24).
 */
class DeleteTrack(
    private val tracks: TrackRepository,
    private val files: TrackFileStore,
    private val playback: TrackInPlayback,
    private val usage: TrackUsage,
) {
    /** The sets the confirmation must name (AC-14). Empty until sets exist (spec 005). */
    suspend fun setsContaining(id: TrackId): List<String> = usage.setsContaining(id)

    suspend operator fun invoke(id: TrackId): DeleteResult {
        if (playback.isBusy(id)) return DeleteResult.InUse
        playback.release(id)
        val track = tracks.delete(id)
        // Best effort: a leftover file is removed by the startup cleanup (AC-16, AC-17).
        track?.let { runCatchingNonCancellation { files.delete(it.fileName) } }
        return track?.let { DeleteResult.Deleted(it.title) } ?: DeleteResult.NotFound
    }
}
