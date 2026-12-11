package com.jetoh.trackdeck.core.data.library

import com.jetoh.trackdeck.core.domain.library.CheckLibraryHealth
import com.jetoh.trackdeck.core.domain.library.CleanUpTrackFiles
import com.jetoh.trackdeck.core.domain.library.LibraryHealthMonitor
import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.library.TrackId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * What runs once per app start, in the background (spec 002, AC-6, AC-13, AC-14; ADR-0006): first the
 * cleanup of half-finished imports, then the health check. Nothing waits for it except an import, which
 * waits for the cleanup only, so cleanup never deletes a file an import is writing.
 */
@Singleton
class LibraryStartup
    @Inject
    constructor(
        private val cleanUp: CleanUpTrackFiles,
        private val check: CheckLibraryHealth,
        @param:ApplicationScope private val scope: CoroutineScope,
    ) : LibraryHealthMonitor {
        private val started = AtomicBoolean(false)
        private val cleaned = CompletableDeferred<Unit>()

        override val health: StateFlow<Map<TrackId, TrackHealth>> = check.health

        /** Starts the cleanup, then the health check. Only the first call does anything. */
        fun start() {
            if (!started.compareAndSet(false, true)) return
            scope.launch {
                try {
                    cleanUp()
                } finally {
                    // Even if cleanup fails, imports must not wait forever; leftovers go at the next start.
                    cleaned.complete(Unit)
                }
                check.run()
            }
        }

        /** Suspends until startup cleanup has finished, starting it if needed. */
        suspend fun awaitCleanUp() {
            start()
            cleaned.await()
        }
    }
