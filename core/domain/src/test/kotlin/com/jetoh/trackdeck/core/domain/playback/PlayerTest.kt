package com.jetoh.trackdeck.core.domain.playback

import com.jetoh.trackdeck.core.domain.library.FakeRepository
import com.jetoh.trackdeck.core.domain.library.FakeStore
import com.jetoh.trackdeck.core.domain.library.FakeWorld
import com.jetoh.trackdeck.core.domain.library.LibraryHealthMonitor
import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.library.track
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

/** The player's rules (spec 004, AC-1 to AC-3, AC-5 to AC-7, AC-22 to AC-24). */
class PlayerTest {
    /** Records what it was asked to do, and plays nothing. */
    private class FakeEngine : PlaybackEngine {
        val calls = mutableListOf<String>()
        private val mutableState = MutableStateFlow(EngineState())
        override val state: StateFlow<EngineState> = mutableState
        private var listener: (EngineEvent) -> Unit = {}
        val titles = mutableListOf<String>()

        override fun setEventListener(listener: (EngineEvent) -> Unit) {
            this.listener = listener
        }

        override fun load(
            path: String,
            title: String,
        ) {
            calls += "load $path"
            titles += title
            mutableState.value = EngineState(EnginePhase.READY, 0, DURATION)
        }

        override fun play() {
            calls += "play"
            mutableState.update { it.copy(phase = EnginePhase.PLAYING) }
        }

        override fun pause() {
            calls += "pause"
            mutableState.update { it.copy(phase = EnginePhase.PAUSED) }
        }

        override fun stop() {
            calls += "stop"
            mutableState.update { it.copy(phase = EnginePhase.READY, positionMs = 0) }
        }

        override fun seekTo(positionMs: Long) {
            calls += "seek $positionMs"
            mutableState.update { it.copy(positionMs = positionMs) }
        }

        override fun unload() {
            calls += "unload"
            mutableState.value = EngineState()
        }

        fun advanceTo(positionMs: Long) = mutableState.update { it.copy(positionMs = positionMs) }

        /** The engine's own events, as Media3 reports them. */
        fun end() = listener(EngineEvent.ENDED)

        fun fail() {
            mutableState.update { it.copy(phase = EnginePhase.READY) }
            listener(EngineEvent.FAILED)
        }
    }

    private val world = FakeWorld()
    private val engine = FakeEngine()
    private val repository =
        FakeRepository(
            world,
            listOf(
                track(id = "a", title = "Alpha"),
                track(id = "b", title = "Bravo"),
                track(id = "c", title = "Charlie"),
            ),
        )
    private val health = MutableStateFlow<Map<TrackId, TrackHealth>>(emptyMap())
    private val monitor =
        object : LibraryHealthMonitor {
            override val health: StateFlow<Map<TrackId, TrackHealth>> = this@PlayerTest.health
        }

    private fun TestScope.player() = Player(engine, repository, monitor, FakeStore(world), backgroundScope)

    private suspend fun Player.now() = state.first()

    @Test
    fun `a tap loads the track, silent`() =
        runTest {
            val player = player()

            player.tap(TrackId("a")) shouldBe TapResult.Loaded

            engine.calls shouldContainExactly listOf("load tracks/a.mp3")
            // The notification shows the title (AC-12).
            engine.titles shouldContainExactly listOf("Alpha")
            with(player.now()) {
                loaded?.title shouldBe "Alpha"
                status shouldBe PlayerStatus.READY
                positionMs shouldBe 0
                durationMs shouldBe DURATION
            }
        }

    @Test
    fun `another tap replaces the loaded track, and nothing plays`() =
        runTest {
            val player = player()
            player.tap(TrackId("a"))

            player.tap(TrackId("b")) shouldBe TapResult.Loaded

            player.now().loaded?.title shouldBe "Bravo"
            engine.calls shouldContainExactly listOf("load tracks/a.mp3", "load tracks/b.mp3")
        }

    @Test
    fun `a paused track is replaced by a tap`() =
        runTest {
            val player = player()
            player.tap(TrackId("a"))
            player.play()
            player.pause()

            player.tap(TrackId("b")) shouldBe TapResult.Loaded

            player.now().loaded?.title shouldBe "Bravo"
        }

