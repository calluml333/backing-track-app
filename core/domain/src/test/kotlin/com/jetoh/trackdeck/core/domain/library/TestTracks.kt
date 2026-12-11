package com.jetoh.trackdeck.core.domain.library

import kotlin.time.Instant

/** A track with sensible defaults, for tests that only care about a few fields. */
internal fun track(
    id: String = "id-1",
    title: String = "Song",
    importedAtSeconds: Long = 0,
    fileName: String = "$id.mp3",
    sizeBytes: Long = 1_000,
    contentHash: String = "hash-$id",
) = Track(
    id = TrackId(id),
    title = title,
    fileName = fileName,
    originalName = "$title.mp3",
    durationMs = 1_000,
    sizeBytes = sizeBytes,
    contentHash = contentHash,
    importedAt = Instant.fromEpochSeconds(importedAtSeconds),
)
