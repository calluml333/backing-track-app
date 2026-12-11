package com.jetoh.trackdeck.core.domain.library

/** What deleting a track did. */
sealed interface DeleteResult {
    /** The track is gone. [title] is for the "Deleted …" message. */
    data class Deleted(
        val title: String,
    ) : DeleteResult

    /** The track was already gone. */
    data object NotFound : DeleteResult
}

/**
 * Deletes a track (spec 003, LIB-6; ADR-0006, *Deleting a track*).
 *
 * The row goes first, then the private file. That's the mirror of import, which writes the file first: a track
 * is never in the library without its file because of a delete (AC-16). A file that's already missing, or that
 * can't be deleted, doesn't stop the delete: no track refers to it any more, so the startup cleanup
 * ([CleanUpTrackFiles]) removes it. The original picked file is never touched.
 */
class DeleteTrack(
    private val tracks: TrackRepository,
    private val files: TrackFileStore,
    private val usage: TrackUsage,
) {
    /** The sets the confirmation must name (AC-14). Empty until sets exist (spec 005). */
    suspend fun setsContaining(id: TrackId): List<String> = usage.setsContaining(id)

    suspend operator fun invoke(id: TrackId): DeleteResult {
        val track = tracks.delete(id) ?: return DeleteResult.NotFound
        // Best effort: a leftover file is removed by the startup cleanup (AC-16, AC-17).
        runCatchingNonCancellation { files.delete(track.fileName) }
        return DeleteResult.Deleted(track.title)
    }
}
