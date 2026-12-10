package com.jetoh.trackdeck.core.data.library

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * The library database. Every schema version is exported to `core/data/schemas/` and committed; every change
 * after version 1 needs a migration and a device test for it (NFR-6; ADR-0006).
 */
@Database(entities = [TrackEntity::class], version = 1, exportSchema = true)
abstract class TrackDatabase : RoomDatabase() {
    abstract fun tracks(): TrackDao

    companion object {
        const val NAME = "trackdeck.db"
    }
}
