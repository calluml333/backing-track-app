package com.jetoh.trackdeck.feature.sets

import com.jetoh.trackdeck.core.domain.library.LibraryHealthMonitor
import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.TileText
import com.jetoh.trackdeck.core.domain.library.Track
import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.library.TrackRepository
import com.jetoh.trackdeck.core.domain.playback.Cursor
import com.jetoh.trackdeck.core.domain.playback.PlaybackCursor
import com.jetoh.trackdeck.core.domain.playback.TapResult
import com.jetoh.trackdeck.core.domain.sets.SetDetail
import com.jetoh.trackdeck.core.domain.sets.SetEntry
import com.jetoh.trackdeck.core.domain.sets.SetId
import com.jetoh.trackdeck.core.domain.sets.SetIdGenerator
import com.jetoh.trackdeck.core.domain.sets.SetRepository
import com.jetoh.trackdeck.core.domain.sets.SetSummary
import com.jetoh.trackdeck.core.domain.sets.TrackSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlin.time.Clock
import kotlin.time.Instant

internal fun track(
    id: String,
    title: String = "Song $id",
    durationMs: Long = 60_000,
) = Track(
    id = TrackId(id),
    title = title,
    fileName = "$id.wav",
    originalName = "$title.wav",
    durationMs = durationMs,
    sizeBytes = 1,
    contentHash = id,
    importedAt = Instant.fromEpochSeconds(0),
)

/** The library, for the track picker. */
internal class FakeTracks(
    tracks: List<Track>,
) : TrackRepository {
    val library = MutableStateFlow(tracks)

    override fun observeAll(): Flow<List<Track>> = library

    override suspend fun all() = library.value

    override suspend fun insert(track: Track) = Unit

    override suspend fun findByHash(sha256: String): Track? = null

    override suspend fun find(id: TrackId): Track? = library.value.firstOrNull { it.id == id }

    override suspend fun updateDetails(
        id: TrackId,
        title: String,
        colour: TileColour,
        textColour: TileText?,
        note: String?,
    ) = false

    override suspend fun delete(id: TrackId): Track? = null
}

/** Sets in memory: sorted by name ignoring case, as the database sorts them. */
internal class FakeSets(
    private val library: List<Track>,
) : SetRepository {
    private val sets = MutableStateFlow(emptyList<TrackSet>())
    private val rows = MutableStateFlow(emptyMap<SetId, List<Pair<TrackId, Int>>>())
    val active = MutableStateFlow<SetId?>(null)
    var failWrites = false

    private fun write() = check(!failWrites) { "disk full" }

    fun names() = sets.value.map { it.name }

    fun order(id: SetId) =
        rows.value[id]
            .orEmpty()
            .sortedBy { it.second }
            .map { it.first.value }

    private fun detail(set: TrackSet) =
        SetDetail(
            set,
            rows.value[set.id].orEmpty().sortedBy { it.second }.map { (track, position) ->
                SetEntry(library.first { it.id == track }, position)
            },
        )

    override fun observeSummaries(): Flow<List<SetSummary>> =
        combine(sets, rows, active) { all, _, active ->
            all.sortedBy { it.name.lowercase() }.map {
                val detail = detail(it)
                SetSummary(it, detail.entries.size, detail.totalMs, it.id == active)
            }
        }

    override fun observeActive(): Flow<SetDetail?> =
        combine(sets, rows, active) { all, _, id -> all.firstOrNull { it.id == id }?.let(::detail) }

    override suspend fun all(): List<TrackSet> = sets.value

    override suspend fun create(set: TrackSet) {
        write()
        sets.update { it + set }
    }

    override suspend fun rename(
        id: SetId,
        name: String,
    ) {
        write()
        sets.update { all -> all.map { if (it.id == id) it.copy(name = name) else it } }
    }

    override suspend fun duplicate(
        from: SetId,
        to: TrackSet,
    ) {
        create(to)
        rows.update { it + (to.id to it[from].orEmpty()) }
    }

    override suspend fun delete(id: SetId) {
        write()
        sets.update { all -> all.filter { it.id != id } }
        rows.update { it - id }
        if (active.value == id) active.value = null
    }

    override suspend fun addTracks(
        id: SetId,
        tracks: List<TrackId>,
    ) {
        write()
        rows.update { all ->
            val current = all[id].orEmpty()
            var next = (current.maxOfOrNull { it.second } ?: -1) + 1
            all + (id to current + tracks.filter { t -> current.none { it.first == t } }.map { it to next++ })
        }
    }

    override suspend fun removeTrack(
        id: SetId,
        track: TrackId,
    ): Int? {
        write()
        val position =
            rows.value[id]
                .orEmpty()
                .firstOrNull { it.first == track }
                ?.second ?: return null
        rows.update { all -> all + (id to all[id].orEmpty().filter { it.first != track }) }
        return position
    }

    override suspend fun restoreTrack(
        id: SetId,
        track: TrackId,
        position: Int,
    ) {
        write()
        rows.update { all -> all + (id to all[id].orEmpty() + (track to position)) }
    }

    override suspend fun setActive(id: SetId?) {
        write()
        active.value = id
    }

    override suspend fun setsContaining(id: TrackId): List<String> = emptyList()
}

internal class FakeCursor : PlaybackCursor {
    val state = MutableStateFlow(Cursor())
    val taps = mutableListOf<TrackId>()
    var tapResult: TapResult = TapResult.Loaded

    override fun cursor() = state.value

    override val cursorChanges: Flow<Cursor> = state

    override fun cancelUpNext() = state.update { it.copy(upNext = null) }

    override suspend fun tap(id: TrackId): TapResult = tapResult.also { taps += id }
}

internal class FakeHealth : LibraryHealthMonitor {
    override val health = MutableStateFlow(emptyMap<TrackId, TrackHealth>())
}

internal class SequentialSetIds : SetIdGenerator {
    private var next = 1

    override fun newId() = SetId("set-${next++}")
}

internal object FixedClock : Clock {
    override fun now(): Instant = Instant.fromEpochSeconds(0)
}
