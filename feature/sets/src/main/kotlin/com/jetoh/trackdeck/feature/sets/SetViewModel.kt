package com.jetoh.trackdeck.feature.sets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jetoh.trackdeck.core.domain.formatDuration
import com.jetoh.trackdeck.core.domain.library.LibraryHealthMonitor
import com.jetoh.trackdeck.core.domain.library.Track
import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.playback.TapResult
import com.jetoh.trackdeck.core.domain.playback.TrackLoader
import com.jetoh.trackdeck.core.domain.sets.EditSetTracks
import com.jetoh.trackdeck.core.domain.sets.SetRepository
import com.jetoh.trackdeck.core.domain.sets.TrackEdit
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

internal const val STOP_TIMEOUT_MS = 5_000L

/** The main screen: the active set in order, loading a track, and removing one with Undo (spec 005). */
@HiltViewModel
class SetViewModel
    @Inject
    constructor(
        sets: SetRepository,
        health: LibraryHealthMonitor,
        private val loader: TrackLoader,
        private val edit: EditSetTracks,
    ) : ViewModel() {
        private val messageChannel = Channel<SetMessage>(Channel.BUFFERED)
        private val undo = MutableStateFlow<UndoOffer?>(null)

        val messages: Flow<SetMessage> = messageChannel.receiveAsFlow()

        val state: StateFlow<SetUiState> =
            combine(sets.observeActive(), health.health, undo) { detail, checked, undo ->
                SetUiState(
                    loading = false,
                    // An offer belongs to its set: it never shows on another one.
                    undo = undo?.takeIf { it.removal.set == detail?.set?.id },
                    set =
                        detail?.let {
                            ActiveSet(
                                id = it.set.id,
                                name = it.set.name,
                                total = formatDuration(it.totalMs),
                                tracks = it.entries.map { entry -> entry.track.toRow(checked) },
                            )
                        },
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SetUiState())

        /** A tap on a row loads the track, or cues it while another plays, as in the library (AC-11). */
        fun load(id: TrackId) {
            viewModelScope.launch {
                val result = loader.tap(id)
                if (result is TapResult.Refused) messageChannel.send(SetMessage.CantPlay(result.title, result.health))
            }
        }

        /** Takes a track out of the set straight away; it stays in the library (AC-8). Playback isn't touched. */
        fun remove(id: TrackId) {
            val set = state.value.set ?: return
            val title = set.tracks.firstOrNull { it.id == id }?.title ?: return
            viewModelScope.launch {
                when (val result = edit.remove(set.id, id)) {
                    is TrackEdit.Removed -> {
                        undo.value = UndoOffer(title, result.undo)
                    }

                    TrackEdit.Failed -> {
                        messageChannel.send(SetMessage.SaveFailed)
                    }

                    TrackEdit.Done -> {
                        Unit
                    }
                }
            }
        }

        /** Undo in the snackbar: the offered track goes back where it was (AC-8). */
        fun undoRemove(offer: UndoOffer) {
            if (undo.value != offer) return
            undo.value = null
            viewModelScope.launch {
                if (edit.undo(offer.removal) == TrackEdit.Failed) messageChannel.send(SetMessage.SaveFailed)
            }
        }

        /** The snackbar timed out or was swiped away, or the screen was left: Undo is no longer offered. */
        fun dismissUndo(offer: UndoOffer) {
            undo.compareAndSet(offer, null)
        }
    }

/** A track's row; one not in this start's check was imported since, and import just probed it. */
internal fun Track.toRow(checked: Map<TrackId, TrackHealth>) =
    SetTrackRow(
        id = id,
        title = title,
        duration = formatDuration(durationMs),
        colour = colour,
        health = checked[id] ?: TrackHealth.OK,
        note = note,
    )
