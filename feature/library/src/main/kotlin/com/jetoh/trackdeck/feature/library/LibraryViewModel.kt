package com.jetoh.trackdeck.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jetoh.trackdeck.core.domain.formatDuration
import com.jetoh.trackdeck.core.domain.library.ImportController
import com.jetoh.trackdeck.core.domain.library.LibraryHealthMonitor
import com.jetoh.trackdeck.core.domain.library.SourceRef
import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.library.TrackRepository
import com.jetoh.trackdeck.core.domain.playback.TapResult
import com.jetoh.trackdeck.core.domain.playback.TrackLoader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val STOP_TIMEOUT_MS = 5_000L

/**
 * The library screen's state: tracks in library order, each with this start's health, and the app-wide
 * import (spec 002). The import itself lives in [ImportController], so it outlives this ViewModel.
 */
@HiltViewModel
class LibraryViewModel
    @Inject
    constructor(
        tracks: TrackRepository,
        health: LibraryHealthMonitor,
        private val importer: ImportController,
        private val loader: TrackLoader,
    ) : ViewModel() {
        private val messageChannel = Channel<LibraryMessage>(Channel.BUFFERED)

        /** One-off messages for the snackbar. */
        val messages: Flow<LibraryMessage> = messageChannel.receiveAsFlow()

        val state: StateFlow<LibraryUiState> =
            combine(tracks.observeAll(), health.health, importer.state) { library, checked, import ->
                LibraryUiState(
                    tracks =
                        library.map { track ->
                            TrackRow(
                                id = track.id,
                                title = track.title,
                                duration = formatDuration(track.durationMs),
                                colour = track.colour,
                                note = track.note,
                                // Not in this start's check means imported since, and import just probed it.
                                health = checked[track.id] ?: TrackHealth.OK,
                            )
                        },
                    loading = false,
                    import = import,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LibraryUiState())

        /** Imports the picked files. An empty pick (the picker was cancelled) changes nothing (AC-3). */
        fun import(pickedUris: List<String>) {
            if (pickedUris.isEmpty() || !state.value.canImport) return
            importer.start(pickedUris.map(::SourceRef))
        }

        fun cancelImport() = importer.cancel()

        fun resolveDuplicates(importAnyway: Boolean) = importer.resolveDuplicates(importAnyway)

        fun dismissImportSummary() = importer.acknowledge()

        /** A tap on a row loads the track, or cues it while another plays (spec 004, AC-1 to AC-3). */
        fun load(id: TrackId) {
            viewModelScope.launch {
                val result = loader.tap(id)
                if (result is TapResult.Refused) {
                    messageChannel.send(
                        LibraryMessage.CantPlay(result.title, result.health),
                    )
                }
            }
        }
    }
