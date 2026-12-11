package com.jetoh.trackdeck.core.data.library

import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.TileText
import com.jetoh.trackdeck.core.domain.library.Track
import com.jetoh.trackdeck.core.domain.library.TrackId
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

        override suspend fun find(id: TrackId): Track? = dao.find(id.value)?.toTrack()

        override suspend fun updateDetails(
            id: TrackId,
            title: String,
            colour: TileColour,
            textColour: TileText?,
            note: String?,
        ): Boolean = dao.updateDetails(id.value, title, colour.name, textColour?.name, note) > 0

        override suspend fun delete(id: TrackId): Track? = dao.delete(id.value)?.toTrack()
    }
