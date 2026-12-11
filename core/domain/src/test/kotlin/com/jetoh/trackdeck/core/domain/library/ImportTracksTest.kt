package com.jetoh.trackdeck.core.domain.library

import app.cash.turbine.test
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.maps.shouldBeEmpty
import io.kotest.matchers.maps.shouldContainKey
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

// runCurrent() is still marked experimental in kotlinx-coroutines-test.
@OptIn(ExperimentalCoroutinesApi::class)
class ImportTracksTest {
    private val world = FakeWorld()
    private val store = FakeStore(world)
    private val space = FakeSpace(world)
    private val probe = FakeProbe(world, store)
    private var repository = FakeRepository(world)
    private val importer by lazy {
        ImportTracks(repository, store, FakeSourceFiles(world), space, probe, SequentialIds(), FixedClock)
    }

    private fun library() = repository.tracks.value

    private fun finished() = importer.state.value.shouldBeInstanceOf<ImportState.Finished>()

    private fun failure(
        name: String?,
        reason: ImportFailureReason,
    ) = ImportFailure(name, reason)

    @Test
    fun `imports a file with every field set`() =
        runTest {
            val source = world.add("Mr Brightside (backing).mp3", content = "audio:225000")

            importer.run(listOf(source)) shouldBe true

            library() shouldContainExactly
                listOf(
                    Track(
                        id = TrackId("id-1"),
                        title = "Mr Brightside (backing)",
                        fileName = "id-1.mp3",
                        originalName = "Mr Brightside (backing).mp3",
                        durationMs = 225_000,
                        sizeBytes = "audio:225000".length.toLong(),
                        contentHash = "sha:audio:225000",
                        importedAt = FIXED_NOW,
                        trimStartMs = 0,
                        trimEndMs = null,
                        colour = TileColour.DEFAULT,
                        note = null,
                    ),
                )
            store.committed shouldContainKey "id-1.mp3"
            store.staged.shouldBeEmpty()
            probe.probed shouldContainExactly listOf("tracks/id-1.mp3")
            importer.state.value shouldBe ImportState.Finished(1, 0, emptyList(), cancelled = false)
        }

    @Test
    fun `reports progress file by file`() =
        runTest {
            val batch = listOf(world.add("A.wav"), world.add("B.wav", "audio:2000"), world.add("C.wav", "audio:3000"))

            importer.state.test {
                awaitItem() shouldBe ImportState.Idle
                launch { importer.run(batch) }
                awaitItem() shouldBe ImportState.Running(current = 1, total = 3, imported = 0)
                awaitItem() shouldBe ImportState.Running(current = 2, total = 3, imported = 1)
                awaitItem() shouldBe ImportState.Running(current = 3, total = 3, imported = 2)
                awaitItem() shouldBe ImportState.Finished(3, 0, emptyList(), cancelled = false)
            }
        }

    @Test
    fun `a failure of each kind fails only that file`() =
        runTest {
            val batch =
                listOf(
                    world.add("Good one.wav", "audio:1000"),
                    world.add("Vanished.wav", describable = false),
                    world.add("Revoked.wav", readable = false),
                    world.add("Notes.mp3", "text"),
                    world.add("Broken.flac", "broken"),
                    world.add("Empty.mp3", "audio:0"),
                    world.add("Good two.ogg", "audio:2000"),
                )

            importer.run(batch)

            library().map { it.title } shouldContainExactly listOf("Good one", "Good two")
            finished().failures shouldContainExactly
                listOf(
                    failure(null, ImportFailureReason.UNREADABLE),
                    failure("Revoked.wav", ImportFailureReason.UNREADABLE),
                    failure("Notes.mp3", ImportFailureReason.UNSUPPORTED_FORMAT),
                    failure("Broken.flac", ImportFailureReason.DAMAGED),
                    failure("Empty.mp3", ImportFailureReason.DAMAGED),
                )
            finished().imported shouldBe 2
            store.staged.shouldBeEmpty()
            store.committed.keys shouldBe setOf("id-1.wav", "id-6.ogg")
        }

