package com.jetoh.trackdeck.core.data.library

import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.Track
import com.jetoh.trackdeck.core.domain.library.TrackId
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import kotlin.time.Instant

class TrackEntityTest {
    private val track =
        Track(
            id = TrackId("3f2a"),
            title = "Mr Brightside (backing)",
            fileName = "3f2a.mp3",
            originalName = "Mr Brightside (backing).mp3",
            durationMs = 225_000,
            sizeBytes = 3_600_000,
            contentHash = "ab12",
            importedAt = Instant.fromEpochMilliseconds(1_797_000_000_123),
            trimStartMs = 1_500,
            trimEndMs = 220_000,
            colour = TileColour.DEFAULT,
            note = "Capo 2",
        )

    @Test
    fun `every field survives a round trip through the table`() {
        track.toEntity().toTrack() shouldBe track
    }

    @Test
    fun `optional fields survive as null`() {
        val plain = track.copy(trimEndMs = null, note = null)
        plain.toEntity().toTrack() shouldBe plain
    }

    @Test
    fun `columns hold plain values`() {
        val row = track.toEntity()
        row.colour shouldBe "DEFAULT"
        row.importedAtEpochMs shouldBe 1_797_000_000_123
    }

    @Test
    fun `a colour this version doesn't know reads as the default`() {
        track
            .toEntity()
            .copy(colour = "TEAL")
            .toTrack()
            .colour shouldBe TileColour.DEFAULT
    }
}
