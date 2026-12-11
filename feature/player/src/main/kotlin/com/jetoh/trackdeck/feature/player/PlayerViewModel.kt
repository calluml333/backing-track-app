package com.jetoh.trackdeck.feature.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jetoh.trackdeck.core.domain.playback.Player
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val STOP_TIMEOUT_MS = 5_000L

/** The player bar's state and controls (spec 004). The player itself is the app's, so it outlives this. */
@HiltViewModel
class PlayerViewModel
    @Inject
    constructor(
        private val player: Player,
    ) : ViewModel() {
        val state: StateFlow<PlayerBarState> =
            player.state
                .map { it.toBar() }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PlayerBarState())

        fun playPause() = if (state.value.playing) player.pause() else player.play()

        fun stop() {
            viewModelScope.launch { player.stop() }
        }

        fun seekTo(positionMs: Long) = player.seekTo(positionMs)
    }
