package com.jetoh.trackdeck.core.domain.library

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock

/**
 * Imports a batch of picked files into the library (LIB-1 to LIB-4; spec 002; ADR-0006).
 *
 * Each file, one at a time: describe it, check free space, stage a private copy (hashing it), probe it as
 * audio, then either hold it as a duplicate or commit the file and insert the track. A track is inserted
 * only after its file is committed, and anything not committed is discarded, so no step can leave a track
 * without its file (AC-6). One file's failure never stops the rest (AC-4).
 */
class ImportTracks(
    private val tracks: TrackRepository,
    private val files: TrackFileStore,
    private val sources: SourceFiles,
    private val space: StorageSpace,
    private val probe: AudioProbe,
    private val ids: IdGenerator,
    private val clock: Clock,
) {
    private val mutableState = MutableStateFlow<ImportState>(ImportState.Idle)
    val state: StateFlow<ImportState> = mutableState.asStateFlow()

    private val running = Mutex()

    @Volatile private var cancelRequested = false

    @Volatile private var decision: CompletableDeferred<Boolean>? = null

    /** Runs one batch to the end. Returns `false`, doing nothing, if [batch] is empty or a batch is running. */
    suspend fun run(batch: List<SourceRef>): Boolean {
        if (batch.isEmpty() || !running.tryLock()) return false
        try {
            runBatch(batch)
        } finally {
            running.unlock()
        }
        return true
    }

    /** See [ImportController.cancel]. */
    fun cancel() {
        cancelRequested = true
        mutableState.update { if (it is ImportState.Running) it.copy(cancelling = true) else it }
        decision?.complete(false)
    }

    /** See [ImportController.resolveDuplicates]. */
    fun resolveDuplicates(importAnyway: Boolean) {
        decision?.complete(importAnyway)
    }

    /** See [ImportController.acknowledge]. */
    fun acknowledge() {
        mutableState.update { if (it is ImportState.Finished) ImportState.Idle else it }
    }

    private suspend fun runBatch(batch: List<SourceRef>) {
        cancelRequested = false
        val tally = Tally()
        for ((index, source) in batch.withIndex()) {
            if (cancelRequested) break
            mutableState.value = ImportState.Running(index + 1, batch.size, tally.imported, cancelRequested)
            val outcome = importOne(source)
            when (outcome) {
                FileOutcome.Imported -> tally.imported++
                is FileOutcome.Failed -> tally.failures += outcome.failure
                is FileOutcome.Held -> tally.held += outcome.duplicate
                FileOutcome.Cancelled -> Unit
            }
            if (outcome != FileOutcome.Cancelled) tally.processed++
        }
        settleDuplicates(tally)
        mutableState.value =
            ImportState.Finished(
                imported = tally.imported,
                skippedDuplicates = tally.skipped,
                failures = tally.failures.toList(),
                cancelled = tally.processed < batch.size,
            )
    }

    /** Asks once about every held duplicate, then commits or discards them all (AC-4a). */
    private suspend fun settleDuplicates(tally: Tally) {
        if (tally.held.isEmpty()) return
        val importAnyway = !cancelRequested && askAboutDuplicates(tally.held)
        for (held in tally.held) {
            if (!importAnyway) {
                files.discardQuietly(held.staged)
                tally.skipped++
            } else if (commitAndInsertQuietly(held.staged, held.track)) {
                tally.imported++
            } else {
                tally.failures += ImportFailure(held.track.originalName, ImportFailureReason.UNREADABLE)
            }
        }
    }

    private suspend fun askAboutDuplicates(held: List<HeldDuplicate>): Boolean {
        val answer = CompletableDeferred<Boolean>()
        decision = answer
        mutableState.value =
            ImportState.AwaitingDuplicateDecision(held.map { Duplicate(it.track.originalName, it.existingTitle) })
        // A cancel between setting the question and publishing it still answers "skip".
        if (cancelRequested) answer.complete(false)
        return try {
            answer.await()
        } finally {
            decision = null
        }
    }

    // An adapter failing in a way it didn't report (an unexpected I/O error, say) must fail only this file,
    // never the batch or the app (AC-4), so anything else thrown is reported as "couldn't read the file".
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private suspend fun importOne(source: SourceRef): FileOutcome {
        val attempt = Attempt()
        return try {
            attempt.process(source)
        } catch (rejected: Rejected) {
            FileOutcome.Failed(ImportFailure(attempt.name, rejected.reason))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (unexpected: Exception) {
            FileOutcome.Failed(ImportFailure(attempt.name, ImportFailureReason.UNREADABLE))
        } finally {
            attempt.staged?.let { files.discardQuietly(it) }
        }
    }

    /** The steps for one file. Anything left in [Attempt.staged] when this returns is discarded. */
    private suspend fun Attempt.process(source: SourceRef): FileOutcome {
        val info = sources.describe(source) ?: throw Rejected(ImportFailureReason.UNREADABLE)
        name = info.displayName
        if (info.sizeBytes != null && space.canFit(info.sizeBytes) == false) {
            throw Rejected(ImportFailureReason.NO_SPACE)
        }
        val id = ids.newId()
        val copy = files.stageOrReject(source, privateFileName(id, info.displayName))
        staged = copy
        if (cancelRequested) return FileOutcome.Cancelled
        val track = newTrack(id, info.displayName, copy, probe.durationOrReject(files, copy), clock)
        val existing = tracks.findByHash(copy.sha256)
        return if (existing != null) {
            staged = null // now owned by the held duplicate
            FileOutcome.Held(HeldDuplicate(copy, track, existing.title))
        } else {
            files.commit(copy)
            staged = null // committed: from here on, only startup cleanup removes it if the insert fails
            tracks.insert(track)
            FileOutcome.Imported
        }
    }

    private suspend fun commitAndInsertQuietly(
        staged: StagedFile,
        track: Track,
    ): Boolean {
        val committed = runCatchingNonCancellation { files.commit(staged) }
        if (!committed) files.discardQuietly(staged)
        return committed && runCatchingNonCancellation { tracks.insert(track) }
    }

    private class Attempt {
        var name: String? = null
        var staged: StagedFile? = null
    }

    private class HeldDuplicate(
        val staged: StagedFile,
        val track: Track,
        val existingTitle: String,
    )

    private class Tally {
        var imported = 0
        var skipped = 0
        var processed = 0
        val failures = mutableListOf<ImportFailure>()
        val held = mutableListOf<HeldDuplicate>()
    }

    private sealed interface FileOutcome {
        data object Imported : FileOutcome

        data object Cancelled : FileOutcome

        data class Failed(
            val failure: ImportFailure,
        ) : FileOutcome

        data class Held(
            val duplicate: HeldDuplicate,
        ) : FileOutcome
    }
}

/**
 * Runs [block]; `false` if it threw anything but cancellation. Used only for best-effort cleanup (including a
 * deleted track's file, spec 003), and for "Import anyway", where a failure is reported per file, so swallowing
 * the exception is intended.
 */
@Suppress("TooGenericExceptionCaught", "SwallowedException")
internal suspend fun runCatchingNonCancellation(block: suspend () -> Unit): Boolean =
    try {
        block()
        true
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (ignored: Exception) {
        false
    }

/** Thrown inside one file's import to fail just that file with [reason]. */
private class Rejected(
    val reason: ImportFailureReason,
) : Exception(reason.name)

private suspend fun TrackFileStore.stageOrReject(
    source: SourceRef,
    fileName: String,
): StagedFile =
    when (val result = stage(source, fileName)) {
        is StageResult.Staged -> result.file
        StageResult.Unreadable -> throw Rejected(ImportFailureReason.UNREADABLE)
        StageResult.NoSpace -> throw Rejected(ImportFailureReason.NO_SPACE)
    }

/** The staged copy's duration, read the way the player will; zero or less counts as damaged (AC-9). */
private suspend fun AudioProbe.durationOrReject(
    files: TrackFileStore,
    staged: StagedFile,
): Long =
    when (val result = probe(files.pathOf(staged.fileName))) {
        is ProbeResult.Audio -> result.durationMs.takeIf { it > 0 } ?: throw Rejected(ImportFailureReason.DAMAGED)
        ProbeResult.Unsupported -> throw Rejected(ImportFailureReason.UNSUPPORTED_FORMAT)
        ProbeResult.Damaged -> throw Rejected(ImportFailureReason.DAMAGED)
    }

/** A new track's fields (AC-10, AC-12): the title from the file name, and the edition's default colour. */
private fun newTrack(
    id: TrackId,
    originalName: String,
    staged: StagedFile,
    durationMs: Long,
    clock: Clock,
) = Track(
    id = id,
    title = titleFromFileName(originalName),
    fileName = staged.fileName,
    originalName = originalName,
    durationMs = durationMs,
    sizeBytes = staged.sizeBytes,
    contentHash = staged.sha256,
    importedAt = clock.now(),
)

/** Deletes a staged copy, even while the import's coroutine is being cancelled. Never throws. */
private suspend fun TrackFileStore.discardQuietly(staged: StagedFile) {
    withContext(NonCancellable) { runCatchingNonCancellation { discard(staged) } }
}
