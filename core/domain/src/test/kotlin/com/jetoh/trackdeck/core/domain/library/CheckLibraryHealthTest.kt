package com.jetoh.trackdeck.core.domain.library

import app.cash.turbine.test
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class CheckLibraryHealthTest {
    private val world = FakeWorld()
    private val store = FakeStore(world)
    private val probe = FakeProbe(world, store)

    /** A track whose private file holds [content], unless [onDisk] is false. */
    private fun stored(
        id: String,
        title: String = id,
        content: String = "audio:1000",
        onDisk: Boolean = true,
    ): Track {
        if (onDisk) store.committed["$id.wav"] = content
        return track(id = id, title = title, fileName = "$id.wav", sizeBytes = content.length.toLong())
    }

    private fun checker(vararg tracks: Track) = CheckLibraryHealth(FakeRepository(world, tracks.toList()), store, probe)

    @Test
    fun `flags missing and damaged files and passes healthy ones`() =
        runTest {
            val healthy = stored("healthy")
            val missing = stored("missing", onDisk = false)
            val resized = stored("resized").also { store.committed["resized.wav"] = "audio:1000 plus extra" }
            val replaced = stored("replaced", content = "textxxxxxx") // same size as "audio:1000", not audio
            val corrupt = stored("corrupt", content = "brokenxxxx")
            val checker = checker(healthy, missing, resized, replaced, corrupt)

            checker.run()

            checker.health.value shouldBe
                mapOf(
                    healthy.id to TrackHealth.OK,
                    missing.id to TrackHealth.MISSING,
                    resized.id to TrackHealth.DAMAGED,
                    replaced.id to TrackHealth.DAMAGED,
                    corrupt.id to TrackHealth.DAMAGED,
                )
        }

    @Test
    fun `a probe that throws counts as damaged and the check carries on`() =
        runTest {
            val first = stored("a", title = "A")
            val second = stored("b", title = "B")
            world.failNext += FakeWorld.Step.PROBE
            val checker = checker(first, second)

            checker.run()

            checker.health.value shouldBe mapOf(first.id to TrackHealth.DAMAGED, second.id to TrackHealth.OK)
        }

    @Test
    fun `results arrive one by one in library order`() =
        runTest {
            val bravo = stored("b", title = "Bravo")
            val alpha = stored("a", title = "alpha", onDisk = false)
            val checker = checker(bravo, alpha)

            checker.health.test {
                awaitItem() shouldBe emptyMap()
                launch { checker.run() }
                awaitItem() shouldBe mapOf(alpha.id to TrackHealth.CHECKING, bravo.id to TrackHealth.CHECKING)
                awaitItem() shouldBe mapOf(alpha.id to TrackHealth.MISSING, bravo.id to TrackHealth.CHECKING)
                awaitItem() shouldBe mapOf(alpha.id to TrackHealth.MISSING, bravo.id to TrackHealth.OK)
            }
        }

    @Test
    fun `a fixed file is ok at the next check`() =
        runTest {
            val track = stored("a", onDisk = false)
            val repository = FakeRepository(world, listOf(track))
            CheckLibraryHealth(repository, store, probe).run()

            store.committed["a.wav"] = "audio:1000"
            val nextStart = CheckLibraryHealth(repository, store, probe)
            nextStart.run()

            nextStart.health.value shouldBe mapOf(track.id to TrackHealth.OK)
        }

    @Test
    fun `the check never changes or removes tracks or files`() =
        runTest {
            val tracks = listOf(stored("ok"), stored("gone", onDisk = false), stored("bad", content = "brokenxxxx"))
            val repository = FakeRepository(world, tracks)
            val filesBefore = store.committed.toMap()

            CheckLibraryHealth(repository, store, probe).run()

            repository.tracks.value shouldBe tracks
            store.committed shouldBe filesBefore
        }
}
