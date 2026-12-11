package com.jetoh.trackdeck.core.domain.library

/**
 * The library's order (spec 002, AC-11): alphabetical by title, ignoring case. Ties go to the exact title,
 * then the earlier import, then the id, so the order is total and never changes between runs.
 *
 * Case folding uses Kotlin's locale-independent [lowercase], so the order is the same on every device.
 * Letters are compared by code point: accented first letters sort after `z`, consistently.
 */
val libraryOrder: Comparator<Track> =
    compareBy<Track> { it.title.lowercase() }
        .thenBy { it.title }
        .thenBy { it.importedAt }
        .thenBy { it.id.value }

/** Returns [tracks] in [libraryOrder]. */
fun sortedForLibrary(tracks: List<Track>): List<Track> = tracks.sortedWith(libraryOrder)
