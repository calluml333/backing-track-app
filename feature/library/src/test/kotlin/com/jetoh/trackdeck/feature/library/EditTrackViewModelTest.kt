package com.jetoh.trackdeck.feature.library

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.jetoh.trackdeck.core.domain.library.DeleteTrack
import com.jetoh.trackdeck.core.domain.library.FileStat
import com.jetoh.trackdeck.core.domain.library.LibraryHealthMonitor
import com.jetoh.trackdeck.core.domain.library.SourceRef
import com.jetoh.trackdeck.core.domain.library.StageResult
import com.jetoh.trackdeck.core.domain.library.StagedFile
import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.TileText
import com.jetoh.trackdeck.core.domain.library.Track
import com.jetoh.trackdeck.core.domain.library.TrackFileStore
import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.library.TrackInPlayback
import com.jetoh.trackdeck.core.domain.library.TrackRepository
import com.jetoh.trackdeck.core.domain.library.UpdateTrackDetails
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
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
class EditTrackViewModelTest {
    private class Library(
        initial: List<Track>,
    ) : TrackRepository {
        val tracks = MutableStateFlow(initial)
        var failWrites = false

        override fun observeAll(): Flow<List<Track>> = tracks

        override suspend fun all() = tracks.value

        override suspend fun insert(track: Track) = tracks.update { it + track }

        override suspend fun findByHash(sha256: String): Track? = null

        override suspend fun find(id: TrackId) = tracks.value.firstOrNull { it.id == id }

        override suspend fun updateDetails(
            id: TrackId,
            title: String,
            colour: TileColour,
            textColour: TileText?,
            note: String?,
        ): Boolean {
            check(!failWrites) { "disk error" }
            tracks.update { list ->
                list.map {
                    if (it.id ==
                        id
                    ) {
                        it.copy(title = title, colour = colour, textColour = textColour, note = note)
                    } else {
                        it
                    }
                }
            }
            return true
        }

        override suspend fun delete(id: TrackId): Track? {
            check(!failWrites) { "disk error" }
            val track = find(id) ?: return null
            tracks.update { it - track }
            return track
        }
    }

    private class Files : TrackFileStore {
        val deleted = mutableListOf<String>()

        override suspend fun stage(
            source: SourceRef,
            fileName: String,
        ): StageResult = error("not used")

        override suspend fun commit(staged: StagedFile) = Unit

        override suspend fun discard(staged: StagedFile) = Unit

        override fun pathOf(fileName: String) = fileName

        override suspend fun stat(fileName: String): FileStat? = null

        override suspend fun cleanUp(keep: Set<String>) = Unit

        override suspend fun delete(fileName: String) {
            deleted += fileName
        }
    }

    private val brightside =
        Track(
            id = TrackId("m"),
            title = "Mr_Brightside_FINAL_v3",
            fileName = "m.mp3",
            originalName = "Mr_Brightside_FINAL_v3.mp3",
            durationMs = 225_000,
            sizeBytes = 4_250_000,
            contentHash = "hash",
            importedAt = Instant.parse("2026-12-11T12:00:00Z"),
            note = "capo 2",
        )
    private val library = Library(listOf(brightside))
    private val files = Files()
    private val health = MutableStateFlow(mapOf(TrackId("m") to TrackHealth.MISSING))
    private var sets = emptyList<String>()

    /** The player, as delete sees it (spec 004, AC-24). */
    private val playback =
        object : TrackInPlayback {
            var busy = emptySet<TrackId>()
            val released = mutableListOf<TrackId>()

            override fun isBusy(id: TrackId) = id in busy

            override fun release(id: TrackId) {
                released += id
            }
        }
    private var handle = SavedStateHandle()

    private fun viewModel() =
        EditTrackViewModel(
            handle = handle,
            tracks = library,
            health =
                object : LibraryHealthMonitor {
                    override val health = this@EditTrackViewModelTest.health
                },
            updateDetails = UpdateTrackDetails(library),
            deleteTrack = DeleteTrack(library, files, playback) { sets },
        )

    private fun opened() = viewModel().also { it.open(TrackId("m")) }

    @BeforeEach
    fun mainDispatcher() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun resetMainDispatcher() = Dispatchers.resetMain()

