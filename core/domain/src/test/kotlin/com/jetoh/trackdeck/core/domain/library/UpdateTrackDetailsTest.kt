package com.jetoh.trackdeck.core.domain.library

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class UpdateTrackDetailsTest {
    private val world = FakeWorld()
    private val repository =
        FakeRepository(
            world,
            listOf(
                track(id = "a", title = "Alpha"),
                track(id = "m", title = "Mr_Brightside_FINAL_v3"),
                track(id = "z", title = "Zulu"),
            ),
        )
    private val update = UpdateTrackDetails(repository)

    private fun stored(id: String) = repository.tracks.value.single { it.id == TrackId(id) }

    @Test
    fun `saving writes title, colour and note together, in one write`() =
        runTest {
            update(TrackId("m"), "Mr Brightside", TileColour.BLUE, null, "capo 2") shouldBe UpdateResult.Saved

            with(stored("m")) {
                title shouldBe "Mr Brightside"
                colour shouldBe TileColour.BLUE
                note shouldBe "capo 2"
            }
            repository.detailWrites shouldBe 1
        }

    @Test
    fun `the title and note are cleaned before saving`() =
        runTest {
            update(TrackId("m"), "  Mr\nBrightside ", TileColour.DEFAULT, null, "   ")

            stored("m").title shouldBe "Mr Brightside"
            stored("m").note.shouldBeNull()
        }

    @Test
    fun `a blank title writes nothing`() =
        runTest {
            update(TrackId("m"), "   ", TileColour.PINK, null, "a note") shouldBe UpdateResult.InvalidTitle

            repository.detailWrites shouldBe 0
            stored("m").colour shouldBe TileColour.DEFAULT
        }

    @Test
    fun `a track that is gone is reported, not created`() =
        runTest {
            update(TrackId("gone"), "Title", TileColour.DEFAULT, null, null) shouldBe UpdateResult.NotFound

            repository.tracks.value.size shouldBe 3
        }

    @Test
    fun `a renamed track moves to its new place in the library`() =
        runTest {
            update(TrackId("m"), "Bravo", TileColour.DEFAULT, null, null)

            sortedForLibrary(repository.all()).map { it.title } shouldContainExactly listOf("Alpha", "Bravo", "Zulu")
        }

    @Test
    fun `other fields are never changed by a save`() =
        runTest {
            val before = stored("m")

            update(TrackId("m"), "Renamed", TileColour.SLATE, null, "note")

            stored("m").copy(title = before.title, colour = before.colour, note = before.note) shouldBe before
        }

    @Test
    fun `the text colour is saved in the same single write`() =
        runTest {
            update(TrackId("m"), "Mr Brightside", TileColour.YELLOW, TileText.WHITE, null)

            stored("m").textColour shouldBe TileText.WHITE
            repository.detailWrites shouldBe 1
        }

    @Test
    fun `saving Automatic clears an earlier text choice`() =
        runTest {
            update(TrackId("m"), "Mr Brightside", TileColour.YELLOW, TileText.WHITE, null)
            update(TrackId("m"), "Mr Brightside", TileColour.YELLOW, null, null)

            stored("m").textColour.shouldBeNull()
            stored("m").tileText() shouldBe TileText.BLACK
        }

    @Test
    fun `a storage error reaches the caller, which keeps the edits`() =
        runTest {
            world.failEditNext += FakeWorld.EditStep.UPDATE

            shouldThrow<FakeWorld.SimulatedCrash> { update(TrackId("m"), "New", TileColour.BLUE, null, null) }
            stored("m").title shouldBe "Mr_Brightside_FINAL_v3"
        }
}
