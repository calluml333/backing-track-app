package com.jetoh.trackdeck.core.domain.sets

import com.jetoh.trackdeck.core.domain.playback.PlaybackCursor
import kotlin.coroutines.cancellation.CancellationException

/**
 * Makes a set the active one, unless a song is playing or paused (SET-8, spec 005 AC-17): changing sets then
 * could lose the song, so it says "Stop the track to change sets" instead. A loaded track stays loaded.
 */
class ChooseSet(
    private val sets: SetRepository,
    private val player: PlaybackCursor,
) {
    // Any storage error becomes "Couldn't save the change".
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    suspend operator fun invoke(id: SetId?): Choice {
        if (player.cursor().midSong) return Choice.MidSong
        return try {
            sets.setActive(id)
            Choice.Chosen
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failed: Exception) {
            Choice.Failed
        }
    }
}

sealed interface Choice {
    data object Chosen : Choice

    /** "Stop the track to change sets." */
    data object MidSong : Choice

    data object Failed : Choice
}
