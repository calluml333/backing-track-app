package com.jetoh.trackdeck.feature.sets

import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.playback.Cursor
import com.jetoh.trackdeck.core.domain.sets.ChooseSet
import com.jetoh.trackdeck.core.domain.sets.ManageSets
import com.jetoh.trackdeck.core.domain.sets.SetId
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** The list of sets (spec 005, AC-1 to AC-5, AC-17). */
@OptIn(ExperimentalCoroutinesApi::class) // Dispatchers.setMain is still marked experimental.
class SetsViewModelTest {
    private val library = listOf(track("a", durationMs = 90_000), track("b", durationMs = 30_000))
    private val sets = FakeSets(library)
    private val player = FakeCursor()
    private val viewModel by lazy {
        SetsViewModel(sets, ManageSets(sets, SequentialSetIds(), FixedClock, player), ChooseSet(sets, player))
    }
    private val messages = mutableListOf<SetMessage>()

    @BeforeEach
    fun mainDispatcher() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun resetMainDispatcher() = Dispatchers.resetMain()

    private fun TestScope.collect() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }
        backgroundScope.launch(
            UnconfinedTestDispatcher(testScheduler),
        ) { viewModel.messages.collect { messages += it } }
    }

    private fun create(name: String) {
        viewModel.newSet()
        viewModel.submitName(name)
    }

    @Test
    fun `sets are listed by name with their count, total and the active one`() =
        runTest {
            collect()
            create("wedding")
            create("Friday")
            sets.addTracks(SetId("set-2"), listOf(TrackId("a"), TrackId("b")))

            viewModel.state.value.sets shouldBe
                listOf(
                    SetListRow(SetId("set-2"), "Friday", 2, "2:00", active = true),
                    SetListRow(SetId("set-1"), "wedding", 0, "0:00", active = false),
                )
        }

    @Test
    fun `a new set closes the dialog and shows the set`() =
        runTest {
            collect()

            create(" Friday ")

            viewModel.state.value.nameDialog
                .shouldBeNull()
            sets.names() shouldBe listOf("Friday")
            messages shouldBe listOf(SetMessage.ShowSet)
        }

    @Test
    fun `a blank or taken name keeps the dialog open with the error`() =
        runTest {
            collect()
            create("Friday")

            create("  ")
            viewModel.state.value.nameDialog!!
                .error shouldBe NameError.Blank

            viewModel.submitName("FRIDAY")
            viewModel.state.value.nameDialog!!
                .error shouldBe NameError.Taken("FRIDAY")
            sets.names() shouldBe listOf("Friday")
        }

    @Test
    fun `renaming to another set's name is refused inline`() =
        runTest {
            collect()
            create("Friday")
            create("Saturday")

            viewModel.rename(
                viewModel.state.value.sets
                    .first(),
            )
            viewModel.state.value.nameDialog shouldBe NameDialog(SetId("set-1"), "Friday")
            viewModel.submitName("saturday")
            viewModel.state.value.nameDialog!!
                .error shouldBe NameError.Taken("saturday")

            viewModel.submitName("Friday gig")
            sets.names() shouldBe listOf("Friday gig", "Saturday")
        }

    @Test
    fun `choosing a set mid-song says to stop the track, and nothing changes`() =
        runTest {
            collect()
            create("Friday")
            create("Saturday")
            messages.clear()
            player.state.value = Cursor(loaded = TrackId("a"), playing = true)

            viewModel.choose(SetId("set-1"))

            messages shouldBe listOf(SetMessage.MidSong)
            sets.active.value shouldBe SetId("set-2")
        }

    @Test
    fun `choosing a set when nothing plays makes it active and shows it`() =
        runTest {
            collect()
            create("Friday")
            create("Saturday")
            messages.clear()

            viewModel.choose(SetId("set-1"))

            messages shouldBe listOf(SetMessage.ShowSet)
            sets.active.value shouldBe SetId("set-1")
        }

    @Test
    fun `a duplicate is listed as a copy`() =
        runTest {
            collect()
            create("Friday")

            viewModel.duplicate(SetId("set-1"))

            viewModel.state.value.sets
                .map { it.name } shouldBe listOf("Friday", "Friday (copy)")
        }

    @Test
    fun `delete asks first, then removes the set`() =
        runTest {
            collect()
            create("Friday")
            val row =
                viewModel.state.value.sets
                    .single()

            viewModel.askDelete(row)
            viewModel.state.value.deleting shouldBe row
            viewModel.confirmDelete()

            viewModel.state.value.deleting
                .shouldBeNull()
            viewModel.state.value.sets shouldBe emptyList()
            sets.active.value.shouldBeNull()
        }
}
