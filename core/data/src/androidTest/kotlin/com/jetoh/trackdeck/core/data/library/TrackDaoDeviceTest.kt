package com.jetoh.trackdeck.core.data.library

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.Track
import com.jetoh.trackdeck.core.domain.library.TrackId
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Instant

/** The Room adapter on a real device (spec 002, AC-12, AC-16). CI has no emulator: see the README. */
@RunWith(AndroidJUnit4::class)
class TrackDaoDeviceTest {
    private val database =
        Room
            .inMemoryDatabaseBuilder(
                InstrumentationRegistry.getInstrumentation().targetContext,
                TrackDatabase::class.java,
            ).build()
    private val repository = RoomTrackRepository(database.tracks())

    @After
    fun close() = database.close()

    private fun track(
        id: String,
        title: String,
        hash: String = "hash-$id",
    ) = Track(
        id = TrackId(id),
        title = title,
        fileName = "$id.wav",
        originalName = "$title.wav",
        durationMs = 1_000,
        sizeBytes = 16_078,
        contentHash = hash,
        importedAt = Instant.fromEpochMilliseconds(1_797_000_000_000),
        note = "note $id",
        colour = TileColour.DEFAULT,
    )

    @Test
    fun storesAndReadsBackEveryField() =
        runBlocking<Unit> {
            val original = track("a", "Intro")
            repository.insert(original)

            repository.all() shouldBe listOf(original)
        }

    @Test
    fun observesTracksInLibraryOrder() =
        runBlocking<Unit> {
            repository.insert(track("1", "charlie"))
            repository.insert(track("2", "Alpha"))
            repository.insert(track("3", "bravo"))

            repository.observeAll().first().map { it.title } shouldBe listOf("Alpha", "bravo", "charlie")
        }

    @Test
    fun findsATrackByContentHash() =
        runBlocking<Unit> {
            repository.insert(track("a", "Intro", hash = "abc"))

            repository.findByHash("abc")?.title shouldBe "Intro"
            repository.findByHash("nope") shouldBe null
        }
}
