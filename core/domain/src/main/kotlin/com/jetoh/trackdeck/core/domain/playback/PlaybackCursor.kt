package com.jetoh.trackdeck.core.domain.playback

import com.jetoh.trackdeck.core.domain.library.TrackId
import kotlinx.coroutines.flow.Flow

/** Where the player is: what's loaded, what's Up next, and whether a song is under way (spec 005). */
data class Cursor(
    val loaded: TrackId? = null,
    val upNext: TrackId? = null,
    val playing: Boolean = false,
    val paused: Boolean = false,
) {
    /** Playing or paused: changing sets now could lose the song (SET-8, spec 005 AC-17). */
    val midSong: Boolean get() = playing || paused

    /** Where Next and Previous count from: Up next if there is one, otherwise the loaded track (AC-21). */
    val reference: TrackId? get() = upNext ?: loaded
}

/**
 * The player as the sets see it (a port; spec 005): its [Cursor], and the same tap as the library, so Next and
 * Previous can never interrupt a song (AC-21). [Player] implements it.
 */
interface PlaybackCursor : TrackLoader {
    fun cursor(): Cursor

    val cursorChanges: Flow<Cursor>

    /** Drops Up next, leaving the playing song alone (Previous back onto the playing track, AC-21). */
    fun cancelUpNext()
}
