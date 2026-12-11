package com.jetoh.trackdeck.core.data.library

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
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

    @Query("SELECT * FROM tracks WHERE id = :id")
    suspend fun find(id: String): TrackEntity?

    /** Title, colour, text colour and note in one statement, so a save is never half done (spec 003, AC-11). */
    @Query(
        "UPDATE tracks SET title = :title, colour = :colour, text_colour = :textColour, note = :note WHERE id = :id",
    )
    suspend fun updateDetails(
        id: String,
        title: String,
        colour: String,
        textColour: String?,
        note: String?,
    ): Int

    @Query("DELETE FROM tracks WHERE id = :id")
    suspend fun deleteById(id: String): Int

    /** Removes a track and returns what was removed, in one transaction (spec 003, AC-15). */
    @Transaction
    suspend fun delete(id: String): TrackEntity? = find(id)?.also { deleteById(id) }
}
