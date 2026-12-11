package com.jetoh.trackdeck.core.data.library

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.TileText
import com.jetoh.trackdeck.core.domain.library.Track
import com.jetoh.trackdeck.core.domain.library.TrackId
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Instant

/** The Room adapter on a real device (spec 002, AC-12, AC-16; spec 003, AC-8, AC-11, AC-15). CI has no emulator: see the README. */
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

    @Test
    fun findsATrackById() =
        runBlocking<Unit> {
            repository.insert(track("a", "Intro"))

            repository.find(TrackId("a"))?.title shouldBe "Intro"
            repository.find(TrackId("nope")) shouldBe null
        }

    @Test
    fun updatesTitleColourAndNoteTogetherAndNothingElse() =
        runBlocking<Unit> {
            val original = track("a", "Mr_Brightside_FINAL_v3")
            repository.insert(original)
            repository.insert(track("b", "Other"))

            repository.updateDetails(TrackId("a"), "Mr Brightside", TileColour.YELLOW, TileText.WHITE, null) shouldBe
                true

            repository.find(TrackId("a")) shouldBe
                original.copy(
                    title = "Mr Brightside",
                    colour = TileColour.YELLOW,
                    textColour = TileText.WHITE,
                    note = null,
                )
            repository.find(TrackId("b"))?.title shouldBe "Other"
            repository.updateDetails(TrackId("nope"), "X", TileColour.BLUE, null, null) shouldBe false
        }

    @Test
    fun deletesOneTrackAndReturnsIt() =
        runBlocking<Unit> {
            val gone = track("a", "Encore")
            repository.insert(gone)
            repository.insert(track("b", "Kept"))

            repository.delete(TrackId("a")) shouldBe gone

            repository.all().map { it.title } shouldBe listOf("Kept")
            repository.delete(TrackId("a")) shouldBe null
        }

    @Test
    fun everyPaletteColourIsStoredByNameAndAnUnknownNameReadsAsDefault() =
        runBlocking<Unit> {
            TileColour.entries.forEachIndexed { index, colour ->
                repository.insert(track("t$index", "Track $index").copy(colour = colour))
            }
            database.tracks().insert(track("new", "From a newer version").toEntity().copy(colour = "TEAL"))

            repository.all().associate { it.id.value to it.colour } shouldBe
                TileColour.entries.withIndex().associate { "t${it.index}" to it.value } + ("new" to TileColour.DEFAULT)
        }
}
