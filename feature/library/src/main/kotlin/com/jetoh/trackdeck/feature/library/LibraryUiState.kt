package com.jetoh.trackdeck.feature.library

import com.jetoh.trackdeck.core.domain.library.ImportState
import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.library.TrackId

/** One row of the library list: what the screen shows for a track. */
data class TrackRow(
    val id: TrackId,
    val title: String,
    /** Already formatted, `m:ss` or `h:mm:ss`, the same on every device (AC-11). */
    val duration: String,
    val colour: TileColour,
    val health: TrackHealth,
    /** The track's one-line note, or `null` (spec 003, AC-10). */
    val note: String? = null,
)

/** Everything the library screen shows (spec 002). */
data class LibraryUiState(
    val tracks: List<TrackRow> = emptyList(),
    /** `true` until the library has been read once, so "no tracks yet" never flashes on start. */
    val loading: Boolean = true,
    val import: ImportState = ImportState.Idle,
) {
    /** Only one import at a time: Import is disabled while one is running or waiting for an answer. */
    val canImport: Boolean get() = import is ImportState.Idle || import is ImportState.Finished
}

/** A one-off message from the library, shown in the snackbar. */
sealed interface LibraryMessage {
    /** A flagged track was tapped: "Can't play “…”: file missing" (spec 004, AC-22). */
    data class CantPlay(
        val title: String,
        val health: TrackHealth,
    ) : LibraryMessage
}
