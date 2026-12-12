package com.jetoh.trackdeck.core.domain.sets

import com.jetoh.trackdeck.core.domain.library.LibraryHealthMonitor
import com.jetoh.trackdeck.core.domain.library.Track
import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.playback.Cursor
import com.jetoh.trackdeck.core.domain.playback.PlaybackCursor
import com.jetoh.trackdeck.core.domain.playback.TapResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlin.time.Instant

/** Sets kept in memory, with the same rules as the database: once per set, gaps kept, cascades. */
internal class InMemorySets(
    private val library: Map<TrackId, Track> = emptyMap(),
) : SetRepository {
    val sets = MutableStateFlow(emptyList<TrackSet>())

    /** Each set's rows as (track, position). */
    val rows = MutableStateFlow(emptyMap<SetId, List<Pair<TrackId, Int>>>())
    val active = MutableStateFlow<SetId?>(null)
    var failWrites = false

    private fun write() = check(!failWrites) { "disk full" }

    private fun detail(id: SetId): SetDetail? {
        val set = sets.value.firstOrNull { it.id == id } ?: return null
        val entries =
            rows.value[id].orEmpty().sortedBy { it.second }.map { (track, position) ->
                SetEntry(library.getValue(track), position)
            }
        return SetDetail(set, entries)
    }

    override fun observeSummaries(): Flow<List<SetSummary>> =
        combine(sets, rows, active) { all, _, active ->
            all.map { set ->
                val detail = detail(set.id)!!
                SetSummary(set, detail.entries.size, detail.totalMs, set.id == active)
            }
        }

    override fun observeActive(): Flow<SetDetail?> = combine(sets, rows, active) { _, _, id -> id?.let(::detail) }

    override suspend fun all(): List<TrackSet> = sets.value

    override suspend fun create(set: TrackSet) {
        write()
        check(sets.value.none { SetNames.key(it.name) == SetNames.key(set.name) }) { "unique name" }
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
            val added = tracks.filter { t -> current.none { it.first == t } }.distinct().map { it to next++ }
            all + (id to current + added)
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

    override suspend fun setsContaining(id: TrackId): List<String> =
        sets.value
            .filter { set -> rows.value[set.id].orEmpty().any { it.first == id } }
            .map { it.name }
            .sorted()
}

/** A player that records taps and applies the tap rule: load when idle, Up next while playing. */
internal class FakeCursor : PlaybackCursor {
    val state = MutableStateFlow(Cursor())
    val taps = mutableListOf<TrackId>()

    override fun cursor(): Cursor = state.value

    override val cursorChanges: Flow<Cursor> = state

    override fun cancelUpNext() = state.update { it.copy(upNext = null) }

    override suspend fun tap(id: TrackId): TapResult {
        taps += id
        state.update { if (it.playing) it.copy(upNext = id) else it.copy(loaded = id) }
        return if (state.value.playing) TapResult.Cued else TapResult.Loaded
    }
}

internal class FakeHealth : LibraryHealthMonitor {
    override val health = MutableStateFlow(emptyMap<TrackId, TrackHealth>())
}

internal class SequentialSetIds : SetIdGenerator {
    private var next = 1

    override fun newId() = SetId("set-${next++}")
}

internal fun trackSet(
    id: String,
    name: String,
) = TrackSet(SetId(id), name, Instant.fromEpochSeconds(0), Instant.fromEpochSeconds(0))
