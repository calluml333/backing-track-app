package com.jetoh.trackdeck.core.data.library

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The database Room builds matches the committed schema for version 1 (spec 002, AC-16; NFR-6). Later specs add
 * a test here for each migration, from every earlier version.
 */
@RunWith(AndroidJUnit4::class)
class TrackDatabaseSchemaDeviceTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), TrackDatabase::class.java)

    @Test
    fun versionOneMatchesTheExportedSchema() {
        helper.createDatabase(TEST_DB, 1).close()
        // Validates every table, column and index against schemas/…/1.json.
        helper.runMigrationsAndValidate(TEST_DB, 1, true).close()
    }

    private companion object {
        const val TEST_DB = "schema-test.db"
    }
}
