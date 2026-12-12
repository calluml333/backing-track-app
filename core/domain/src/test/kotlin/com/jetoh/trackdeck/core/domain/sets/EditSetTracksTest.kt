package com.jetoh.trackdeck.core.domain.sets

import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.library.track
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

/** Adding, removing and Undo (spec 005, AC-6 to AC-8). */
class EditSetTracksTest {
    private val sets = InMemorySets(listOf(track("a"), track("b"), track("c")).associateBy { it.id })
    private val edit = EditSetTracks(sets)
    private val set = SetId("s")

    private fun order() =
        sets.rows.value[set]
            .orEmpty()
            .sortedBy { it.second }
            .map { it.first.value }

    @Test
    fun `tracks are added to the end in the given order, once each`() =
        runTest {
            edit.add(set, listOf(TrackId("b"))) shouldBe TrackEdit.Done
            edit.add(set, listOf(TrackId("c"), TrackId("b"), TrackId("a")))

            order() shouldBe listOf("b", "c", "a")
        }

    @Test
    fun `Undo puts a removed track back where it was`() =
        runTest {
            edit.add(set, listOf(TrackId("a"), TrackId("b"), TrackId("c")))

            val removed = edit.remove(set, TrackId("b")) as TrackEdit.Removed
            order() shouldBe listOf("a", "c")

            edit.undo(removed.undo) shouldBe TrackEdit.Done
            order() shouldBe listOf("a", "b", "c")
        }

    @Test
    fun `a storage error says the change failed`() =
        runTest {
            sets.failWrites = true

            edit.add(set, listOf(TrackId("a"))) shouldBe TrackEdit.Failed
            edit.remove(set, TrackId("a")) shouldBe TrackEdit.Failed
        }
}
