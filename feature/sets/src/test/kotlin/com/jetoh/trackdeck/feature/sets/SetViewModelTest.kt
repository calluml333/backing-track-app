package com.jetoh.trackdeck.feature.sets

import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.playback.TapResult
import com.jetoh.trackdeck.core.domain.sets.EditSetTracks
import com.jetoh.trackdeck.core.domain.sets.SetId
import com.jetoh.trackdeck.core.domain.sets.TrackSet
import io.kotest.matchers.nulls.shouldBeNull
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

/** The main screen (spec 005, AC-8, AC-11, AC-12, AC-14). */
@OptIn(ExperimentalCoroutinesApi::class) // Dispatchers.setMain is still marked experimental.
class SetViewModelTest {
    private val library = listOf(track("a", "Alpha", 200_000), track("b", "Bravo", 100_000), track("c", "Charlie"))
    private val sets = FakeSets(library)
    private val health = FakeHealth()
    private val player = FakeCursor()
    private val viewModel by lazy { SetViewModel(sets, health, player, EditSetTracks(sets)) }
    private val messages = mutableListOf<SetMessage>()
    private val friday = SetId("s")

    @BeforeEach
    fun mainDispatcher() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun resetMainDispatcher() = Dispatchers.resetMain()

    private fun TestScope.collect() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }
        backgroundScope.launch(
            UnconfinedTestDispatcher(testScheduler),
        ) { viewModel.messages.collect { messages += it } }
    }

    private suspend fun activeSet(vararg tracks: String) {
        sets.create(TrackSet(friday, "Friday", Instant.fromEpochSeconds(0), Instant.fromEpochSeconds(0)))
        sets.addTracks(friday, tracks.map(::TrackId))
        sets.setActive(friday)
    }

    @Test
    fun `the active set shows its tracks in order, with the total time`() =
        runTest {
            activeSet("b", "a", "c")
            health.health.value = mapOf(TrackId("c") to TrackHealth.MISSING)
            collect()

            val set = viewModel.state.value.set!!
            set.name shouldBe "Friday"
            set.total shouldBe "6:00"
            set.tracks.map { it.title } shouldBe listOf("Bravo", "Alpha", "Charlie")
            set.tracks.last().health shouldBe TrackHealth.MISSING
        }

    @Test
    fun `with no active set, the screen says so`() =
        runTest {
            collect()

            viewModel.state.value.loading shouldBe false
            viewModel.state.value.set
                .shouldBeNull()
        }

    @Test
    fun `tapping a row loads it, and a flagged track says why it can't play`() =
        runTest {
            activeSet("a")
            collect()

            viewModel.load(TrackId("a"))
            player.tapResult = TapResult.Refused("Alpha", TrackHealth.DAMAGED)
            viewModel.load(TrackId("a"))

            player.taps shouldBe listOf(TrackId("a"), TrackId("a"))
            messages shouldBe listOf(SetMessage.CantPlay("Alpha", TrackHealth.DAMAGED))
        }

    @Test
    fun `a removed track leaves straight away, and Undo puts it back in its place`() =
        runTest {
            activeSet("a", "b", "c")
            collect()

            viewModel.remove(TrackId("b"))
            viewModel.state.value.set!!
                .tracks
                .map { it.title } shouldBe listOf("Alpha", "Charlie")
            viewModel.state.value.set!!
                .total shouldBe "4:20"
            messages shouldBe listOf(SetMessage.Removed("Bravo"))

            viewModel.undoRemove()
            viewModel.state.value.set!!
                .tracks
                .map { it.title } shouldBe listOf("Alpha", "Bravo", "Charlie")
        }

    @Test
    fun `a failed remove says the change wasn't saved, and the track stays`() =
        runTest {
            activeSet("a")
            collect()
            sets.failWrites = true

            viewModel.remove(TrackId("a"))

            messages shouldBe listOf(SetMessage.SaveFailed)
            viewModel.state.value.set!!
                .tracks.size shouldBe 1
        }
}
