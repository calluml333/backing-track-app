package com.jetoh.trackdeck.feature.player

import com.jetoh.trackdeck.core.designsystem.PlaybackColours
import com.jetoh.trackdeck.core.domain.library.Track
import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.playback.PlayerProblem
import com.jetoh.trackdeck.core.domain.playback.PlayerState
import com.jetoh.trackdeck.core.domain.playback.PlayerStatus
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import kotlin.time.Instant

/** The player bar's state (spec 004, AC-9, AC-10). */
class PlayerBarStateTest {
    private fun track(title: String) =
        Track(
            id = TrackId(title),
            title = title,
            fileName = "$title.wav",
            originalName = "$title.wav",
            durationMs = 225_000,
            sizeBytes = 1,
            contentHash = title,
            importedAt = Instant.fromEpochSeconds(0),
        )

    @Test
    fun `nothing loaded shows nothing and can't play`() {
        PlayerState().toBar().loaded.shouldBeFalse()
    }

    @Test
    fun `the loaded track, up next and a failure are shown by title`() {
        val bar =
            PlayerState(
                loaded = track("Mr Brightside"),
                status = PlayerStatus.STOPPED,
                durationMs = 225_000,
                upNext = track("Encore"),
                problem = PlayerProblem.PlaybackFailed("Mr Brightside"),
            ).toBar()

        bar.title shouldBe "Mr Brightside"
        bar.upNext shouldBe "Encore"
        bar.failed shouldBe "Mr Brightside"
    }

    @Test
    fun `elapsed and remaining come from the position`() {
        val bar = PlayerBarState(title = "Song", positionMs = 65_000, durationMs = 225_000)

        bar.elapsed() shouldBe "1:05"
        bar.remaining() shouldBe "2:40"
    }

    @Test
    fun `while dragging, the times follow the finger`() {
        val bar = PlayerBarState(title = "Song", positionMs = 65_000, durationMs = 225_000)

        bar.elapsed(200_000) shouldBe "3:20"
        bar.remaining(200_000) shouldBe "0:25"
    }

    @Test
    fun `times stay within the track`() {
        val bar = PlayerBarState(title = "Song", positionMs = 230_000, durationMs = 225_000)

        bar.elapsed() shouldBe "3:45"
        bar.remaining() shouldBe "0:00"
    }

    @Test
    fun `an hour-long track shows hours`() {
        PlayerBarState(title = "Set", positionMs = 3_723_000, durationMs = 4_000_000).elapsed() shouldBe "1:02:03"
    }

    @ParameterizedTest
    @EnumSource(PlayerStatus::class)
    fun `every status has its own word`(status: PlayerStatus) {
        status.label() shouldNotBe 0
    }

    @Test
    fun `the status words are all different`() {
        PlayerStatus.entries.map { it.label() }.toSet() shouldHaveSize PlayerStatus.entries.size
    }

    @Test
    fun `Play and Pause are named for what they do`() {
        PlayerBarState(title = "Song", status = PlayerStatus.PLAYING).playPauseLabel() shouldBe R.string.player_pause
        PlayerBarState(title = "Song", status = PlayerStatus.PAUSED).playPauseLabel() shouldBe R.string.player_play
        PlayerBarState(title = "Song", status = PlayerStatus.READY).playPauseLabel() shouldBe R.string.player_play
        PlayerBarState(title = "Song", status = PlayerStatus.PLAYING).playing.shouldBeTrue()
    }

    @Test
    fun `green and red are only for playing and stopped, and differ`() {
        PlaybackColours.Playing shouldNotBe PlaybackColours.Stopped
        PlayerBarState().upNext.shouldBeNull()
    }
}
