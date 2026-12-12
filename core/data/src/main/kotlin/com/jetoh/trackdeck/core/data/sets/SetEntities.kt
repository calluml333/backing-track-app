package com.jetoh.trackdeck.core.data.sets

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.jetoh.trackdeck.core.data.library.TrackEntity
import com.jetoh.trackdeck.core.domain.sets.SetId
import com.jetoh.trackdeck.core.domain.sets.SetNames
import com.jetoh.trackdeck.core.domain.sets.TrackSet
import kotlin.time.Instant

/**
 * A set (spec 005; ADR-0009). [nameKey] is the name trimmed and lower-case, unique, so the database refuses a
 * second "Friday" too, behind the domain's own check (AC-1).
 */
@Entity(tableName = "sets", indices = [Index(value = ["name_key"], unique = true)])
data class SetEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "name_key") val nameKey: String,
    @ColumnInfo(name = "created_at") val createdAtEpochMs: Long,
    @ColumnInfo(name = "updated_at") val updatedAtEpochMs: Long,
)

/**
 * One track in one set. The primary key makes "once per set" a database rule (AC-7), and the cascades remove
 * the rows with their set or their track (AC-4, AC-10). [position] only orders: gaps are kept (ADR-0009).
 */
@Entity(
    tableName = "set_entries",
    primaryKeys = ["set_id", "track_id"],
    foreignKeys = [
        ForeignKey(
            entity = SetEntity::class,
            parentColumns = ["id"],
            childColumns = ["set_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["track_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("track_id")],
)
data class SetEntryEntity(
    @ColumnInfo(name = "set_id") val setId: String,
    @ColumnInfo(name = "track_id") val trackId: String,
    val position: Int,
)

/** The active set: one row, id 0. Deleting that set leaves `set_id` empty: no set is active (AC-4, AC-13). */
@Entity(
    tableName = "active_set",
    foreignKeys = [
        ForeignKey(
            entity = SetEntity::class,
            parentColumns = ["id"],
            childColumns = ["set_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("set_id")],
)
data class ActiveSetEntity(
    @PrimaryKey val id: Int = ONLY_ROW,
    @ColumnInfo(name = "set_id") val setId: String?,
) {
    companion object {
        const val ONLY_ROW = 0
    }
}

/** A set with its count and running time, for the list of sets (AC-5). */
data class SetSummaryRow(
    @Embedded val set: SetEntity,
    @ColumnInfo(name = "track_count") val trackCount: Int,
    @ColumnInfo(name = "total_ms") val totalMs: Long,
    val active: Boolean,
)

/** A track in a set, with its position. */
data class SetEntryRow(
    @Embedded val track: TrackEntity,
    val position: Int,
)

internal fun TrackSet.toEntity() =
    SetEntity(
        id = id.value,
        name = name,
        nameKey = SetNames.key(name),
        createdAtEpochMs = createdAt.toEpochMilliseconds(),
        updatedAtEpochMs = updatedAt.toEpochMilliseconds(),
    )

internal fun SetEntity.toSet() =
    TrackSet(
        id = SetId(id),
        name = name,
        createdAt = Instant.fromEpochMilliseconds(createdAtEpochMs),
        updatedAt = Instant.fromEpochMilliseconds(updatedAtEpochMs),
    )
