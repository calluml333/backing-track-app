package com.jetoh.trackdeck.core.data.library

import android.content.Context
import androidx.room.Room
import com.jetoh.trackdeck.core.data.sets.RoomSetRepository
import com.jetoh.trackdeck.core.data.sets.SetDao
import com.jetoh.trackdeck.core.data.sets.SetEntryDao
import com.jetoh.trackdeck.core.domain.library.AudioProbe
import com.jetoh.trackdeck.core.domain.library.CheckLibraryHealth
import com.jetoh.trackdeck.core.domain.library.CleanUpTrackFiles
import com.jetoh.trackdeck.core.domain.library.DeleteTrack
import com.jetoh.trackdeck.core.domain.library.IdGenerator
import com.jetoh.trackdeck.core.domain.library.ImportController
import com.jetoh.trackdeck.core.domain.library.ImportTracks
import com.jetoh.trackdeck.core.domain.library.LibraryHealthMonitor
import com.jetoh.trackdeck.core.domain.library.SourceFiles
import com.jetoh.trackdeck.core.domain.library.StorageSpace
import com.jetoh.trackdeck.core.domain.library.TrackFileStore
import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.library.TrackInPlayback
import com.jetoh.trackdeck.core.domain.library.TrackRepository
import com.jetoh.trackdeck.core.domain.library.TrackUsage
import com.jetoh.trackdeck.core.domain.library.UpdateTrackDetails
import com.jetoh.trackdeck.core.domain.playback.PlaybackCursor
import com.jetoh.trackdeck.core.domain.sets.ChooseSet
import com.jetoh.trackdeck.core.domain.sets.EditSetTracks
import com.jetoh.trackdeck.core.domain.sets.ManageSets
import com.jetoh.trackdeck.core.domain.sets.SetId
import com.jetoh.trackdeck.core.domain.sets.SetIdGenerator
import com.jetoh.trackdeck.core.domain.sets.SetRepository
import com.jetoh.trackdeck.core.domain.sets.SetStepper
import com.jetoh.trackdeck.core.domain.sets.StepThroughSet
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File
import java.util.UUID
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlin.time.Clock

/** The scope for work that outlives screens: imports and the startup check (ADR-0006). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

/** Private track files live here, inside the app's own storage (LIB-2). */
private const val TRACKS_FOLDER = "tracks"

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides
    @Singleton
    @ApplicationScope
    fun applicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides
    @Singleton
    fun database(
        @ApplicationContext context: Context,
    ): TrackDatabase = Room.databaseBuilder(context, TrackDatabase::class.java, TrackDatabase.NAME).build()

    @Provides
    fun trackDao(database: TrackDatabase): TrackDao = database.tracks()

    @Provides
    fun setDao(database: TrackDatabase): SetDao = database.sets()

    @Provides
    fun setEntryDao(database: TrackDatabase): SetEntryDao = database.setEntries()

    @Provides
    @Singleton
    fun trackFileStore(
        @ApplicationContext context: Context,
        sources: SafSourceFiles,
    ): TrackFileStore = FileTrackStore(File(context.filesDir, TRACKS_FOLDER), sources::open)

    @Provides
    fun idGenerator(): IdGenerator = IdGenerator { TrackId(UUID.randomUUID().toString()) }

    @Provides
    fun setIdGenerator(): SetIdGenerator = SetIdGenerator { SetId(UUID.randomUUID().toString()) }

    @Provides
    fun clock(): Clock = Clock.System
}

/** Provides the library's use cases, built from the ports (ADR-0006). */
@Module
@InstallIn(SingletonComponent::class)
object LibraryUseCases {
    @Provides
    @Singleton
    fun importTracks(
        tracks: TrackRepository,
        files: TrackFileStore,
        sources: SourceFiles,
        space: StorageSpace,
        probe: AudioProbe,
        ids: IdGenerator,
        clock: Clock,
    ): ImportTracks = ImportTracks(tracks, files, sources, space, probe, ids, clock)

    @Provides
    fun cleanUpTrackFiles(
        tracks: TrackRepository,
        files: TrackFileStore,
    ): CleanUpTrackFiles = CleanUpTrackFiles(tracks, files)

    @Provides
    @Singleton
    fun checkLibraryHealth(
        tracks: TrackRepository,
        files: TrackFileStore,
        probe: AudioProbe,
    ): CheckLibraryHealth = CheckLibraryHealth(tracks, files, probe)

    @Provides
    fun updateTrackDetails(tracks: TrackRepository): UpdateTrackDetails = UpdateTrackDetails(tracks)

    @Provides
    fun deleteTrack(
        tracks: TrackRepository,
        files: TrackFileStore,
        playback: TrackInPlayback,
        usage: TrackUsage,
    ): DeleteTrack = DeleteTrack(tracks, files, playback, usage)
}

/** Provides the sets' use cases, built from the ports (spec 005; ADR-0006). */
@Module
@InstallIn(SingletonComponent::class)
object SetUseCases {
    @Provides
    fun manageSets(
        sets: SetRepository,
        ids: SetIdGenerator,
        clock: Clock,
        player: PlaybackCursor,
    ): ManageSets = ManageSets(sets, ids, clock, player)

    @Provides
    fun editSetTracks(sets: SetRepository): EditSetTracks = EditSetTracks(sets)

    @Provides
    fun chooseSet(
        sets: SetRepository,
        player: PlaybackCursor,
    ): ChooseSet = ChooseSet(sets, player)

    @Provides
    fun setStepper(
        sets: SetRepository,
        health: LibraryHealthMonitor,
        player: PlaybackCursor,
    ): SetStepper = StepThroughSet(sets, health, player)
}

/** Binds this module's adapters and sessions to the domain's ports (ADR-0006). */
@Module
@InstallIn(SingletonComponent::class)
interface DataBindings {
    @Binds
    fun trackRepository(repository: RoomTrackRepository): TrackRepository

    @Binds
    fun sourceFiles(sources: SafSourceFiles): SourceFiles

    @Binds
    fun storageSpace(space: AndroidStorageSpace): StorageSpace

    @Binds
    fun importController(session: ImportSession): ImportController

    @Binds
    fun libraryHealthMonitor(startup: LibraryStartup): LibraryHealthMonitor

    @Binds
    fun setRepository(repository: RoomSetRepository): SetRepository

    /** Which sets a track is in, for deleting it (spec 003, AC-14; spec 005, AC-10). */
    @Binds
    fun trackUsage(repository: RoomSetRepository): TrackUsage
}
