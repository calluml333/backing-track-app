package com.jetoh.trackdeck.core.data.library

import com.jetoh.trackdeck.core.domain.library.Track
import com.jetoh.trackdeck.core.domain.library.TrackRepository
import com.jetoh.trackdeck.core.domain.library.sortedForLibrary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** [TrackRepository] on Room. Tracks come out in library order (spec 002, AC-11). */
class RoomTrackRepository
    @Inject
    constructor(
        private val dao: TrackDao,
    ) : TrackRepository {
        override fun observeAll(): Flow<List<Track>> =
            dao.observeAll().map { rows ->
                sortedForLibrary(rows.map { it.toTrack() })
            }

        override suspend fun all(): List<Track> = sortedForLibrary(dao.all().map { it.toTrack() })

        override suspend fun insert(track: Track) = dao.insert(track.toEntity())

        override suspend fun findByHash(sha256: String): Track? = dao.findByHash(sha256)?.toTrack()
    }
