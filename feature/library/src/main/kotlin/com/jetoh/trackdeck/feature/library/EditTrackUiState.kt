package com.jetoh.trackdeck.feature.library

import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.TileText
import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.library.cleanNote
import com.jetoh.trackdeck.core.domain.library.cleanTitle
import kotlin.time.Instant

/** What the edit screen lets you change, as typed (spec 003, LIB-5). */
data class TrackDraft(
    val title: String,
    val colour: TileColour,
    val note: String,
    /** The title's colour, or `null` for Automatic: the colour's own (Amendment A, AC-21). */
    val text: TileText? = null,
)

/** What the edit screen shows but doesn't change (spec 003, AC-1, AC-4). */
data class TrackFacts(
    /** `m:ss` or `h:mm:ss`, the same on every device. */
    val duration: String,
    val originalName: String,
    /** "4.2 MB" and so on, the same on every device. */
    val size: String,
    val importedAt: Instant,
    val health: TrackHealth,
)

/** The edit screen's state (spec 003). */
data class EditTrackUiState(
    /** The track this state is for, so a screen never shows another track's state, even for a frame. */
    val trackId: TrackId? = null,
    /** `true` until the track has been read. */
    val loading: Boolean = true,
    /** The track wasn't found: it was deleted, so the screen closes. */
    val gone: Boolean = false,
    val draft: TrackDraft = TrackDraft("", TileColour.DEFAULT, ""),
    /** The draft as last saved, to tell whether anything has changed (AC-11). */
    val saved: TrackDraft = draft,
    val facts: TrackFacts? = null,
    val saving: Boolean = false,
    val deleting: Boolean = false,
    /** Showing "Discard changes?" (AC-11). */
    val askingToDiscard: Boolean = false,
    /** Showing "Delete …?", with the sets it would be removed from (AC-13, AC-14); `null` when not asking. */
    val deleteConfirmation: List<String>? = null,
) {
    /** The title is blank once cleaned: shown as "Enter a title", and Save is disabled (AC-3). */
    val titleError: Boolean get() = !loading && cleanTitle(draft.title) == null

    /** Whether saving would change anything, comparing cleaned text, so trailing spaces alone aren't a change. */
    val hasChanges: Boolean get() = draft.cleaned() != saved.cleaned()

    val canSave: Boolean get() = !loading && !gone && !saving && !deleting && !titleError && hasChanges

    private fun TrackDraft.cleaned() = listOf(cleanTitle(title), colour, cleanNote(note), text)
}

/** Things that happen once, for the screen to act on. */
sealed interface EditTrackEvent {
    /** Saved: close the screen. */
    data object Saved : EditTrackEvent

    /** The save failed: the edits stay on screen, with "Couldn't save the changes" (AC-12). */
    data object SaveFailed : EditTrackEvent

    /** Deleted: close the screen, and the library says "Deleted “[title]”". */
    data class Deleted(
        val title: String,
    ) : EditTrackEvent

    /** The delete failed: the track is still there, with "Couldn't delete the track". */
    data object DeleteFailed : EditTrackEvent

    /** The track is playing or paused, so it stays: "Stop the track before deleting it" (spec 004, AC-24). */
    data object DeleteInUse : EditTrackEvent

    /** Close without saving: nothing had changed, or you chose Discard. */
    data object Closed : EditTrackEvent
}

/** What the edit screen can ask for. Plain callbacks, so previews need no ViewModel. */
class EditTrackActions(
    val onTitle: (String) -> Unit = {},
    val onColour: (TileColour) -> Unit = {},
    val onText: (TileText?) -> Unit = {},
    val onNote: (String) -> Unit = {},
    val onSave: () -> Unit = {},
    val onClose: () -> Unit = {},
    val onAnswerDiscard: (discard: Boolean) -> Unit = {},
    val onDelete: () -> Unit = {},
    val onAnswerDelete: (delete: Boolean) -> Unit = {},
)
