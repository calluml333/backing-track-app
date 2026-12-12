package com.jetoh.trackdeck.core.domain.playback

import kotlinx.coroutines.flow.Flow

/** The player as the player bar sees it (a port; spec 004, spec 005). [Player] implements it. */
interface PlayerControls {
    val state: Flow<PlayerState>

    fun play()

    fun pause()

    suspend fun stop()

    fun seekTo(positionMs: Long)
}
