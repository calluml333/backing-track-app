package com.jetoh.trackdeck.core.domain.sets

import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.playback.Cursor
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

/** Switching sets (SET-8; spec 005, AC-17). */
class ChooseSetTest {
    private val sets = InMemorySets()
    private val player = FakeCursor()
    private val choose = ChooseSet(sets, player)

    @Test
    fun `switching is refused while a song plays or is paused`() =
        runTest {
            player.state.value = Cursor(loaded = TrackId("a"), playing = true)
            choose(SetId("s")) shouldBe Choice.MidSong

            player.state.value = Cursor(loaded = TrackId("a"), paused = true)
            choose(SetId("s")) shouldBe Choice.MidSong

            sets.active.value shouldBe null
        }

    @Test
    fun `switching is allowed when a track is only loaded, or nothing is`() =
        runTest {
            player.state.value = Cursor(loaded = TrackId("a"))
            choose(SetId("s")) shouldBe Choice.Chosen
            sets.active.value shouldBe SetId("s")

            player.state.value = Cursor()
            choose(null) shouldBe Choice.Chosen
            sets.active.value shouldBe null
        }

    @Test
    fun `a storage error says the change failed`() =
        runTest {
            sets.failWrites = true

            choose(SetId("s")) shouldBe Choice.Failed
        }
}
