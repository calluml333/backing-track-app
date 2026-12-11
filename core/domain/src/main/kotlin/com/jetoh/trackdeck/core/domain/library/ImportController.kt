package com.jetoh.trackdeck.core.domain.library

import kotlinx.coroutines.flow.StateFlow

/** The app-wide import session, which outlives screens and rotation (ADR-0006). */
interface ImportController {
    val state: StateFlow<ImportState>

    /** Imports [sources], one file at a time. Ignored while an import is already running. */
    fun start(sources: List<SourceRef>)

    /** Stops after the current file, keeping what's finished (AC-3a). At the duplicate question, means Skip. */
    fun cancel()

    /** Answers the duplicate question: `true` imports the duplicates anyway, `false` skips them (AC-4a). */
    fun resolveDuplicates(importAnyway: Boolean)

    /** Returns a [ImportState.Finished] import to [ImportState.Idle], once its summary has been seen. */
    fun acknowledge()
}
