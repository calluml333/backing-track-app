package com.jetoh.trackdeck.feature.sets

import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.sets.Removal
import com.jetoh.trackdeck.core.domain.sets.SetId

/** A track as a set or the track picker shows it. */
data class SetTrackRow(
    val id: TrackId,
    val title: String,
    /** Already formatted, `m:ss` or `h:mm:ss`, the same on every device. */
    val duration: String,
    val colour: TileColour,
    val health: TrackHealth,
    val note: String? = null,
)

/** The main screen: the active set, or none (spec 005, AC-11, AC-12). */
data class SetUiState(
    /** `true` until the set has been read once, so "no set" never flashes on start. */
    val loading: Boolean = true,
    val set: ActiveSet? = null,
    /** "Removed “…”", with Undo: only ever the latest removal, and gone once dismissed (AC-8). */
    val undo: UndoOffer? = null,
)

/** The latest removal that Undo can put back. [removal] tells two removals of the same title apart. */
data class UndoOffer(
    val title: String,
    val removal: Removal,
)

/** The active set: its name, its total time and its tracks in order (AC-11, AC-14). */
data class ActiveSet(
    val id: SetId,
    val name: String,
    val total: String,
    val tracks: List<SetTrackRow>,
)

/** The list of sets, and the dialog that's open, if any (AC-1 to AC-5). */
data class SetsUiState(
    val loading: Boolean = true,
    val sets: List<SetListRow> = emptyList(),
    val nameDialog: NameDialog? = null,
    /** The set waiting for "Delete “…”?" to be answered (AC-4). */
    val deleting: SetListRow? = null,
)

data class SetListRow(
    val id: SetId,
    val name: String,
    val trackCount: Int,
    val total: String,
    val active: Boolean,
)

/** The name dialog, for a new set ([renaming] is `null`) or a rename, with its error shown inline. */
data class NameDialog(
    val renaming: SetId? = null,
    val initialName: String = "",
    val error: NameError? = null,
)

sealed interface NameError {
    data object Blank : NameError

    /** "A set called “…” already exists." */
    data class Taken(
        val name: String,
    ) : NameError
}

/** The track picker for Add tracks (AC-6, AC-9). */
data class AddTracksUiState(
    val loading: Boolean = true,
    val setName: String = "",
    val tracks: List<PickRow> = emptyList(),
) {
    /** "Add (n)": how many are ticked that aren't in the set yet. */
    val adding: Int get() = tracks.count { it.ticked && !it.inSet }
}

data class PickRow(
    val track: SetTrackRow,
    /** Already in the set: shown ticked, and can't be unticked here (AC-6). */
    val inSet: Boolean,
    val ticked: Boolean,
)

/** One-off messages for the snackbar. */
sealed interface SetMessage {
    /** "Can't play “…”: file missing" (spec 004, AC-22; AC-9). */
    data class CantPlay(
        val title: String,
        val health: TrackHealth,
    ) : SetMessage

    /** "Stop the track to change sets" (AC-17). */
    data object MidSong : SetMessage

    /** "Couldn't save the change" (edge cases). */
    data object SaveFailed : SetMessage

    /** Done here: go back to the set (a set was chosen or made, or tracks were added). */
    data object ShowSet : SetMessage
}

/** Where the set screen can go. :app does the navigating. */
data class SetNavigation(
    val openSets: () -> Unit = {},
    val openLibrary: () -> Unit = {},
    val addTracks: () -> Unit = {},
    val newSet: () -> Unit = {},
)

/** What the sets screen can do; one object, so the screen and its previews stay short. */
data class SetsActions(
    val back: () -> Unit = {},
    val choose: (SetListRow) -> Unit = {},
    val newSet: () -> Unit = {},
    val rename: (SetListRow) -> Unit = {},
    val duplicate: (SetListRow) -> Unit = {},
    val askDelete: (SetListRow) -> Unit = {},
    val submitName: (String) -> Unit = {},
    val dismissName: () -> Unit = {},
    val confirmDelete: () -> Unit = {},
    val cancelDelete: () -> Unit = {},
)