    @Test
    fun `a file that is known not to fit fails before copying`() =
        runTest {
            world.spaceAnswer = false

            importer.run(listOf(world.add("Huge.wav")))

            finished().failures shouldContainExactly listOf(failure("Huge.wav", ImportFailureReason.NO_SPACE))
            store.stageCalls shouldBe 0
            library().shouldBeEmpty()
        }

    @Test
    fun `running out of space during the copy fails that file cleanly`() =
        runTest {
            world.spaceAnswer = null // Android couldn't tell in advance
            world.diskFullDuringCopy = true

            importer.run(listOf(world.add("Huge.wav")))

            finished().failures shouldContainExactly listOf(failure("Huge.wav", ImportFailureReason.NO_SPACE))
            store.staged.shouldBeEmpty()
            store.committed.shouldBeEmpty()
        }

    @Test
    fun `a file of unknown size is copied without asking about space`() =
        runTest {
            importer.run(listOf(world.add("Cloud.mp3", sizeKnown = false)))

            space.calls shouldBe 0
            library().map { it.title } shouldContainExactly listOf("Cloud")
        }

    @Test
    fun `cancel between files keeps what finished and skips the rest`() =
        runTest {
            val batch = listOf(world.add("A.wav"), world.add("B.wav", "audio:2"), world.add("C.wav", "audio:3"))
            world.onInsert = { importer.cancel() }

            importer.run(batch)

            library().map { it.title } shouldContainExactly listOf("A")
            store.stageCalls shouldBe 1
            finished() shouldBe ImportState.Finished(1, 0, emptyList(), cancelled = true)
        }

    @Test
    fun `cancel during a copy discards that copy and stops`() =
        runTest {
            val second = world.add("B.wav", "audio:2")
            val batch = listOf(world.add("A.wav"), second, world.add("C.wav", "audio:3"))
            world.onStage = { if (it == second) importer.cancel() }

            importer.run(batch)

            library().map { it.title } shouldContainExactly listOf("A")
            store.staged.shouldBeEmpty()
            store.committed.keys shouldBe setOf("id-1.wav")
            probe.probed shouldContainExactly listOf("tracks/id-1.wav")
            finished() shouldBe ImportState.Finished(1, 0, emptyList(), cancelled = true)
        }

    @Test
    fun `the state shows cancelling while the current file finishes`() =
        runTest {
            val batch = listOf(world.add("A.wav"), world.add("B.wav", "audio:2"))
            var seen: ImportState? = null
            world.onStage = {
                importer.cancel()
                seen = importer.state.value
            }

            importer.run(batch)

            seen shouldBe ImportState.Running(current = 1, total = 2, imported = 0, cancelling = true)
        }

    private suspend fun TestScope.runUntilQuestion(batch: List<SourceRef>): ImportState.AwaitingDuplicateDecision {
        backgroundScope.launch { importer.run(batch) }
        runCurrent()
        return importer.state.value.shouldBeInstanceOf<ImportState.AwaitingDuplicateDecision>()
    }

    private fun existingIntro() = track(id = "old", title = "Intro", contentHash = "sha:audio:1000")

    @Test
    fun `asks once about files already in the library, after the rest are imported`() =
        runTest {
            repository = FakeRepository(world, listOf(existingIntro()))
            val batch = listOf(world.add("Intro copy.wav", "audio:1000"), world.add("New.wav", "audio:5"))

            val question = runUntilQuestion(batch)

            question.duplicates shouldContainExactly listOf(Duplicate("Intro copy.wav", "Intro"))
            library().map { it.title } shouldContainExactly listOf("Intro", "New")
        }

