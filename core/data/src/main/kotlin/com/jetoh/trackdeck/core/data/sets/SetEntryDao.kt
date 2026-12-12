package com.jetoh.trackdeck.core.data.sets

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** The tracks in sets: adding, removing and Undo (spec 005, AC-6 to AC-8; ADR-0009). */
@Dao
interface SetEntryDao {
    @Query(
        """
        SELECT t.*, e.position FROM set_entries e
        JOIN tracks t ON t.id = e.track_id
        JOIN active_set a ON a.set_id = e.set_id
        WHERE a.id = 0
        ORDER BY e.position
        """,
    )
    fun observeActiveEntries(): Flow<List<SetEntryRow>>

    @Query("UPDATE sets SET updated_at = :at WHERE id = :id")
    suspend fun touch(
        id: String,
        at: Long,
    )

    @Query("SELECT MAX(position) FROM set_entries WHERE set_id = :setId")
    suspend fun lastPosition(setId: String): Int?

    /** A track already in the set is skipped (AC-7). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEntries(entries: List<SetEntryEntity>)

    /** Appends tracks after the last one, in order, in one transaction (AC-6). */
    @Transaction
    suspend fun append(
        setId: String,
        trackIds: List<String>,
        at: Long,
    ) {
        val first = (lastPosition(setId) ?: -1) + 1
        insertEntries(trackIds.mapIndexed { i, track -> SetEntryEntity(setId, track, first + i) })
        touch(setId, at)
    }

    @Query("SELECT position FROM set_entries WHERE set_id = :setId AND track_id = :trackId")
    suspend fun positionOf(
        setId: String,
        trackId: String,
    ): Int?

    @Query("DELETE FROM set_entries WHERE set_id = :setId AND track_id = :trackId")
    suspend fun deleteEntry(
        setId: String,
        trackId: String,
    )

    /** Removes a track and returns where it was, for Undo (AC-8). */
    @Transaction
    suspend fun remove(
        setId: String,
        trackId: String,
    ): Int? = positionOf(setId, trackId)?.also { deleteEntry(setId, trackId) }
}
