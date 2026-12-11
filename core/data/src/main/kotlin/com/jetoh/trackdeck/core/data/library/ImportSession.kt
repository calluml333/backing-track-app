package com.jetoh.trackdeck.core.data.library

import com.jetoh.trackdeck.core.domain.library.ImportController
import com.jetoh.trackdeck.core.domain.library.ImportState
import com.jetoh.trackdeck.core.domain.library.ImportTracks
import com.jetoh.trackdeck.core.domain.library.SourceRef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The app-wide import (ADR-0006): runs on the application scope, so rotating or leaving the screen never stops
 * it. One batch at a time; a batch waits for startup cleanup first.
 */
@Singleton
class ImportSession
    @Inject
    constructor(
        private val importer: ImportTracks,
        private val startup: LibraryStartup,
        @param:ApplicationScope private val scope: CoroutineScope,
    ) : ImportController {
        override val state: StateFlow<ImportState> = importer.state

        override fun start(sources: List<SourceRef>) {
            if (sources.isEmpty()) return
            scope.launch {
                startup.awaitCleanUp()
                importer.run(sources)
            }
        }

        override fun cancel() = importer.cancel()

        override fun resolveDuplicates(importAnyway: Boolean) = importer.resolveDuplicates(importAnyway)

        override fun acknowledge() = importer.acknowledge()
    }