    @Test
    fun `skip duplicates removes their copies`() =
        runTest {
            repository = FakeRepository(world, listOf(existingIntro()))
            runUntilQuestion(listOf(world.add("Intro copy.wav", "audio:1000"), world.add("New.wav", "audio:5")))

            importer.resolveDuplicates(importAnyway = false)
            runCurrent()

            finished() shouldBe ImportState.Finished(1, skippedDuplicates = 1, emptyList(), cancelled = false)
            library().map { it.title } shouldContainExactly listOf("Intro", "New")
            store.staged.shouldBeEmpty()
        }

    @Test
    fun `import anyway adds the duplicates as separate tracks`() =
        runTest {
            repository = FakeRepository(world, listOf(existingIntro()))
            runUntilQuestion(listOf(world.add("Intro copy.wav", "audio:1000")))

            importer.resolveDuplicates(importAnyway = true)
            runCurrent()

            finished() shouldBe ImportState.Finished(1, 0, emptyList(), cancelled = false)
            library().map { it.title } shouldContainExactly listOf("Intro", "Intro copy")
            store.committed.keys shouldBe setOf("id-1.wav")
            store.staged.shouldBeEmpty()
        }

    @Test
    fun `cancel at the duplicate question means skip`() =
        runTest {
            repository = FakeRepository(world, listOf(existingIntro()))
            runUntilQuestion(listOf(world.add("Intro copy.wav", "audio:1000")))

            importer.cancel()
            runCurrent()

            finished() shouldBe ImportState.Finished(0, skippedDuplicates = 1, emptyList(), cancelled = false)
            store.staged.shouldBeEmpty()
        }

    @Test
    fun `the same file twice in one batch counts as a duplicate`() =
        runTest {
            val question = runUntilQuestion(listOf(world.add("A.wav", "audio:7"), world.add("A (1).wav", "audio:7")))

            question.duplicates shouldContainExactly listOf(Duplicate("A (1).wav", "A"))
        }

    @Test
    fun `files that differ by one byte are not duplicates`() =
        runTest {
            importer.run(listOf(world.add("A.wav", "audio:7000"), world.add("B.wav", "audio:7001")))

            finished() shouldBe ImportState.Finished(2, 0, emptyList(), cancelled = false)
        }

    @ParameterizedTest
    @EnumSource(FakeWorld.Step::class)
    internal fun `a failure at any step never leaves a track without its file`(step: FakeWorld.Step) =
        runTest {
            world.failNext += step

            importer.run(listOf(world.add("First.wav", "audio:1"), world.add("Second.wav", "audio:2")))

            library().forEach { store.committed shouldContainKey it.fileName }
            store.staged.shouldBeEmpty()
            library().map { it.title } shouldContainExactly listOf("Second")
            finished().failures.map { it.reason } shouldContainExactly listOf(ImportFailureReason.UNREADABLE)
        }

    @Test
    fun `a failed insert leaves only an orphan file, which startup cleanup removes`() =
        runTest {
            world.failNext += FakeWorld.Step.INSERT

            importer.run(listOf(world.add("First.wav")))

            library().shouldBeEmpty()
            store.committed.keys shouldBe setOf("id-1.wav")
            store.cleanUp(keep = library().map { it.fileName }.toSet())
            store.committed.shouldBeEmpty()
        }

    @Test
    fun `an empty batch does nothing`() =
        runTest {
            importer.run(emptyList()) shouldBe false
            importer.state.value shouldBe ImportState.Idle
        }

    @Test
    fun `only one batch runs at a time`() =
        runTest {
            repository = FakeRepository(world, listOf(existingIntro()))
            runUntilQuestion(listOf(world.add("Intro copy.wav", "audio:1000")))

            importer.run(listOf(world.add("Other.wav"))) shouldBe false
        }

    @Test
    fun `acknowledging a finished import returns to idle`() =
        runTest {
            importer.run(listOf(world.add("A.wav")))

            importer.acknowledge()

            importer.state.value shouldBe ImportState.Idle
        }
}
