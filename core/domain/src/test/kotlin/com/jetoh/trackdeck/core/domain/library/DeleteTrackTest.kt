package com.jetoh.trackdeck.core.domain.library

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.maps.shouldContainKey
import io.kotest.matchers.maps.shouldNotContainKey
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class DeleteTrackTest {
    private val world = FakeWorld()
    private val store = FakeStore(world)
    private val repository =
        FakeRepository(
            world,
            listOf(
                track(id = "keep", fileName = "keep.wav"),
                track(id = "gone", title = "Encore", fileName = "gone.mp3"),
            ),
        )
    private var sets: (TrackId) -> List<String> = { emptyList() }
    private val playback = FakePlayback()
    private val delete = DeleteTrack(repository, store, playback) { sets(it) }

    init {
        store.committed["keep.wav"] = "audio:1000"
        store.committed["gone.mp3"] = "audio:2000"
    }

    private fun library() = repository.tracks.value.map { it.id.value }

    @Test
    fun `deleting removes the track and then its file`() =
        runTest {
            delete(TrackId("gone")) shouldBe DeleteResult.Deleted("Encore")

            library() shouldContainExactly listOf("keep")
            store.committed shouldNotContainKey "gone.mp3"
            store.committed shouldContainKey "keep.wav"
        }

    @Test
    fun `the row goes before the file, so a track never loses its file`() =
        runTest {
            world.failEditNext += FakeWorld.EditStep.DELETE_ROW

            shouldThrow<FakeWorld.SimulatedCrash> { delete(TrackId("gone")) }

            library() shouldContainExactly listOf("keep", "gone")
            store.committed shouldContainKey "gone.mp3"
            store.deleted.shouldBeEmpty()
        }

    @Test
    fun `a file that can't be deleted doesn't stop the delete, and startup cleanup removes it`() =
        runTest {
            world.failEditNext += FakeWorld.EditStep.DELETE_FILE

            delete(TrackId("gone")).shouldBeInstanceOf<DeleteResult.Deleted>()
            library() shouldContainExactly listOf("keep")
            store.committed shouldContainKey "gone.mp3"

            CleanUpTrackFiles(repository, store)()

            store.committed.keys shouldBe setOf("keep.wav")
        }

    @Test
    fun `a flagged track whose file is already missing can still be deleted`() =
        runTest {
            store.committed.remove("gone.mp3")

            delete(TrackId("gone")) shouldBe DeleteResult.Deleted("Encore")
            library() shouldContainExactly listOf("keep")
        }

    @Test
    fun `deleting a track that is already gone changes nothing`() =
        runTest {
            delete(TrackId("nope")) shouldBe DeleteResult.NotFound

            library() shouldContainExactly listOf("keep", "gone")
            store.deleted.shouldBeEmpty()
        }

    @Test
    fun `the sets to warn about come from the track's usage`() =
        runTest {
            sets = { if (it == TrackId("gone")) listOf("Friday gig", "Wedding") else emptyList() }

            delete.setsContaining(TrackId("gone")) shouldContainExactly listOf("Friday gig", "Wedding")
            delete.setsContaining(TrackId("keep")).shouldBeEmpty()
        }

    @Test
    fun `after a delete, the same file imports again without a duplicate question`() =
        runTest {
            val importer =
                ImportTracks(
                    repository,
                    store,
                    FakeSourceFiles(world),
                    FakeSpace(world),
                    FakeProbe(world, store),
                    SequentialIds(),
                    FixedClock,
                )
            importer.run(listOf(world.add("Encore.mp3", "audio:2000")))
            importer.state.value shouldBe ImportState.Finished(1, 0, emptyList(), cancelled = false)
            val copy = repository.tracks.value.last()

            delete(copy.id)
            importer.acknowledge()
            importer.run(listOf(world.add("Encore.mp3", "audio:2000")))

            importer.state.value shouldBe ImportState.Finished(1, 0, emptyList(), cancelled = false)
            repository.tracks.value.map { it.title } shouldContainExactly listOf("Song", "Encore", "Encore")
        }

    @Test
    fun `a playing or paused track is never deleted`() =
        runTest {
            playback.busy = setOf(TrackId("gone"))

            delete(TrackId("gone")) shouldBe DeleteResult.InUse

            library() shouldContainExactly listOf("keep", "gone")
            store.committed shouldContainKey "gone.mp3"
            playback.released.shouldBeEmpty()
        }

    @Test
    fun `a loaded track that is silent is unloaded, then deleted`() =
        runTest {
            delete(TrackId("gone")) shouldBe DeleteResult.Deleted("Encore")

            playback.released shouldContainExactly listOf(TrackId("gone"))
        }
}

/** The player, as delete sees it (spec 004, AC-24). */
internal class FakePlayback : TrackInPlayback {
    var busy = emptySet<TrackId>()
    val released = mutableListOf<TrackId>()

    override fun isBusy(id: TrackId) = id in busy

    override fun release(id: TrackId) {
        released += id
    }
}
