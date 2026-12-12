package com.jetoh.trackdeck.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.jetoh.trackdeck.core.domain.Edition
import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.playback.PlayerStatus
import com.jetoh.trackdeck.core.domain.sets.SkippedTrack
import com.jetoh.trackdeck.core.domain.sets.Steps
import com.jetoh.trackdeck.feature.player.PlayerBar
import com.jetoh.trackdeck.feature.player.PlayerBarActions
import com.jetoh.trackdeck.feature.player.PlayerBarState
import com.jetoh.trackdeck.ui.theme.TrackDeckTheme

// The player bar (spec 004) in each edition's theme: nothing loaded, Ready, Playing with Up next, Paused,
// Stopped, and a failure; and, from spec 005, Previous and Next with a skipped track.

private val loaded = PlayerBarState(title = "Mr Brightside (backing)", positionMs = 0, durationMs = 225_000)

@Composable
private fun BarPreview(
    edition: Edition,
    state: PlayerBarState,
) {
    TrackDeckTheme(edition = edition) { PlayerBar(state = state, actions = PlayerBarActions()) }
}

@Preview(widthDp = 800)
@Composable
private fun PlayerNothingLoadedPreview() = BarPreview(Edition.LITE, PlayerBarState())

@Preview(widthDp = 800)
@Composable
private fun PlayerReadyPreview() = BarPreview(Edition.LITE, loaded)

@Preview(widthDp = 800)
@Composable
private fun PlayerPlayingPreview() =
    BarPreview(Edition.LITE, loaded.copy(status = PlayerStatus.PLAYING, positionMs = 65_000, upNext = "Encore"))

@Preview(widthDp = 800)
@Composable
private fun PlayerPausedProPreview() =
    BarPreview(Edition.PRO, loaded.copy(status = PlayerStatus.PAUSED, positionMs = 140_000))

@Preview(widthDp = 800)
@Composable
private fun PlayerStoppedProPreview() = BarPreview(Edition.PRO, loaded.copy(status = PlayerStatus.STOPPED))

@Preview(widthDp = 800)
@Composable
private fun PlayerStepsPreview() =
    BarPreview(
        Edition.PRO,
        loaded.copy(
            status = PlayerStatus.PLAYING,
            upNext = "Encore",
            steps = Steps(canGoBack = false, canGoForward = true),
            skipped = listOf(SkippedTrack("Intro", TrackHealth.MISSING)),
        ),
    )

@Preview(widthDp = 800)
@Composable
private fun PlayerFailedPreview() =
    BarPreview(Edition.LITE, loaded.copy(status = PlayerStatus.STOPPED, failed = "Mr Brightside (backing)"))
