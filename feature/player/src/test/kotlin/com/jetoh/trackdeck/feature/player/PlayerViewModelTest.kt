package com.jetoh.trackdeck.feature.player

import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.playback.PlayerControls
import com.jetoh.trackdeck.core.domain.playback.PlayerState
import com.jetoh.trackdeck.core.domain.sets.SetStepper
import com.jetoh.trackdeck.core.domain.sets.SkippedTrack
import com.jetoh.trackdeck.core.domain.sets.Step
import com.jetoh.trackdeck.core.domain.sets.Steps
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** Previous and Next in the player bar (spec 005, AC-19 to AC-22). */
@OptIn(ExperimentalCoroutinesApi::class) // Dispatchers.setMain is still marked experimental.
class PlayerViewModelTest {
    private val main = StandardTestDispatcher()
    private val stepper = FakeStepper()
    private val viewModel by lazy { PlayerViewModel(FakeControls(), stepper) }

    private class FakeControls : PlayerControls {
        override val state = MutableStateFlow(PlayerState())

        override fun play() = Unit

        override fun pause() = Unit

        override suspend fun stop() = Unit

        override fun seekTo(positionMs: Long) = Unit
    }

    private class FakeStepper : SetStepper {
        override val steps = MutableStateFlow(Steps())
        val presses = mutableListOf<String>()
        var result: Step = Step.Nowhere

        override suspend fun next(): Step = result.also { presses += "next" }

        override suspend fun previous(): Step = result.also { presses += "previous" }
    }

    @BeforeEach
    fun mainDispatcher() = Dispatchers.setMain(main)

    @AfterEach
    fun resetMainDispatcher() = Dispatchers.resetMain()

    private fun TestScope.collect() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }
        runCurrent()
    }

    @Test
    fun `the buttons are enabled when the set has somewhere to go`() =
        runTest(main) {
            collect()

            viewModel.state.value.steps shouldBe Steps()
            stepper.steps.value = Steps(canGoBack = true, canGoForward = false)
            runCurrent()

            viewModel.state.value.steps shouldBe Steps(canGoBack = true, canGoForward = false)
        }

    @Test
    fun `Next and Previous ask the set to move`() =
        runTest(main) {
            collect()

            viewModel.next()
            viewModel.previous()
            runCurrent()

            stepper.presses shouldBe listOf("next", "previous")
        }

    @Test
    fun `a skipped track is named on the bar for a few seconds`() =
        runTest(main) {
            collect()
            val intro = SkippedTrack("Intro", TrackHealth.MISSING)
            stepper.result = Step.Moved("Encore", listOf(intro))

            viewModel.next()
            runCurrent()
            viewModel.state.value.skipped shouldBe listOf(intro)

            advanceTimeBy(7_000)
            runCurrent()
            viewModel.state.value.skipped
                .shouldBeEmpty()
        }

    @Test
    fun `the next move without a skip clears the message`() =
        runTest(main) {
            collect()
            stepper.result = Step.Moved("Encore", listOf(SkippedTrack("Intro", TrackHealth.DAMAGED)))
            viewModel.next()
            runCurrent()

            stepper.result = Step.Moved("Walk-on", emptyList())
            viewModel.previous()
            runCurrent()

            viewModel.state.value.skipped
                .shouldBeEmpty()
        }
}
