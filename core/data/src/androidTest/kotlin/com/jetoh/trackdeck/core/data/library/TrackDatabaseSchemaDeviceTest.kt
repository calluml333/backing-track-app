package com.jetoh.trackdeck.core.data.library

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.TileText
import com.jetoh.trackdeck.core.domain.library.TrackId
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The database matches the committed schema of every version, and every migration keeps the library (NFR-6;
 * spec 002, AC-16; spec 003, AC-25; spec 005, AC-24). Each later version adds a test here for its migration.
 */
@RunWith(AndroidJUnit4::class)
class TrackDatabaseSchemaDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @get:Rule
    val helper = MigrationTestHelper(instrumentation, TrackDatabase::class.java)

    @After
    fun deleteTestDatabase() {
        instrumentation.targetContext.deleteDatabase(TEST_DB)
    }

    @Test
    fun versionOneMatchesTheExportedSchema() {
        helper.createDatabase(TEST_DB, 1).close()
        // Validates every table, column and index against schemas/…/1.json.
        helper.runMigrationsAndValidate(TEST_DB, 1, true).close()
    }

    @Test
    fun migratingFromOneToTwoKeepsEveryTrackWithAutomaticText() =
        runBlocking<Unit> {
            helper.createDatabase(TEST_DB, 1).use { v1 ->
                v1.insert("tracks", SQLiteDatabase.CONFLICT_ABORT, versionOneRow())
            }

            // Runs Room's generated 1 → 2 migration and validates the result against schemas/…/2.json.
            helper.runMigrationsAndValidate(TEST_DB, 2, true).close()

            val database =
                Room
                    .databaseBuilder(
                        instrumentation.targetContext,
                        TrackDatabase::class.java,
                        TEST_DB,
                    ).build()
            try {
                val track = RoomTrackRepository(database.tracks()).find(TrackId("v1")).shouldNotBeNull()
                track.title shouldBe "Mr Brightside"
                track.fileName shouldBe "v1.wav"
                track.originalName shouldBe "Mr Brightside.wav"
                track.durationMs shouldBe 225_000
                track.sizeBytes shouldBe 3_600_000
                track.contentHash shouldBe "ab12"
                track.trimStartMs shouldBe 1_500
                track.trimEndMs shouldBe 220_000
                track.colour shouldBe TileColour.PURPLE
                track.note shouldBe "capo 2"
                track.importedAt.toEpochMilliseconds() shouldBe 1_797_000_000_123
                track.textColour.shouldBeNull()
            } finally {
                database.close()
            }
        }

    @Test
    fun migratingFromTwoToThreeKeepsEveryTrackAndStartsWithNoSets() =
        runBlocking<Unit> {
            helper.createDatabase(TEST_DB, 2).use { v2 ->
                v2.insert(
                    "tracks",
                    SQLiteDatabase.CONFLICT_ABORT,
                    versionOneRow().apply { put("text_colour", "BLACK") },
                )
            }

            // Runs Room's generated 2 → 3 migration and validates the result against schemas/…/3.json.
            helper.runMigrationsAndValidate(TEST_DB, 3, true).close()

            val database =
                Room
                    .databaseBuilder(
                        instrumentation.targetContext,
                        TrackDatabase::class.java,
                        TEST_DB,
                    ).build()
            try {
                val track = RoomTrackRepository(database.tracks()).find(TrackId("v1")).shouldNotBeNull()
                track.title shouldBe "Mr Brightside"
                track.colour shouldBe TileColour.PURPLE
                track.textColour shouldBe TileText.BLACK
                track.note shouldBe "capo 2"
                track.importedAt.toEpochMilliseconds() shouldBe 1_797_000_000_123
                database.sets().all().size shouldBe 0
                database
                    .sets()
                    .observeActiveSet()
                    .first()
                    .shouldBeNull()
            } finally {
                database.close()
            }
        }

    private fun versionOneRow() =
        ContentValues().apply {
            put("id", "v1")
            put("title", "Mr Brightside")
            put("file_name", "v1.wav")
            put("original_name", "Mr Brightside.wav")
            put("duration_ms", 225_000L)
            put("size_bytes", 3_600_000L)
            put("content_hash", "ab12")
            put("trim_start_ms", 1_500L)
            put("trim_end_ms", 220_000L)
            put("colour", "PURPLE")
            put("note", "capo 2")
            put("imported_at", 1_797_000_000_123L)
        }

    private companion object {
        const val TEST_DB = "schema-test.db"
    }
}
