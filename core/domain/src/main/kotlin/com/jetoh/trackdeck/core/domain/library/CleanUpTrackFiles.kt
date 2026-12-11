package com.jetoh.trackdeck.core.domain.library

/**
 * Startup cleanup (spec 002, AC-6; ADR-0006). Runs before anything else touches track files: deletes every
 * staged copy, and every file no track refers to. Together with commit-before-insert, a crash at any point of
 * an import leaves either a complete track or nothing.
 */
class CleanUpTrackFiles(
    private val tracks: TrackRepository,
    private val files: TrackFileStore,
) {
    suspend operator fun invoke() {
        files.cleanUp(keep = tracks.all().mapTo(mutableSetOf()) { it.fileName })
    }
}