    @Test
    fun `tapping the loaded track again changes nothing`() =
        runTest {
            val player = player()
            player.tap(TrackId("a"))

            player.tap(TrackId("a")) shouldBe TapResult.Unchanged

            engine.calls shouldContainExactly listOf("load tracks/a.mp3")
        }

    @Test
    fun `a tap while playing cues the track and leaves the song alone`() =
        runTest {
            val player = player()
            player.tap(TrackId("a"))
            player.play()

            player.tap(TrackId("b")) shouldBe TapResult.Cued
            player.tap(TrackId("b")) shouldBe TapResult.Unchanged
            player.tap(TrackId("a")) shouldBe TapResult.Unchanged

            engine.calls shouldContainExactly listOf("load tracks/a.mp3", "play")
            with(player.now()) {
                loaded?.title shouldBe "Alpha"
                status shouldBe PlayerStatus.PLAYING
                upNext?.title shouldBe "Bravo"
            }
        }

    @Test
    fun `a later tap while playing changes what is up next`() =
        runTest {
            val player = player()
            player.tap(TrackId("a"))
            player.play()
            player.tap(TrackId("b"))

            player.tap(TrackId("c")) shouldBe TapResult.Cued

            player.now().upNext?.title shouldBe "Charlie"
        }

    @Test
    fun `stop loads up next, ready and silent`() =
        runTest {
            val player = player()
            player.tap(TrackId("a"))
            player.play()
            player.tap(TrackId("b"))

            player.stop()

            engine.calls shouldContainExactly listOf("load tracks/a.mp3", "play", "stop", "load tracks/b.mp3")
            with(player.now()) {
                loaded?.title shouldBe "Bravo"
                status shouldBe PlayerStatus.READY
                upNext.shouldBeNull()
            }
        }

    @Test
    fun `the end loads up next, and never plays it`() =
        runTest {
            val player = player()
            player.tap(TrackId("a"))
            player.play()
            player.tap(TrackId("b"))

            engine.end()
            runCurrent()

            engine.calls.last() shouldBe "load tracks/b.mp3"
            engine.calls.count { it == "play" } shouldBe 1
            player.now().status shouldBe PlayerStatus.READY
        }

    @Test
    fun `pause keeps the position, and play carries on from it`() =
        runTest {
            val player = player()
            player.tap(TrackId("a"))
            player.play()
            engine.advanceTo(40_000)

            player.pause()
            player.now().status shouldBe PlayerStatus.PAUSED
            player.now().positionMs shouldBe 40_000

            player.play()
            player.now().status shouldBe PlayerStatus.PLAYING
            player.now().positionMs shouldBe 40_000
        }

    @Test
    fun `stop returns to the start and keeps the track loaded`() =
        runTest {
            val player = player()
            player.tap(TrackId("a"))
            player.play()
            engine.advanceTo(40_000)

            player.stop()

            with(player.now()) {
                loaded?.title shouldBe "Alpha"
                status shouldBe PlayerStatus.STOPPED
                positionMs shouldBe 0
            }
        }

    @Test
    fun `the end returns to the start as stopped, and never plays on`() =
        runTest {
            val player = player()
            player.tap(TrackId("a"))
            player.play()
            engine.advanceTo(DURATION)

            engine.end()
            runCurrent()

            with(player.now()) {
                loaded?.title shouldBe "Alpha"
                status shouldBe PlayerStatus.STOPPED
                positionMs shouldBe 0
            }
            engine.calls shouldContainExactly listOf("load tracks/a.mp3", "play", "stop")
        }

    @Test
    fun `play with nothing loaded does nothing`() =
        runTest {
            val player = player()

            player.play()
            player.stop()

            engine.calls shouldBe emptyList()
        }

    @Test
    fun `seeking stays within the track`() =
        runTest {
            val player = player()
            player.tap(TrackId("a"))

            player.seekTo(-5)
            player.seekTo(DURATION + 10_000)
            player.seekTo(30_000)

            engine.calls.drop(1) shouldContainExactly listOf("seek 0", "seek $DURATION", "seek 30000")
        }

