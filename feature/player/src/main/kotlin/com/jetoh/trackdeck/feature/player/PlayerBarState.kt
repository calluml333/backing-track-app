package com.jetoh.trackdeck.feature.player

import androidx.annotation.StringRes
import com.jetoh.trackdeck.core.domain.formatDuration
import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.playback.PlayerProblem
import com.jetoh.trackdeck.core.domain.playback.PlayerState
import com.jetoh.trackdeck.core.domain.playback.PlayerStatus
import com.jetoh.trackdeck.core.domain.sets.SkippedTrack
import com.jetoh.trackdeck.core.domain.sets.Steps

/** What the player bar shows (spec 004). `null` [title] means nothing is loaded. */
data class PlayerBarState(
    val title: String? = null,
    val status: PlayerStatus = PlayerStatus.READY,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    /** The track that loads when this one stops or ends (AC-3). */
    val upNext: String? = null,
    /** The title of a track that failed to play (AC-23). */
    val failed: String? = null,
    /** Whether Previous and Next have somewhere to go in the active set (spec 005, AC-22). */
    val steps: Steps = Steps(),
    /** Flagged tracks the last Next or Previous stepped over (spec 005, AC-22). */
    val skipped: List<SkippedTrack> = emptyList(),
) {
    val loaded: Boolean get() = title != null

    val playing: Boolean get() = status == PlayerStatus.PLAYING

    /** Elapsed time at [atMs], `m:ss` or `h:mm:ss` like the library (AC-10). */
    fun elapsed(atMs: Long = positionMs): String = formatDuration(atMs.coerceIn(0, durationMs))

    /** Remaining time at [atMs], shown with a minus sign by the bar (AC-10). */
    fun remaining(atMs: Long = positionMs): String = formatDuration((durationMs - atMs).coerceAtLeast(0))
}

internal fun PlayerState.toBar() =
    PlayerBarState(
        title = loaded?.title,
        status = status,
        positionMs = positionMs,
        durationMs = durationMs,
        upNext = upNext?.title,
        failed = (problem as? PlayerProblem.PlaybackFailed)?.title,
    )

/** The status word, shown next to its icon so status never relies on colour alone (AC-9). */
@StringRes
internal fun PlayerStatus.label(): Int =
    when (this) {
        PlayerStatus.READY -> R.string.player_status_ready
        PlayerStatus.PLAYING -> R.string.player_status_playing
        PlayerStatus.PAUSED -> R.string.player_status_paused
        PlayerStatus.STOPPED -> R.string.player_status_stopped
    }

/** The Play/Pause button's name for TalkBack, which is also its action (AC-9). */
@StringRes
internal fun PlayerBarState.playPauseLabel(): Int = if (playing) R.string.player_pause else R.string.player_play

/** "Skipped “…”: file missing" or "…: file damaged" (spec 005, AC-22). */
@StringRes
internal fun SkippedTrack.messageRes(): Int =
    if (health == TrackHealth.DAMAGED) R.string.player_skipped_damaged else R.string.player_skipped_missing
