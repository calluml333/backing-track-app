package com.jetoh.trackdeck.feature.sets

import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.sets.EditSetTracks
import com.jetoh.trackdeck.core.domain.sets.SetId
import com.jetoh.trackdeck.core.domain.sets.TrackSet
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.time.Instant

/** Add tracks (spec 005, AC-6, AC-9). */
@OptIn(ExperimentalCoroutinesApi::class) // Dispatchers.setMain is still marked experimental.
class AddTracksViewModelTest {
    private val library = listOf(track("a"), track("b"), track("c"), track("d"))
    private val sets = FakeSets(library)
    private val health = FakeHealth()
    private val viewModel by lazy { AddTracksViewModel(sets, FakeTracks(library), health, EditSetTracks(sets)) }
    private val messages = mutableListOf<SetMessage>()
    private val friday = SetId("s")

    @BeforeEach
    fun mainDispatcher() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun resetMainDispatcher() = Dispatchers.resetMain()

    private suspend fun TestScope.openWith(vararg members: String) {
        sets.create(TrackSet(friday, "Friday", Instant.fromEpochSeconds(0), Instant.fromEpochSeconds(0)))
        sets.addTracks(friday, members.map(::TrackId))
        sets.setActive(friday)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }
        backgroundScope.launch(
            UnconfinedTestDispatcher(testScheduler),
        ) { viewModel.messages.collect { messages += it } }
    }

    @Test
    fun `tracks already in the set are ticked and can't be unticked`() =
        runTest {
            openWith("b")

            viewModel.toggle(TrackId("b"))

            val b =
                viewModel.state.value.tracks
                    .first { it.track.id == TrackId("b") }
            b.inSet shouldBe true
            b.ticked shouldBe true
            viewModel.state.value.adding shouldBe 0
            viewModel.state.value.setName shouldBe "Friday"
        }

    @Test
    fun `ticked tracks are added to the end, in the order they were ticked`() =
        runTest {
            openWith("b")

            viewModel.toggle(TrackId("d"))
            viewModel.toggle(TrackId("a"))
            viewModel.toggle(TrackId("c"))
            viewModel.toggle(TrackId("c"))
            viewModel.state.value.adding shouldBe 2
            viewModel.add()

            sets.order(friday) shouldBe listOf("b", "d", "a")
            messages shouldBe listOf(SetMessage.ShowSet)
        }

    @Test
    fun `flagged tracks can be picked, and keep their flag`() =
        runTest {
            health.health.value = mapOf(TrackId("c") to TrackHealth.MISSING)
            openWith()

            viewModel.toggle(TrackId("c"))
            viewModel.add()

            viewModel.state.value.tracks
                .first { it.track.id == TrackId("c") }
                .track.health shouldBe TrackHealth.MISSING
            sets.order(friday) shouldBe listOf("c")
        }

    @Test
    fun `a failed add says the change wasn't saved`() =
        runTest {
            openWith()
            viewModel.toggle(TrackId("a"))
            sets.failWrites = true

            viewModel.add()

            messages shouldBe listOf(SetMessage.SaveFailed)
        }
}
