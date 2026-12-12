package com.jetoh.trackdeck.core.data.sets

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jetoh.trackdeck.core.data.library.RoomTrackRepository
import com.jetoh.trackdeck.core.data.library.TrackDatabase
import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.Track
import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.sets.SetId
import com.jetoh.trackdeck.core.domain.sets.TrackSet
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Clock
import kotlin.time.Instant

/** Sets against the real schema: keys, cascades, positions and the active set (spec 005; ADR-0009). */
@RunWith(AndroidJUnit4::class)
class SetDaoDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private var database = open()
    private var tracks = RoomTrackRepository(database.tracks())
    private var sets = RoomSetRepository(database.sets(), database.setEntries(), FixedClock)

    private fun open() = Room.databaseBuilder(context, TrackDatabase::class.java, TEST_DB).build()

    /** Closes and opens the database again, as a restart would (AC-13, AC-16). */
    private fun reopen() {
        database.close()
        database = open()
        tracks = RoomTrackRepository(database.tracks())
        sets = RoomSetRepository(database.sets(), database.setEntries(), FixedClock)
    }

    @Before
    fun library() =
        runBlocking<Unit> {
            listOf("a" to 200_000L, "b" to 100_000L, "c" to 60_000L).forEach { (id, ms) ->
                tracks.insert(track(id, ms))
            }
        }

    @After
    fun delete() {
        database.close()
        context.deleteDatabase(TEST_DB)
    }

    private fun track(
        id: String,
        durationMs: Long,
    ) = Track(
        id = TrackId(id),
        title = "Song $id",
        fileName = "$id.wav",
        originalName = "Song $id.wav",
        durationMs = durationMs,
        sizeBytes = 1_000,
        contentHash = "hash-$id",
        importedAt = Instant.fromEpochMilliseconds(0),
        colour = TileColour.DEFAULT,
    )

    private fun set(
        id: String,
        name: String,
    ) = TrackSet(SetId(id), name, Instant.fromEpochMilliseconds(0), Instant.fromEpochMilliseconds(0))

    @Test
    fun aSecondSetWithTheSameNameIsRefusedAndARenameMovesTheKey() =
        runBlocking<Unit> {
            sets.create(set("s1", "Friday"))

            shouldThrow<SQLiteConstraintException> { sets.create(set("s2", " friday ")) }

            sets.rename(SetId("s1"), "Saturday")
            sets.create(set("s2", "Friday"))
            sets.all().map { it.name }.sorted() shouldBe listOf("Friday", "Saturday")
            shouldThrow<SQLiteConstraintException> { sets.rename(SetId("s2"), "SATURDAY") }
        }

    @Test
    fun tracksAreAddedToTheEndOnceEach() =
        runBlocking<Unit> {
            sets.create(set("s1", "Friday"))
            sets.setActive(SetId("s1"))

            sets.addTracks(SetId("s1"), listOf(TrackId("b"), TrackId("a")))
            sets.addTracks(SetId("s1"), listOf(TrackId("a"), TrackId("c")))

            val active = sets.observeActive().first().shouldNotBeNull()
            active.entries.map { it.track.id.value } shouldBe listOf("b", "a", "c")
            active.totalMs shouldBe 360_000
        }

    @Test
    fun aRemovedTrackComesBackToItsPlace() =
        runBlocking<Unit> {
            sets.create(set("s1", "Friday"))
            sets.setActive(SetId("s1"))
            sets.addTracks(SetId("s1"), listOf(TrackId("a"), TrackId("b"), TrackId("c")))

            val position = sets.removeTrack(SetId("s1"), TrackId("b")).shouldNotBeNull()
            sets
                .observeActive()
                .first()!!
                .entries
                .map { it.track.id.value } shouldBe listOf("a", "c")

            sets.restoreTrack(SetId("s1"), TrackId("b"), position)
            sets
                .observeActive()
                .first()!!
                .entries
                .map { it.track.id.value } shouldBe listOf("a", "b", "c")
        }

    @Test
    fun aDuplicateHasTheSameTracksAndChangesApart() =
        runBlocking<Unit> {
            sets.create(set("s1", "Friday"))
            sets.addTracks(SetId("s1"), listOf(TrackId("c"), TrackId("a")))

            sets.duplicate(SetId("s1"), set("s2", "Friday (copy)"))
            sets.removeTrack(SetId("s1"), TrackId("a"))

            sets.setActive(SetId("s2"))
            sets
                .observeActive()
                .first()!!
                .entries
                .map { it.track.id.value } shouldBe listOf("c", "a")
        }

    @Test
    fun deletingTheActiveSetKeepsItsTracksAndLeavesNoSetActive() =
        runBlocking<Unit> {
            sets.create(set("s1", "Friday"))
            sets.setActive(SetId("s1"))
            sets.addTracks(SetId("s1"), listOf(TrackId("a")))

            sets.delete(SetId("s1"))

            sets.observeActive().first().shouldBeNull()
            sets.observeSummaries().first().shouldBeEmpty()
            tracks.all().size shouldBe 3
        }

    @Test
    fun deletingATrackRemovesItFromEverySet() =
        runBlocking<Unit> {
            sets.create(set("s1", "Friday"))
            sets.create(set("s2", "Wedding"))
            sets.addTracks(SetId("s1"), listOf(TrackId("a"), TrackId("b")))
            sets.addTracks(SetId("s2"), listOf(TrackId("a")))
            sets.setsContaining(TrackId("a")) shouldBe listOf("Friday", "Wedding")

            tracks.delete(TrackId("a"))

            sets.setsContaining(TrackId("a")).shouldBeEmpty()
            sets.observeSummaries().first().map { it.set.name to it.trackCount } shouldBe
                listOf("Friday" to 1, "Wedding" to 0)
        }

    @Test
    fun theSetsListShowsCountsTotalsAndTheActiveSet() =
        runBlocking<Unit> {
            sets.create(set("s1", "wedding"))
            sets.create(set("s2", "Friday"))
            sets.addTracks(SetId("s2"), listOf(TrackId("a"), TrackId("c")))
            sets.setActive(SetId("s2"))

            val summaries = sets.observeSummaries().first()

            summaries.map { it.set.name } shouldBe listOf("Friday", "wedding")
            summaries[0].trackCount shouldBe 2
            summaries[0].totalMs shouldBe 260_000
            summaries.map { it.active } shouldBe listOf(true, false)
        }

    @Test
    fun theActiveSetAndEveryChangeSurviveARestart() =
        runBlocking<Unit> {
            sets.create(set("s1", "Friday"))
            sets.addTracks(SetId("s1"), listOf(TrackId("b")))
            sets.setActive(SetId("s1"))

            reopen()

            val active = sets.observeActive().first().shouldNotBeNull()
            active.set.name shouldBe "Friday"
            active.entries.map { it.track.id.value } shouldBe listOf("b")
        }

    private object FixedClock : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(1_797_000_000_000)
    }

    private companion object {
        const val TEST_DB = "sets-test.db"
    }
}
