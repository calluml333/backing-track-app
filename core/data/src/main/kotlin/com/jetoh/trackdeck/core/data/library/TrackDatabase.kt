package com.jetoh.trackdeck.core.data.library

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import com.jetoh.trackdeck.core.data.sets.ActiveSetEntity
import com.jetoh.trackdeck.core.data.sets.SetDao
import com.jetoh.trackdeck.core.data.sets.SetEntity
import com.jetoh.trackdeck.core.data.sets.SetEntryDao
import com.jetoh.trackdeck.core.data.sets.SetEntryEntity

/**
 * The library database. Every schema version is exported to `core/data/schemas/` and committed; every change
 * after version 1 needs a migration and a device test for it (NFR-6; ADR-0006).
 */
@Database(
    entities = [TrackEntity::class, SetEntity::class, SetEntryEntity::class, ActiveSetEntity::class],
    version = 3,
    exportSchema = true,
    autoMigrations = [
        // 1 → 2 adds the nullable `text_colour` column (spec 003, AC-25); existing tracks read as Automatic.
        AutoMigration(from = 1, to = 2),
        // 2 → 3 adds the sets tables, and touches nothing else (spec 005, AC-24; ADR-0009).
        AutoMigration(from = 2, to = 3),
    ],
)
abstract class TrackDatabase : RoomDatabase() {
    abstract fun tracks(): TrackDao

    abstract fun sets(): SetDao

    abstract fun setEntries(): SetEntryDao

    companion object {
        const val NAME = "trackdeck.db"
    }
}
