package com.jetoh.trackdeck.feature.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jetoh.trackdeck.core.domain.formatDuration
import com.jetoh.trackdeck.core.domain.formatFileSize
import com.jetoh.trackdeck.core.domain.library.DeleteResult
import com.jetoh.trackdeck.core.domain.library.DeleteTrack
import com.jetoh.trackdeck.core.domain.library.LibraryHealthMonitor
import com.jetoh.trackdeck.core.domain.library.MAX_NOTE_LENGTH
import com.jetoh.trackdeck.core.domain.library.MAX_TITLE_LENGTH
import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.TileText
import com.jetoh.trackdeck.core.domain.library.Track
import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.library.TrackRepository
import com.jetoh.trackdeck.core.domain.library.UpdateResult
import com.jetoh.trackdeck.core.domain.library.UpdateTrackDetails
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The edit screen for one track (spec 003, LIB-5, LIB-6). Edits are held as a draft until Save (Q3), kept in
 * [SavedStateHandle] so they survive rotation and Android stopping the app in the background. Saving and
 * deleting run in the domain, off the main thread (AC-12).
 */
@HiltViewModel
class EditTrackViewModel
    @Inject
    constructor(
        handle: SavedStateHandle,
        private val tracks: TrackRepository,
        private val health: LibraryHealthMonitor,
        private val updateDetails: UpdateTrackDetails,
        private val deleteTrack: DeleteTrack,
    ) : ViewModel() {
        private val drafts = DraftStore(handle)
        private val mutableState = MutableStateFlow(EditTrackUiState())
        val state: StateFlow<EditTrackUiState> = mutableState.asStateFlow()

        private val eventChannel = Channel<EditTrackEvent>(Channel.BUFFERED)
        val events: Flow<EditTrackEvent> = eventChannel.receiveAsFlow()

        private var trackId: TrackId? = null

        /**
         * Shows [id], freshly read. An unsaved draft for it comes back, as after rotation or Android stopping the
         * app; once the screen closes, the draft is gone.
         */
        fun open(id: TrackId) {
            trackId = id
            mutableState.value = EditTrackUiState(trackId = id)
            viewModelScope.launch {
                val track = tracks.find(id)
                if (track == null) {
                    mutableState.update { it.copy(loading = false, gone = true) }
                    return@launch
                }
                val saved = TrackDraft(track.title, track.colour, track.note.orEmpty(), track.textColour)
                val draft = drafts.restore(id) ?: saved
                mutableState.update {
                    it.copy(loading = false, draft = draft, saved = saved, facts = track.facts(health.health.value[id]))
                }
            }
        }

        fun editTitle(title: String) = mutableState.editDraft(drafts) { it.copy(title = title.take(MAX_TITLE_LENGTH)) }

        fun pickColour(colour: TileColour) = mutableState.editDraft(drafts) { it.copy(colour = colour) }

        /** White, Black, or `null` for Automatic (Amendment A, AC-21). */
        fun pickText(text: TileText?) = mutableState.editDraft(drafts) { it.copy(text = text) }

        fun editNote(note: String) = mutableState.editDraft(drafts) { it.copy(note = note.take(MAX_NOTE_LENGTH)) }

        /** Cancel, back, or tapping outside: closes straight away without changes, otherwise asks (AC-11). */
        fun requestClose() {
            if (state.value.hasChanges) {
                mutableState.update { it.copy(askingToDiscard = true) }
            } else {
                close(EditTrackEvent.Closed)
            }
        }

        /** The answer to "Discard changes?": discard and close, or keep editing (AC-11). */
        fun answerDiscard(discard: Boolean) {
            mutableState.update { it.copy(askingToDiscard = false) }
            if (discard) close(EditTrackEvent.Closed)
        }

        fun save() {
            val id = trackId ?: return
            val current = state.value
            if (!current.canSave) return
            mutableState.update { it.copy(saving = true) }
            viewModelScope.launch {
                val result =
                    attempt {
                        with(current.draft) { updateDetails(id, title, colour, text, note) }
                    }
                mutableState.update { it.copy(saving = false) }
                if (result ==
                    UpdateResult.Saved
                ) {
                    close(EditTrackEvent.Saved)
                } else {
                    eventChannel.send(EditTrackEvent.SaveFailed)
                }
            }
        }

        /** Asks before deleting, naming the sets the track would leave (AC-13, AC-14). */
        fun requestDelete() {
            val id = trackId ?: return
            viewModelScope.launch {
                val sets = attempt { deleteTrack.setsContaining(id) } ?: emptyList()
                mutableState.update { it.copy(deleteConfirmation = sets) }
            }
        }

        /** The answer to "Delete …?": Cancel, the default, deletes nothing (AC-13). */
        fun answerDelete(delete: Boolean) {
            val id = trackId
            mutableState.update { it.copy(deleteConfirmation = null, deleting = delete && id != null) }
            if (!delete || id == null) return
            viewModelScope.launch {
                val event =
                    when (val result = attempt { deleteTrack(id) }) {
                        is DeleteResult.Deleted -> EditTrackEvent.Deleted(result.title)

                        // Already gone: as far as you're concerned, it's deleted.
                        DeleteResult.NotFound -> EditTrackEvent.Deleted(state.value.saved.title)

                        // Its own message, "Stop the track before deleting it", comes with spec 004's T4.
                        DeleteResult.InUse, null -> EditTrackEvent.DeleteFailed
                    }
                mutableState.update { it.copy(deleting = false) }
                if (event is EditTrackEvent.Deleted) close(event) else eventChannel.send(event)
            }
        }

        /** Leaves the screen: the draft is no longer needed, so it won't come back next time. */
        private fun close(event: EditTrackEvent) {
            drafts.clear()
            eventChannel.trySend(event)
        }
    }

