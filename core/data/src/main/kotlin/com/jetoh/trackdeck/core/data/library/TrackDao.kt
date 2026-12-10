package com.jetoh.trackdeck.core.data.library

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Queries run on Room's own background executors (LIVE-5). Ordering is the domain's job ([sortedForLibrary]). */
@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks")
    fun observeAll(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks")
    suspend fun all(): List<TrackEntity>

    @Insert
    suspend fun insert(track: TrackEntity)

    @Query("SELECT * FROM tracks WHERE content_hash = :sha256 LIMIT 1")
    suspend fun findByHash(sha256: String): TrackEntity?
}
