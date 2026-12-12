package com.jetoh.trackdeck.core.data.sets

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** Sets on Room (spec 005; ADR-0009). Each write is its own statement or transaction (SET-7). */
@Dao
interface SetDao {
    @Query(
        """
        SELECT s.*, COUNT(e.track_id) AS track_count, COALESCE(SUM(t.duration_ms), 0) AS total_ms,
            COALESCE(s.id = (SELECT set_id FROM active_set WHERE id = 0), 0) AS active
        FROM sets s
        LEFT JOIN set_entries e ON e.set_id = s.id
        LEFT JOIN tracks t ON t.id = e.track_id
        GROUP BY s.id
        ORDER BY s.name COLLATE NOCASE
        """,
    )
    fun observeSummaries(): Flow<List<SetSummaryRow>>

    @Query("SELECT s.* FROM sets s JOIN active_set a ON a.set_id = s.id WHERE a.id = 0")
    fun observeActiveSet(): Flow<SetEntity?>

    @Query("SELECT * FROM sets")
    suspend fun all(): List<SetEntity>

    @Insert
    suspend fun insert(set: SetEntity)

    @Query("UPDATE sets SET name = :name, name_key = :nameKey, updated_at = :at WHERE id = :id")
    suspend fun rename(
        id: String,
        name: String,
        nameKey: String,
        at: Long,
    )

    @Query("DELETE FROM sets WHERE id = :id")
    suspend fun delete(id: String)

    @Query(
        "INSERT INTO set_entries (set_id, track_id, position) SELECT :to, track_id, position FROM set_entries " +
            "WHERE set_id = :from",
    )
    suspend fun copyEntries(
        from: String,
        to: String,
    )

    /** Copies a set and its tracks in one transaction (AC-3). */
    @Transaction
    suspend fun duplicate(
        from: String,
        to: SetEntity,
    ) {
        insert(to)
        copyEntries(from, to.id)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setActive(active: ActiveSetEntity)

    @Query(
        "SELECT s.name FROM sets s JOIN set_entries e ON e.set_id = s.id WHERE e.track_id = :trackId " +
            "ORDER BY s.name COLLATE NOCASE",
    )
    suspend fun namesContaining(trackId: String): List<String>
}