    @Test
    fun `the screen opens with the track's details and its flag`() =
        runTest {
            val state = opened().state.value

            state.loading.shouldBeFalse()
            state.trackId shouldBe TrackId("m")
            state.draft shouldBe TrackDraft("Mr_Brightside_FINAL_v3", TileColour.DEFAULT, "capo 2")
            state.facts shouldBe
                TrackFacts(
                    "3:45",
                    "Mr_Brightside_FINAL_v3.mp3",
                    "4.3 MB",
                    Instant.parse("2026-12-11T12:00:00Z"),
                    TrackHealth.MISSING,
                )
            state.hasChanges.shouldBeFalse()
            state.canSave.shouldBeFalse()
        }

    @Test
    fun `a track that is gone closes the screen`() =
        runTest {
            val viewModel = viewModel()
            viewModel.open(TrackId("nope"))

            viewModel.state.value.gone
                .shouldBeTrue()
        }

    @Test
    fun `save is disabled while the title is blank, and enabled by a valid change`() =
        runTest {
            val viewModel = opened()

            viewModel.editTitle("   ")
            viewModel.state.value.titleError
                .shouldBeTrue()
            viewModel.state.value.canSave
                .shouldBeFalse()

            viewModel.editTitle("Mr Brightside")
            viewModel.state.value.titleError
                .shouldBeFalse()
            viewModel.state.value.canSave
                .shouldBeTrue()
        }

    @Test
    fun `spaces alone are not a change`() =
        runTest {
            val viewModel = opened()

            viewModel.editTitle("Mr_Brightside_FINAL_v3  ")
            viewModel.editNote(" capo 2 ")

            viewModel.state.value.hasChanges
                .shouldBeFalse()
        }

    @Test
    fun `typing stops at the title and note limits`() =
        runTest {
            val viewModel = opened()

            viewModel.editTitle("t".repeat(150))
            viewModel.editNote("n".repeat(250))

            viewModel.state.value.draft.title.length shouldBe 100
            viewModel.state.value.draft.note.length shouldBe 200
        }

    @Test
    fun `closing without changes just closes`() =
        runTest {
            val viewModel = opened()
            viewModel.events.test {
                viewModel.requestClose()

                awaitItem() shouldBe EditTrackEvent.Closed
            }
            viewModel.state.value.askingToDiscard
                .shouldBeFalse()
        }

    @Test
    fun `closing with changes asks first, and keep editing keeps them`() =
        runTest {
            val viewModel = opened()
            viewModel.pickColour(TileColour.BLUE)
            viewModel.events.test {
                viewModel.requestClose()
                viewModel.state.value.askingToDiscard
                    .shouldBeTrue()

                viewModel.answerDiscard(discard = false)

                expectNoEvents()
            }
            viewModel.state.value.draft.colour shouldBe TileColour.BLUE
        }

    @Test
    fun `discarding closes and saves nothing`() =
        runTest {
            val viewModel = opened()
            viewModel.pickColour(TileColour.BLUE)
            viewModel.events.test {
                viewModel.requestClose()
                viewModel.answerDiscard(discard = true)

                awaitItem() shouldBe EditTrackEvent.Closed
            }
            library.tracks.value
                .single()
                .colour shouldBe TileColour.DEFAULT
        }

    @Test
    fun `save writes the cleaned title, colour and note, then closes`() =
        runTest {
            val viewModel = opened()
            viewModel.editTitle("  Mr Brightside ")
            viewModel.pickColour(TileColour.PURPLE)
            viewModel.editNote("   ")
            viewModel.events.test {
                viewModel.save()

                awaitItem() shouldBe EditTrackEvent.Saved
            }
            with(library.tracks.value.single()) {
                title shouldBe "Mr Brightside"
                colour shouldBe TileColour.PURPLE
                note.shouldBeNull()
            }
        }

    @Test
    fun `choosing a text colour is a change, and it is saved`() =
        runTest {
            val viewModel = opened()
            viewModel.pickColour(TileColour.YELLOW)
            viewModel.pickText(TileText.WHITE)
            viewModel.state.value.canSave
                .shouldBeTrue()
            viewModel.events.test {
                viewModel.save()

                awaitItem() shouldBe EditTrackEvent.Saved
            }
            with(library.tracks.value.single()) {
                colour shouldBe TileColour.YELLOW
                textColour shouldBe TileText.WHITE
            }
        }

    @Test
    fun `going back to Automatic, as saved, is no change`() =
        runTest {
            val viewModel = opened()
            viewModel.pickText(TileText.BLACK)
            viewModel.pickText(null)

            viewModel.state.value.hasChanges
                .shouldBeFalse()
        }