private fun Track.facts(health: TrackHealth?) =
    TrackFacts(
        duration = formatDuration(durationMs),
        originalName = originalName,
        size = formatFileSize(sizeBytes),
        importedAt = importedAt,
        // Not in this start's check means imported since, and import just probed it (as in the list).
        health = health ?: TrackHealth.OK,
    )

/** Changes the draft on screen, and keeps it in case Android stops the app. */
private fun MutableStateFlow<EditTrackUiState>.editDraft(
    drafts: DraftStore,
    change: (TrackDraft) -> TrackDraft,
) {
    val next = updateAndGet { it.copy(draft = change(it.draft)) }
    next.trackId?.let { drafts.save(it, next.draft) }
}

/** Keeps an unsaved draft in [SavedStateHandle], so it survives rotation and Android stopping the app. */
private class DraftStore(
    private val handle: SavedStateHandle,
) {
    fun save(
        id: TrackId,
        draft: TrackDraft,
    ) {
        handle[KEY_TRACK] = id.value
        handle[KEY_TITLE] = draft.title
        handle[KEY_COLOUR] = draft.colour.name
        handle[KEY_NOTE] = draft.note
        handle[KEY_TEXT] = draft.text?.name
    }

    fun clear() {
        listOf(KEY_TRACK, KEY_TITLE, KEY_COLOUR, KEY_NOTE, KEY_TEXT).forEach { handle.remove<String>(it) }
    }

    /** The draft for [id], or `null` if there's none, or it belongs to another track. */
    fun restore(id: TrackId): TrackDraft? {
        val title = handle.get<String>(KEY_TITLE)?.takeIf { handle.get<String>(KEY_TRACK) == id.value }
        val colour = TileColour.entries.firstOrNull { it.name == handle.get<String>(KEY_COLOUR) } ?: TileColour.DEFAULT
        val text = TileText.entries.firstOrNull { it.name == handle.get<String>(KEY_TEXT) }
        return title?.let { TrackDraft(it, colour, handle.get<String>(KEY_NOTE).orEmpty(), text) }
    }

    private companion object {
        const val KEY_TRACK = "draftTrack"
        const val KEY_TITLE = "draftTitle"
        const val KEY_COLOUR = "draftColour"
        const val KEY_NOTE = "draftNote"
        const val KEY_TEXT = "draftText"
    }
}

/** Runs [block]; `null` if it failed, so the screen can say so and keep your edits (AC-12). */
@Suppress("TooGenericExceptionCaught", "SwallowedException") // Any storage failure is shown as one message.
private suspend fun <T> attempt(block: suspend () -> T): T? =
    try {
        block()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (failure: Exception) {
        null
    }
