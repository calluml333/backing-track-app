package com.jetoh.trackdeck.core.data.library

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.Track
import com.jetoh.trackdeck.core.domain.library.TrackId
import kotlin.time.Instant

/** The `tracks` table, schema version 1 (spec 002, AC-16). Mapped to and from [Track]; Room stays in this module. */
@Entity(
    tableName = "tracks",
    indices = [Index("content_hash"), Index(value = ["file_name"], unique = true)],
)
data class TrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    @ColumnInfo(name = "file_name") val fileName: String,
    @ColumnInfo(name = "original_name") val originalName: String,
    @ColumnInfo(name = "duration_ms") val durationMs: Long,
    @ColumnInfo(name = "size_bytes") val sizeBytes: Long,
    @ColumnInfo(name = "content_hash") val contentHash: String,
    @ColumnInfo(name = "trim_start_ms") val trimStartMs: Long,
    @ColumnInfo(name = "trim_end_ms") val trimEndMs: Long?,
    val colour: String,
    val note: String?,
    @ColumnInfo(name = "imported_at") val importedAtEpochMs: Long,
)

internal fun Track.toEntity() =
    TrackEntity(
        id = id.value,
        title = title,
        fileName = fileName,
        originalName = originalName,
        durationMs = durationMs,
        sizeBytes = sizeBytes,
        contentHash = contentHash,
        trimStartMs = trimStartMs,
        trimEndMs = trimEndMs,
        colour = colour.name,
        note = note,
        importedAtEpochMs = importedAt.toEpochMilliseconds(),
    )

internal fun TrackEntity.toTrack() =
    Track(
        id = TrackId(id),
        title = title,
        fileName = fileName,
        originalName = originalName,
        durationMs = durationMs,
        sizeBytes = sizeBytes,
        contentHash = contentHash,
        importedAt = Instant.fromEpochMilliseconds(importedAtEpochMs),
        trimStartMs = trimStartMs,
        trimEndMs = trimEndMs,
        // A colour this version doesn't know (written by a newer one) shows as the default, never crashes.
        colour = TileColour.entries.firstOrNull { it.name == colour } ?: TileColour.DEFAULT,
        note = note,
    )
