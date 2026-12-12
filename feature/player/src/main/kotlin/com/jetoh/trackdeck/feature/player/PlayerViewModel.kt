package com.jetoh.trackdeck.feature.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jetoh.trackdeck.core.domain.playback.PlayerControls
import com.jetoh.trackdeck.core.domain.sets.SetStepper
import com.jetoh.trackdeck.core.domain.sets.SkippedTrack
import com.jetoh.trackdeck.core.domain.sets.Step
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val STOP_TIMEOUT_MS = 5_000L

/** How long "Skipped “…”" stays on the bar's line (spec 005, AC-22). */
private const val SKIPPED_SHOWN_MS = 6_000L

/**
 * The player bar's state and controls (spec 004), and Previous and Next through the active set (spec 005). The
 * player itself is the app's, so it outlives this.
 */
@HiltViewModel
class PlayerViewModel
    @Inject
    constructor(
        private val player: PlayerControls,
        private val stepper: SetStepper,
    ) : ViewModel() {
        private val skipped = MutableStateFlow(emptyList<SkippedTrack>())
        private var clearSkipped: Job? = null

        val state: StateFlow<PlayerBarState> =
            combine(player.state, stepper.steps, skipped) { player, steps, skipped ->
                player.toBar().copy(steps = steps, skipped = skipped)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PlayerBarState())

        fun playPause() = if (state.value.playing) player.pause() else player.play()

        fun stop() {
            viewModelScope.launch { player.stop() }
        }

        fun seekTo(positionMs: Long) = player.seekTo(positionMs)

        /** Loads the next track in the set, or cues it while one plays; never interrupts a song (AC-20, AC-21). */
        fun next() = step { stepper.next() }

        fun previous() = step { stepper.previous() }

        private fun step(move: suspend () -> Step) {
            viewModelScope.launch {
                val moved = move() as? Step.Moved ?: return@launch
                clearSkipped?.cancel()
                skipped.value = moved.skipped
                if (moved.skipped.isNotEmpty()) {
                    clearSkipped =
                        launch {
                            delay(SKIPPED_SHOWN_MS)
                            skipped.value = emptyList()
                        }
                }
            }
        }
    }
