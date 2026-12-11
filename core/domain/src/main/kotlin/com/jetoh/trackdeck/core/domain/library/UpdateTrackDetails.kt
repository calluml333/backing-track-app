package com.jetoh.trackdeck.core.domain.library

/** What saving a track's details did. */
sealed interface UpdateResult {
    data object Saved : UpdateResult

    /** The title was blank once cleaned. Nothing was written (spec 003, AC-3). */
    data object InvalidTitle : UpdateResult

    /** The track is no longer in the library. */
    data object NotFound : UpdateResult
}

/**
 * Saves what the edit screen changes: title, tile colour and note (spec 003, LIB-5). The text is cleaned first
 * ([cleanTitle], [cleanNote]), then all three fields are written together, so nothing is half-saved (AC-11).
 * Storage errors are thrown to the caller, which keeps the edits on screen (AC-12).
 */
class UpdateTrackDetails(
    private val tracks: TrackRepository,
) {
    suspend operator fun invoke(
        id: TrackId,
        title: String,
        colour: TileColour,
        note: String?,
    ): UpdateResult {
        val cleanTitle = cleanTitle(title) ?: return UpdateResult.InvalidTitle
        val saved = tracks.updateDetails(id, cleanTitle, colour, cleanNote(note))
        return if (saved) UpdateResult.Saved else UpdateResult.NotFound
    }
}
