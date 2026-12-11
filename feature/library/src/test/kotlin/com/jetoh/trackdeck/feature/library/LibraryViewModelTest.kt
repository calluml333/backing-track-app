package com.jetoh.trackdeck.feature.library

import app.cash.turbine.test
import com.jetoh.trackdeck.core.domain.library.ImportController
import com.jetoh.trackdeck.core.domain.library.ImportFailure
import com.jetoh.trackdeck.core.domain.library.ImportFailureReason
import com.jetoh.trackdeck.core.domain.library.ImportState
import com.jetoh.trackdeck.core.domain.library.LibraryHealthMonitor
import com.jetoh.trackdeck.core.domain.library.SourceRef
import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.TileText
import com.jetoh.trackdeck.core.domain.library.Track
import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.library.TrackRepository
import com.jetoh.trackdeck.core.domain.playback.TapResult
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.time.Instant

// Dispatchers.setMain is still marked experimental in kotlinx-coroutines-test.
@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModelTest {
    private val library = MutableStateFlow(emptyList<Track>())
    private val health = MutableStateFlow(emptyMap<TrackId, TrackHealth>())
    private val importer = FakeImporter()
    private val taps = mutableListOf<TrackId>()
    private var tapResult: TapResult = TapResult.Loaded

    private class FakeImporter : ImportController {
        override val state = MutableStateFlow<ImportState>(ImportState.Idle)
        val started = mutableListOf<List<SourceRef>>()
        val calls = mutableListOf<String>()

        override fun start(sources: List<SourceRef>) {
            started += sources
        }

        override fun cancel() {
            calls += "cancel"
        }

        override fun resolveDuplicates(importAnyway: Boolean) {
            calls += "resolve:$importAnyway"
        }

        override fun acknowledge() {
            calls += "acknowledge"
        }
    }

    private val viewModel by lazy {
        LibraryViewModel(
            tracks =
                object : TrackRepository {
                    override fun observeAll(): Flow<List<Track>> = library

                    override suspend fun all() = library.value

                    override suspend fun insert(track: Track) = Unit

                    override suspend fun findByHash(sha256: String): Track? = null

                    override suspend fun find(id: TrackId): Track? = null

                    override suspend fun updateDetails(
                        id: TrackId,
                        title: String,
                        colour: TileColour,
                        textColour: TileText?,
                        note: String?,
                    ) = false

                    override suspend fun delete(id: TrackId): Track? = null
                },
            health =
                object : LibraryHealthMonitor {
                    override val health: StateFlow<Map<TrackId, TrackHealth>> = this@LibraryViewModelTest.health
                },
            importer = importer,
            loader = { id -> tapResult.also { taps += id } },
        )
    }

    private fun track(
        id: String,
        title: String,
        durationMs: Long,
    ) = Track(
        id = TrackId(id),
        title = title,
        fileName = "$id.wav",
        originalName = "$title.wav",
        durationMs = durationMs,
        sizeBytes = 1,
        contentHash = id,
        importedAt = Instant.fromEpochSeconds(0),
    )

    @BeforeEach
    fun mainDispatcher() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun resetMainDispatcher() = Dispatchers.resetMain()

    /** Subscribes like the screen does, so the state is live. */
    private fun kotlinx.coroutines.test.TestScope.collectState() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }
    }

    @Test
    fun `an empty library shows the empty state, not loading`() =
        runTest {
            collectState()

            viewModel.state.value.loading shouldBe false
            viewModel.state.value.tracks
                .shouldBeEmpty()
            viewModel.state.value.canImport shouldBe true
        }

    @Test
    fun `tracks show their title, formatted duration, colour and health`() =
        runTest {
            library.value = listOf(track("a", "Intro", 225_000), track("b", "Encore", 3_723_000), track("c", "New", 1))
            health.value = mapOf(TrackId("a") to TrackHealth.MISSING, TrackId("b") to TrackHealth.DAMAGED)
            collectState()

            viewModel.state.value.tracks shouldContainExactly
                listOf(
                    TrackRow(TrackId("a"), "Intro", "3:45", TileColour.DEFAULT, TrackHealth.MISSING),
                    TrackRow(TrackId("b"), "Encore", "1:02:03", TileColour.DEFAULT, TrackHealth.DAMAGED),
                    // Imported after the check started: import just probed it, so it isn't flagged.
                    TrackRow(TrackId("c"), "New", "0:00", TileColour.DEFAULT, TrackHealth.OK),
                )
        }

    @Test
    fun `a track's note and colour reach its row`() =
        runTest {
            library.value =
                listOf(
                    track("a", "Intro", 1_000).copy(note = "capo 2", colour = TileColour.BLUE),
                    track("b", "Encore", 1_000),
                )
            collectState()

            viewModel.state.value.tracks
                .map { it.note } shouldContainExactly listOf("capo 2", null)
            viewModel.state.value.tracks
                .map { it.colour } shouldContainExactly
                listOf(TileColour.BLUE, TileColour.DEFAULT)
        }

    @Test
    fun `flags update as the health check finishes`() =
        runTest {
            library.value = listOf(track("a", "Intro", 1_000))
            health.value = mapOf(TrackId("a") to TrackHealth.CHECKING)
            collectState()

            health.value = mapOf(TrackId("a") to TrackHealth.MISSING)

            viewModel.state.value.tracks
                .single()
                .health shouldBe TrackHealth.MISSING
        }

    @Test
    fun `picked files start an import`() =
        runTest {
            collectState()

            viewModel.import(listOf("content://a", "content://b"))

            importer.started shouldContainExactly listOf(listOf(SourceRef("content://a"), SourceRef("content://b")))
        }

    @Test
    fun `a cancelled picker starts nothing`() =
        runTest {
            collectState()

            viewModel.import(emptyList())

            importer.started.shouldBeEmpty()
        }

    @Test
    fun `import is disabled while one is running or waiting for an answer`() =
        runTest {
            collectState()

            importer.state.value = ImportState.Running(current = 1, total = 3, imported = 0)
            viewModel.state.value.canImport shouldBe false
            viewModel.import(listOf("content://late"))
            importer.state.value = ImportState.AwaitingDuplicateDecision(emptyList())
            viewModel.state.value.canImport shouldBe false

            importer.started.shouldBeEmpty()
        }

    @Test
    fun `a finished import can start another`() =
        runTest {
            collectState()
            val failure = ImportFailure("Notes.mp3", ImportFailureReason.UNSUPPORTED_FORMAT)
            importer.state.value = ImportState.Finished(1, 0, listOf(failure), cancelled = false)

            viewModel.state.value.import shouldBe ImportState.Finished(1, 0, listOf(failure), cancelled = false)
            viewModel.state.value.canImport shouldBe true
        }

    @Test
    fun `cancel, the duplicate answer and dismissing the summary go to the import`() =
        runTest {
            viewModel.cancelImport()
            viewModel.resolveDuplicates(importAnyway = true)
            viewModel.dismissImportSummary()

            importer.calls shouldContainExactly listOf("cancel", "resolve:true", "acknowledge")
        }

    @Test
    fun `tapping a row loads the track`() =
        runTest {
            viewModel.load(TrackId("a"))

            taps shouldBe listOf(TrackId("a"))
        }

    @Test
    fun `a refused track says why, once`() =
        runTest {
            tapResult = TapResult.Refused("Intro", TrackHealth.DAMAGED)
            viewModel.messages.test {
                viewModel.load(TrackId("a"))

                awaitItem() shouldBe LibraryMessage.CantPlay("Intro", TrackHealth.DAMAGED)
            }
        }

    @Test
    fun `a loaded or cued track says nothing`() =
        runTest {
            viewModel.messages.test {
                tapResult = TapResult.Loaded
                viewModel.load(TrackId("a"))
                tapResult = TapResult.Cued
                viewModel.load(TrackId("b"))

                expectNoEvents()
            }
        }
}
