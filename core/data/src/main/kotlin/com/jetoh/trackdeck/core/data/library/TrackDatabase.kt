package com.jetoh.trackdeck.core.data.library

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * The library database. Every schema version is exported to `core/data/schemas/` and committed; every change
 * after version 1 needs a migration and a device test for it (NFR-6; ADR-0006).
 */
@Database(
    entities = [TrackEntity::class],
    version = 2,
    exportSchema = true,
    // 1 → 2 adds the nullable `text_colour` column (spec 003, AC-25); existing tracks read as Automatic.
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class TrackDatabase : RoomDatabase() {
    abstract fun tracks(): TrackDao

    companion object {
        const val NAME = "trackdeck.db"
    }
}
