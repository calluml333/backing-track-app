package com.jetoh.trackdeck.core.domain.sets

import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.library.track
import com.jetoh.trackdeck.core.domain.playback.Cursor
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** Next and Previous through the active set (PLAY-3; spec 005, AC-19 to AC-22). */
class StepThroughSetTest {
    private val library =
        listOf(track("a", "Alpha"), track("b", "Bravo"), track("c", "Charlie"), track("x", "Extra"))
            .associateBy { it.id }
    private val sets = InMemorySets(library)
    private val health = FakeHealth()
    private val player = FakeCursor()
    private val steps = StepThroughSet(sets, health, player)

    @BeforeEach
    fun `a set of Alpha, Bravo and Charlie`() =
        runTest {
            sets.create(trackSet("s", "Friday"))
            sets.addTracks(SetId("s"), listOf(TrackId("a"), TrackId("b"), TrackId("c")))
            sets.setActive(SetId("s"))
        }

    @Test
    fun `with nothing loaded, Next loads the first track`() =
        runTest {
            steps.next() shouldBe Step.Moved("Alpha", emptyList())

            player.state.value.loaded shouldBe TrackId("a")
        }

    @Test
    fun `when nothing plays, Next and Previous load the next and previous tracks`() =
        runTest {
            player.state.value = Cursor(loaded = TrackId("b"))

            steps.next()
            player.state.value.loaded shouldBe TrackId("c")
            steps.previous()
            steps.previous()
            player.state.value.loaded shouldBe TrackId("a")
            player.state.value.playing shouldBe false
        }

    @Test
    fun `during a song, Next cues the next track and the song plays on`() =
        runTest {
            player.state.value = Cursor(loaded = TrackId("a"), playing = true)

            steps.next()

            player.state.value shouldBe Cursor(loaded = TrackId("a"), upNext = TrackId("b"), playing = true)
        }

    @Test
    fun `a second Next moves Up next on, and Previous moves it back`() =
        runTest {
            player.state.value = Cursor(loaded = TrackId("a"), playing = true)

            steps.next()
            steps.next()
            player.state.value.upNext shouldBe TrackId("c")

            steps.previous()
            player.state.value.upNext shouldBe TrackId("b")
        }

    @Test
    fun `Previous back onto the playing song drops Up next and leaves the song alone`() =
        runTest {
            player.state.value = Cursor(loaded = TrackId("a"), upNext = TrackId("b"), playing = true)

            steps.previous() shouldBe Step.Moved("Alpha", emptyList())

            player.state.value shouldBe Cursor(loaded = TrackId("a"), playing = true)
            player.taps.shouldBeEmpty()
        }

    @Test
    fun `flagged tracks are stepped over and named`() =
        runTest {
            player.state.value = Cursor(loaded = TrackId("a"))
            health.health.value = mapOf(TrackId("b") to TrackHealth.MISSING)

            val bravo = SkippedTrack("Bravo", TrackHealth.MISSING)
            steps.next() shouldBe Step.Moved("Charlie", listOf(bravo))
            steps.previous() shouldBe Step.Moved("Alpha", listOf(bravo))
        }

    @Test
    fun `at either end nothing happens, and the button is disabled`() =
        runTest {
            player.state.value = Cursor(loaded = TrackId("c"))
            steps.next() shouldBe Step.Nowhere
            steps.steps.first() shouldBe Steps(canGoBack = true, canGoForward = false)

            player.state.value = Cursor(loaded = TrackId("a"))
            steps.previous() shouldBe Step.Nowhere
            steps.steps.first() shouldBe Steps(canGoBack = false, canGoForward = true)
            player.taps.shouldBeEmpty()
        }

    @Test
    fun `a loaded track outside the set means both buttons start from the top`() =
        runTest {
            player.state.value = Cursor(loaded = TrackId("x"))
            steps.steps.first() shouldBe Steps(canGoBack = true, canGoForward = true)

            steps.previous() shouldBe Step.Moved("Alpha", emptyList())
        }

    @Test
    fun `with no active set, both buttons are disabled`() =
        runTest {
            sets.setActive(null)

            steps.steps.first() shouldBe Steps()
            steps.next() shouldBe Step.Nowhere
        }
}
