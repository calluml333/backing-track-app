package com.jetoh.trackdeck.core.playback

import com.jetoh.trackdeck.core.domain.library.AudioProbe
import com.jetoh.trackdeck.core.domain.library.LibraryHealthMonitor
import com.jetoh.trackdeck.core.domain.library.TrackFileStore
import com.jetoh.trackdeck.core.domain.library.TrackInPlayback
import com.jetoh.trackdeck.core.domain.library.TrackRepository
import com.jetoh.trackdeck.core.domain.playback.PlaybackCursor
import com.jetoh.trackdeck.core.domain.playback.PlaybackEngine
import com.jetoh.trackdeck.core.domain.playback.Player
import com.jetoh.trackdeck.core.domain.playback.PlayerControls
import com.jetoh.trackdeck.core.domain.playback.TrackLoader
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

/** Binds this module's adapters to the domain's ports (ADR-0006, ADR-0008). */
@Module
@InstallIn(SingletonComponent::class)
internal interface PlaybackModule {
    @Binds
    fun audioProbe(probe: Media3AudioProbe): AudioProbe

    @Binds
    fun playbackEngine(engine: Media3PlaybackEngine): PlaybackEngine

    @Binds
    fun trackInPlayback(player: Player): TrackInPlayback

    @Binds
    fun trackLoader(player: Player): TrackLoader

    @Binds
    fun playbackCursor(player: Player): PlaybackCursor

    @Binds
    fun playerControls(player: Player): PlayerControls

    companion object {
        /** One player for the whole app, reacting to the engine on the main thread (spec 004). */
        @Provides
        @Singleton
        fun player(
            engine: PlaybackEngine,
            tracks: TrackRepository,
            health: LibraryHealthMonitor,
            files: TrackFileStore,
        ): Player = Player(engine, tracks, health, files, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))
    }
}
