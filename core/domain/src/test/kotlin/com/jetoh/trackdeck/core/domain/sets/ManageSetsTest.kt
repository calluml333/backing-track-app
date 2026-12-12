package com.jetoh.trackdeck.core.domain.sets

import com.jetoh.trackdeck.core.domain.library.FixedClock
import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.library.track
import com.jetoh.trackdeck.core.domain.playback.Cursor
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

/** Creating, renaming, duplicating and deleting sets (spec 005, AC-1 to AC-4). */
class ManageSetsTest {
    private val library = listOf(track("a"), track("b")).associateBy { it.id }
    private val sets = InMemorySets(library)
    private val player = FakeCursor()
    private val manage = ManageSets(sets, SequentialSetIds(), FixedClock, player)

    @Test
    fun `a new set is empty and becomes the active one`() =
        runTest {
            manage.create(" Friday ") shouldBe SetChange.Done(SetId("set-1"))

            sets.sets.value
                .single()
                .name shouldBe "Friday"
            sets.active.value shouldBe SetId("set-1")
            sets
                .observeActive()
                .first()!!
                .entries
                .shouldBeEmpty()
        }

    @Test
    fun `while a song plays or is paused, a new set is made but the active set stays`() =
        runTest {
            manage.create("Friday")
            player.state.value = Cursor(loaded = TrackId("a"), paused = true)

            manage.create("Saturday") shouldBe SetChange.NotActive(SetId("set-2"))

            sets.sets.value.map { it.name } shouldBe listOf("Friday", "Saturday")
            sets.active.value shouldBe SetId("set-1")
        }

    @Test
    fun `a blank or taken name is refused, and nothing is made`() =
        runTest {
            manage.create("Friday")

            manage.create("  ") shouldBe SetChange.Blank
            manage.create("FRIDAY") shouldBe SetChange.NameTaken("FRIDAY")
            sets.sets.value.size shouldBe 1
        }

    @Test
    fun `a set can be renamed, even to a new case of its own name`() =
        runTest {
            manage.create("Friday")
            manage.create("Saturday")

            manage.rename(SetId("set-1"), "FRIDAY") shouldBe SetChange.Done(SetId("set-1"))
            manage.rename(SetId("set-1"), "saturday") shouldBe SetChange.NameTaken("saturday")
            sets.sets.value
                .first()
                .name shouldBe "FRIDAY"
        }

    @Test
    fun `a duplicate has the same tracks in the same order, and doesn't become active`() =
        runTest {
            manage.create("Friday")
            sets.addTracks(SetId("set-1"), listOf(TrackId("b"), TrackId("a")))

            manage.duplicate(SetId("set-1")) shouldBe SetChange.Done(SetId("set-2"))

            sets.sets.value
                .last()
                .name shouldBe "Friday (copy)"
            sets.rows.value
                .getValue(SetId("set-2"))
                .map { it.first } shouldBe listOf(TrackId("b"), TrackId("a"))
            sets.active.value shouldBe SetId("set-1")
        }

    @Test
    fun `deleting the active set leaves no set active`() =
        runTest {
            manage.create("Friday")

            manage.delete(SetId("set-1")) shouldBe SetChange.Done(SetId("set-1"))

            sets.sets.value.shouldBeEmpty()
            sets.active.value shouldBe null
        }

    @Test
    fun `a storage error says the change failed`() =
        runTest {
            sets.failWrites = true

            manage.create("Friday") shouldBe SetChange.Failed
        }
}
