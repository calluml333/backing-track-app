package com.jetoh.trackdeck.core.domain.library

import io.kotest.matchers.maps.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class CleanUpTrackFilesTest {
    private val world = FakeWorld()
    private val store = FakeStore(world)

    @Test
    fun `removes staged copies and orphans, and keeps every referenced file`() =
        runTest {
            val repository = FakeRepository(world, listOf(track(id = "kept", fileName = "kept.wav")))
            store.committed["kept.wav"] = "audio:1000"
            store.committed["orphan.mp3"] = "audio:1000"
            store.staged["half.flac"] = "audio:1"

            CleanUpTrackFiles(repository, store)()

            store.committed.keys shouldBe setOf("kept.wav")
            store.staged.shouldBeEmpty()
        }

    @Test
    fun `an empty library leaves no files`() =
        runTest {
            store.committed["orphan.mp3"] = "audio:1000"

            CleanUpTrackFiles(FakeRepository(world), store)()

            store.committed.shouldBeEmpty()
        }
}
