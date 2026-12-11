package com.jetoh.trackdeck.core.domain.library

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.coroutines.cancellation.CancellationException

/** Each track's health from this start's check (LIB-7). A track missing from the map hasn't been checked. */
interface LibraryHealthMonitor {
    val health: StateFlow<Map<TrackId, TrackHealth>>
}

/**
 * The startup health check (spec 002, AC-13 to AC-15). Checks every track in library order, one at a time,
 * publishing each result as it comes, so the screen never waits for it (AC-14). The check only reads: it never
 * changes or removes a track, and results are never stored, so a fixed file is OK at the next start (AC-15).
 *
 * The check is light (spec Q6): the file exists, has its import size, and still opens as audio with a
 * duration. Damage deep inside a file needs a full decode, which playback reports (spec 004).
 */
class CheckLibraryHealth(
    private val tracks: TrackRepository,
    private val files: TrackFileStore,
    private val probe: AudioProbe,
) : LibraryHealthMonitor {
    private val mutableHealth = MutableStateFlow<Map<TrackId, TrackHealth>>(emptyMap())
    override val health: StateFlow<Map<TrackId, TrackHealth>> = mutableHealth.asStateFlow()

    suspend fun run() {
        val library = sortedForLibrary(tracks.all())
        mutableHealth.value = library.associate { it.id to TrackHealth.CHECKING }
        for (track in library) {
            val result = check(track)
            mutableHealth.update { it + (track.id to result) }
        }
    }

    private suspend fun check(track: Track): TrackHealth {
        val stat = files.stat(track.fileName)
        return when {
            stat == null -> TrackHealth.MISSING
            stat.sizeBytes != track.sizeBytes -> TrackHealth.DAMAGED
            else -> probeHealth(track)
        }
    }

    // A probe that throws is a file that can't be read through: flag it rather than stop the check.
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private suspend fun probeHealth(track: Track): TrackHealth =
        try {
            val result = probe.probe(files.pathOf(track.fileName))
            if (result is ProbeResult.Audio && result.durationMs > 0) TrackHealth.OK else TrackHealth.DAMAGED
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (unexpected: Exception) {
            TrackHealth.DAMAGED
        }
}