    @Test
    fun `a flagged track is refused, saying why`() =
        runTest {
            val player = player()
            health.value = mapOf(TrackId("a") to TrackHealth.MISSING, TrackId("b") to TrackHealth.DAMAGED)

            player.tap(TrackId("a")) shouldBe TapResult.Refused("Alpha", TrackHealth.MISSING)
            player.tap(TrackId("b")) shouldBe TapResult.Refused("Bravo", TrackHealth.DAMAGED)

            engine.calls shouldBe emptyList()
            player.now().loaded.shouldBeNull()
        }

    @Test
    fun `a flagged track is not cued while playing either`() =
        runTest {
            val player = player()
            player.tap(TrackId("a"))
            player.play()
            health.value = mapOf(TrackId("b") to TrackHealth.MISSING)

            player.tap(TrackId("b")) shouldBe TapResult.Refused("Bravo", TrackHealth.MISSING)

            player.now().upNext.shouldBeNull()
        }

    @Test
    fun `a track still being checked can be loaded`() =
        runTest {
            val player = player()
            health.value = mapOf(TrackId("a") to TrackHealth.CHECKING)

            player.tap(TrackId("a")) shouldBe TapResult.Loaded
        }

    @Test
    fun `a failure stops cleanly and says so`() =
        runTest {
            val player = player()
            player.tap(TrackId("a"))
            player.play()

            engine.fail()

            with(player.now()) {
                status shouldBe PlayerStatus.STOPPED
                problem shouldBe PlayerProblem.PlaybackFailed("Alpha")
            }
        }

    @Test
    fun `playing again clears the failure`() =
        runTest {
            val player = player()
            player.tap(TrackId("a"))
            engine.fail()

            player.play()

            player.now().problem.shouldBeNull()
        }

    @Test
    fun `renaming the loaded or up next track shows the new title`() =
        runTest {
            val player = player()
            player.tap(TrackId("a"))
            player.play()
            player.tap(TrackId("b"))

            repository.updateDetails(TrackId("a"), "Mr Brightside", track().colour, null, null)
            repository.updateDetails(TrackId("b"), "Encore", track().colour, null, null)

            with(player.now()) {
                loaded?.title shouldBe "Mr Brightside"
                upNext?.title shouldBe "Encore"
                status shouldBe PlayerStatus.PLAYING
            }
            engine.calls shouldContainExactly listOf("load tracks/a.mp3", "play")
        }

    @Test
    fun `only a playing or paused track is busy`() =
        runTest {
            val player = player()
            player.tap(TrackId("a"))
            player.isBusy(TrackId("a")).shouldBeFalse()

            player.play()
            player.isBusy(TrackId("a")).shouldBeTrue()
            player.isBusy(TrackId("b")).shouldBeFalse()

            player.pause()
            player.isBusy(TrackId("a")).shouldBeTrue()
        }

    @Test
    fun `releasing the loaded track unloads it`() =
        runTest {
            val player = player()
            player.tap(TrackId("a"))

            player.release(TrackId("a"))

            engine.calls.last() shouldBe "unload"
            player.now().loaded.shouldBeNull()
        }

    @Test
    fun `releasing the up next track drops it, and the song plays on`() =
        runTest {
            val player = player()
            player.tap(TrackId("a"))
            player.play()
            player.tap(TrackId("b"))

            player.release(TrackId("b"))

            player.now().upNext.shouldBeNull()
            player.now().status shouldBe PlayerStatus.PLAYING
        }

    @Test
    fun `an up next track deleted meanwhile drops out, and stop just stops`() =
        runTest {
            val player = player()
            player.tap(TrackId("a"))
            player.play()
            player.tap(TrackId("b"))
            repository.tracks.update { list -> list.filterNot { it.id == TrackId("b") } }

            player.now().upNext.shouldBeNull()
            player.stop()

            player.now().loaded?.title shouldBe "Alpha"
            player.now().status shouldBe PlayerStatus.STOPPED
        }

    private companion object {
        const val DURATION = 180_000L
    }
}
