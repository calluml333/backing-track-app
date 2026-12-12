package com.jetoh.trackdeck.feature.sets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jetoh.trackdeck.core.domain.library.LibraryHealthMonitor
import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.library.TrackRepository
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Add tracks: the library with a checkbox on each track, for the active set (spec 005, AC-6, AC-9). Tracks are
 * added in the order they were ticked.
 */
@HiltViewModel
class AddTracksViewModel
    @Inject
    constructor(
        private val sets: SetRepository,
        tracks: TrackRepository,
        health: LibraryHealthMonitor,
        private val edit: EditSetTracks,
    ) : ViewModel() {
        private val messageChannel = Channel<SetMessage>(Channel.BUFFERED)

        /** Ticked tracks, in the order they were ticked. */
        private val ticked = MutableStateFlow(emptyList<TrackId>())

        val messages: Flow<SetMessage> = messageChannel.receiveAsFlow()

        val state: StateFlow<AddTracksUiState> =
            combine(sets.observeActive(), tracks.observeAll(), health.health, ticked) { set, library, checked, picked ->
                val members =
                    set
                        ?.entries
                        .orEmpty()
                        .map { it.track.id }
                        .toSet()
                AddTracksUiState(
                    loading = false,
                    setName = set?.set?.name.orEmpty(),
                    tracks =
                        library.map { track ->
                            val inSet = track.id in members
                            PickRow(track.toRow(checked), inSet = inSet, ticked = inSet || track.id in picked)
                        },
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AddTracksUiState())

        /** Ticks or unticks a track. Tracks already in the set stay ticked (AC-6). */
        fun toggle(id: TrackId) {
            if (state.value.tracks.any { it.track.id == id && it.inSet }) return
            ticked.update { if (id in it) it - id else it + id }
        }

        /** Add (n): appends the ticked tracks to the set, in the order they were ticked (AC-6). */
        fun add() {
            viewModelScope.launch {
                val set = sets.observeActive().first()
                val members =
                    set
                        ?.entries
                        .orEmpty()
                        .map { it.track.id }
                        .toSet()
                val adding = ticked.value.filterNot { it in members }
                val saved = set == null || adding.isEmpty() || edit.add(set.set.id, adding) != TrackEdit.Failed
                messageChannel.send(if (saved) SetMessage.ShowSet else SetMessage.SaveFailed)
            }
        }
    }