    @Test
    fun `a failed save says so and keeps the edits on screen`() =
        runTest {
            val viewModel = opened()
            viewModel.editTitle("Mr Brightside")
            library.failWrites = true
            viewModel.events.test {
                viewModel.save()

                awaitItem() shouldBe EditTrackEvent.SaveFailed
            }
            viewModel.state.value.draft.title shouldBe "Mr Brightside"
            viewModel.state.value.saving
                .shouldBeFalse()
            viewModel.state.value.canSave
                .shouldBeTrue()
        }

    @Test
    fun `unsaved edits come back after the app is stopped and restarted`() =
        runTest {
            opened().apply {
                editTitle("Mr Brightside")
                pickColour(TileColour.CYAN)
                editNote("drummer counts in")
                pickText(TileText.BLACK)
            }

            // A new ViewModel with the same saved state, as after Android stops the app in the background.
            val restored = opened().state.value

            restored.draft shouldBe TrackDraft("Mr Brightside", TileColour.CYAN, "drummer counts in", TileText.BLACK)
            restored.hasChanges.shouldBeTrue()
        }

    @Test
    fun `after saving, opening the track again shows what was saved, with no changes`() =
        runTest {
            val viewModel = opened()
            viewModel.editTitle("Mr Brightside")
            viewModel.events.test {
                viewModel.save()
                awaitItem() shouldBe EditTrackEvent.Saved
            }

            viewModel.open(TrackId("m"))

            viewModel.state.value.draft.title shouldBe "Mr Brightside"
            viewModel.state.value.hasChanges
                .shouldBeFalse()
        }

    @Test
    fun `a discarded draft doesn't come back`() =
        runTest {
            val viewModel = opened()
            viewModel.pickColour(TileColour.PINK)
            viewModel.events.test {
                viewModel.requestClose()
                viewModel.answerDiscard(discard = true)
                awaitItem() shouldBe EditTrackEvent.Closed
            }

            viewModel.open(TrackId("m"))

            viewModel.state.value.draft.colour shouldBe TileColour.DEFAULT
            opened()
                .state.value.draft.colour shouldBe TileColour.DEFAULT
        }

    @Test
    fun `a draft for another track is not restored`() =
        runTest {
            opened().editTitle("Mr Brightside")
            library.insert(brightside.copy(id = TrackId("o"), title = "Other"))

            val other = viewModel().also { it.open(TrackId("o")) }

            other.state.value.draft.title shouldBe "Other"
        }

    @Test
    fun `delete asks first, naming the sets the track is in`() =
        runTest {
            sets = listOf("Friday gig", "Wedding")
            val viewModel = opened()

            viewModel.requestDelete()

            viewModel.state.value.deleteConfirmation shouldContainExactly listOf("Friday gig", "Wedding")
            library.tracks.value.size shouldBe 1
        }

    @Test
    fun `with no sets, delete still asks`() =
        runTest {
            val viewModel = opened()

            viewModel.requestDelete()

            viewModel.state.value.deleteConfirmation
                ?.shouldBeEmpty()
                ?: error("no confirmation")
        }

    @Test
    fun `cancelling the confirmation deletes nothing`() =
        runTest {
            val viewModel = opened()
            viewModel.requestDelete()

            viewModel.answerDelete(delete = false)

            viewModel.state.value.deleteConfirmation
                .shouldBeNull()
            library.tracks.value.size shouldBe 1
        }

    @Test
    fun `confirming deletes the track and its file, then closes with its title`() =
        runTest {
            val viewModel = opened()
            viewModel.requestDelete()
            viewModel.events.test {
                viewModel.answerDelete(delete = true)

                awaitItem() shouldBe EditTrackEvent.Deleted("Mr_Brightside_FINAL_v3")
            }
            library.tracks.value
                .shouldBeEmpty()
            files.deleted shouldContainExactly listOf("m.mp3")
        }

    @Test
    fun `a failed delete says so and keeps the track`() =
        runTest {
            val viewModel = opened()
            library.failWrites = true
            viewModel.events.test {
                viewModel.answerDelete(delete = true)

                awaitItem() shouldBe EditTrackEvent.DeleteFailed
            }
            library.tracks.value.size shouldBe 1
            viewModel.state.value.deleting
                .shouldBeFalse()
        }

    @Test
    fun `a playing track isn't deleted, and the screen says to stop it first`() =
        runTest {
            val viewModel = opened()
            playback.busy = setOf(TrackId("m"))
            viewModel.events.test {
                viewModel.answerDelete(delete = true)

                awaitItem() shouldBe EditTrackEvent.DeleteInUse
            }
            library.tracks.value.size shouldBe 1
            viewModel.state.value.deleting
                .shouldBeFalse()
            viewModel.state.value.gone
                .shouldBeFalse()
        }
}
