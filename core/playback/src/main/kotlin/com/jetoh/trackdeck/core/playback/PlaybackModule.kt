package com.jetoh.trackdeck.core.playback

import com.jetoh.trackdeck.core.domain.library.AudioProbe
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Binds this module's adapters to the domain's ports (ADR-0006). */
@Module
@InstallIn(SingletonComponent::class)
internal interface PlaybackModule {
    @Binds
    fun audioProbe(probe: Media3AudioProbe): AudioProbe
}
