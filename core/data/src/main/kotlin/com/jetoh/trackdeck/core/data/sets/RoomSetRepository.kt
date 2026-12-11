package com.jetoh.trackdeck.core.data.sets

import com.jetoh.trackdeck.core.data.library.toTrack
import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.sets.SetDetail
import com.jetoh.trackdeck.core.domain.sets.SetEntry
import com.jetoh.trackdeck.core.domain.sets.SetId
import com.jetoh.trackdeck.core.domain.sets.SetNames
import com.jetoh.trackdeck.core.domain.sets.SetRepository
import com.jetoh.trackdeck.core.domain.sets.SetSummary
import com.jetoh.trackdeck.core.domain.sets.TrackSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import kotlin.time.Clock

/** [SetRepository] on Room (spec 005; ADR-0009). Room runs every query off the main thread (LIVE-5). */
@Suppress("TooManyFunctions") // One method for each of the port's, and nothing else.
class RoomSetRepository
    @Inject
    constructor(
        private val dao: SetDao,
        private val entries: SetEntryDao,
        private val clock: Clock,
    ) : SetRepository {
        override fun observeSummaries(): Flow<List<SetSummary>> =
            dao.observeSummaries().map { rows ->
                rows.map { SetSummary(it.set.toSet(), it.trackCount, it.totalMs, it.active) }
            }

        override fun observeActive(): Flow<SetDetail?> =
            combine(dao.observeActiveSet(), entries.observeActiveEntries()) { set, rows ->
                set?.let { SetDetail(it.toSet(), rows.map { row -> SetEntry(row.track.toTrack(), row.position) }) }
            }

        override suspend fun all(): List<TrackSet> = dao.all().map { it.toSet() }

        override suspend fun create(set: TrackSet) = dao.insert(set.toEntity())

        override suspend fun rename(
            id: SetId,
            name: String,
        ) = dao.rename(id.value, name, SetNames.key(name), now())

        override suspend fun duplicate(
            from: SetId,
            to: TrackSet,
        ) = dao.duplicate(from.value, to.toEntity())

        override suspend fun delete(id: SetId) = dao.delete(id.value)

        override suspend fun addTracks(
            id: SetId,
            tracks: List<TrackId>,
        ) = entries.append(id.value, tracks.map { it.value }.distinct(), now())

        override suspend fun removeTrack(
            id: SetId,
            track: TrackId,
        ): Int? = entries.remove(id.value, track.value)

        override suspend fun restoreTrack(
            id: SetId,
            track: TrackId,
            position: Int,
        ) = entries.insertEntries(listOf(SetEntryEntity(id.value, track.value, position)))

        override suspend fun setActive(id: SetId?) = dao.setActive(ActiveSetEntity(setId = id?.value))

        override suspend fun setsContaining(id: TrackId): List<String> = dao.namesContaining(id.value)

        private fun now() = clock.now().toEpochMilliseconds()
    }
