package com.jetoh.trackdeck.core.data.library

import com.jetoh.trackdeck.core.domain.library.CheckLibraryHealth
import com.jetoh.trackdeck.core.domain.library.CleanUpTrackFiles
import com.jetoh.trackdeck.core.domain.library.FileStat
import com.jetoh.trackdeck.core.domain.library.IdGenerator
import com.jetoh.trackdeck.core.domain.library.ImportState
import com.jetoh.trackdeck.core.domain.library.ImportTracks
import com.jetoh.trackdeck.core.domain.library.ProbeResult
import com.jetoh.trackdeck.core.domain.library.SourceInfo
import com.jetoh.trackdeck.core.domain.library.SourceRef
import com.jetoh.trackdeck.core.domain.library.StageResult
import com.jetoh.trackdeck.core.domain.library.StagedFile
import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.TileText
import com.jetoh.trackdeck.core.domain.library.Track
import com.jetoh.trackdeck.core.domain.library.TrackFileStore
import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.library.TrackRepository
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.time.Clock
import kotlin.time.Instant

// runCurrent() is still marked experimental in kotlinx-coroutines-test.
@OptIn(ExperimentalCoroutinesApi::class)
class ImportSessionTest {
    /** A store whose cleanup and copies wait until the test lets them through. */
    private class GatedStore : TrackFileStore {
        val cleanUpGate = CompletableDeferred<Unit>()
        var stageGate = CompletableDeferred(Unit)
        val stagedSources = mutableListOf<SourceRef>()

        override suspend fun stage(
            source: SourceRef,
            fileName: String,
        ): StageResult {
            stagedSources += source
            stageGate.await()
            return StageResult.Staged(StagedFile(fileName, 1, "sha-${source.value}"))
        }

        override suspend fun commit(staged: StagedFile) = Unit

        override suspend fun discard(staged: StagedFile) = Unit

        override fun pathOf(fileName: String) = fileName

        override suspend fun stat(fileName: String): FileStat? = FileStat(1)

        override suspend fun cleanUp(keep: Set<String>) = cleanUpGate.await()

        override suspend fun delete(fileName: String) = Unit
    }

    private class MemoryRepository : TrackRepository {
        val tracks = MutableStateFlow(emptyList<Track>())

        override fun observeAll(): Flow<List<Track>> = tracks

        override suspend fun all() = tracks.value

        override suspend fun insert(track: Track) = tracks.update { it + track }

        override suspend fun findByHash(sha256: String) = tracks.value.firstOrNull { it.contentHash == sha256 }

        override suspend fun find(id: TrackId) = tracks.value.firstOrNull { it.id == id }

        override suspend fun updateDetails(
            id: TrackId,
            title: String,
            colour: TileColour,
            textColour: TileText?,
            note: String?,
        ) = false

        override suspend fun delete(id: TrackId): Track? = null
    }

    private val store = GatedStore()
    private val repository = MemoryRepository()
    private var nextId = 0

    private fun TestScope.session(): ImportSession {
        val probe = { _: String -> ProbeResult.Audio(1_000) }
        val clock =
            object : Clock {
                override fun now() = Instant.fromEpochSeconds(0)
            }
        val importer =
            ImportTracks(
                tracks = repository,
                files = store,
                sources = { SourceInfo("${it.value}.wav", 1) },
                space = { true },
                probe = probe,
                ids = IdGenerator { TrackId("id-${++nextId}") },
                clock = clock,
            )
        val startup =
            LibraryStartup(
                CleanUpTrackFiles(repository, store),
                CheckLibraryHealth(repository, store, probe),
                backgroundScope,
            )
        return ImportSession(importer, startup, backgroundScope)
    }

    @Test
    fun `an import waits for startup cleanup to finish`() =
        runTest {
            val session = session()

            session.start(listOf(SourceRef("a")))
            runCurrent()
            store.stagedSources.shouldBeEmpty()

            store.cleanUpGate.complete(Unit)
            runCurrent() // the sessions run in backgroundScope, which advanceUntilIdle() ignores
            store.stagedSources shouldContainExactly listOf(SourceRef("a"))
            session.state.value shouldBe ImportState.Finished(1, 0, emptyList(), cancelled = false)
        }

    @Test
    fun `a second batch is ignored while one is running`() =
        runTest {
            val session = session()
            store.cleanUpGate.complete(Unit)
            store.stageGate = CompletableDeferred()

            session.start(listOf(SourceRef("first")))
            runCurrent()
            session.start(listOf(SourceRef("second")))
            runCurrent()
            store.stageGate.complete(Unit)
            runCurrent() // the sessions run in backgroundScope, which advanceUntilIdle() ignores

            store.stagedSources shouldContainExactly listOf(SourceRef("first"))
            repository.tracks.value.map { it.title } shouldContainExactly listOf("first")
        }
}
