package com.jetoh.trackdeck.core.playback

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.source.UnrecognizedInputFormatException
import androidx.media3.inspector.MetadataRetriever
import com.jetoh.trackdeck.core.domain.library.AudioProbe
import com.jetoh.trackdeck.core.domain.library.ProbeResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds

private val PROBE_TIMEOUT = 10.seconds
private const val MICROS_PER_MILLI = 1_000L

/**
 * Reads a file the way the player will: Media3's [MetadataRetriever], with the same extractors ExoPlayer uses
 * (spec 002, AC-8 and AC-9; ADR-0006). The format is found by reading the file, never from its name.
 *
 * Media3 marks `MetadataRetriever`, track groups and its exceptions `@UnstableApi`: their signatures may change
 * between releases. That is accepted because it's the documented way to read a file's tracks without playing
 * it, Media3 is pinned (ADR-0003), and an upgrade's compile and device tests would show any change.
 */
@OptIn(UnstableApi::class)
class Media3AudioProbe
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : AudioProbe {
        override suspend fun probe(path: String): ProbeResult {
            val file = File(path)
            // An empty file can't be sniffed at all; it is a damaged import, not an unknown format (spec edge cases).
            val empty = withContext(Dispatchers.IO) { file.length() == 0L }
            if (empty) return ProbeResult.Damaged
            return withTimeoutOrNull(PROBE_TIMEOUT) { retrieve(file) } ?: ProbeResult.Damaged
        }

        // Any failure to read the file is a probe result, never a crash; cancellation still propagates.
        @Suppress("TooGenericExceptionCaught")
        private suspend fun retrieve(file: File): ProbeResult =
            MetadataRetriever.Builder(context, MediaItem.fromUri(Uri.fromFile(file))).build().use { retriever ->
                try {
                    val groups = retriever.retrieveTrackGroups().await()
                    val mimeTypes = (0 until groups.length).map { groups[it].getFormat(0).sampleMimeType }
                    probeResultOf(mimeTypes, retriever.retrieveDurationUs().await())
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (failure: Exception) {
                    probeResultOf(failure)
                }
            }
    }

/** A readable file is audio if any of its tracks is audio and it has a positive duration. */
@OptIn(UnstableApi::class) // MimeTypes.isAudio; see the class comment
internal fun probeResultOf(
    trackMimeTypes: List<String?>,
    durationUs: Long,
): ProbeResult =
    when {
        trackMimeTypes.none { MimeTypes.isAudio(it) } -> ProbeResult.Unsupported
        durationUs == C.TIME_UNSET || durationUs <= 0 -> ProbeResult.Damaged
        else -> ProbeResult.Audio(durationUs / MICROS_PER_MILLI)
    }

/**
 * No extractor recognising the file means it isn't a supported format (AC-9). Anything else (a recognised
 * format that fails part way, a truncated header) is a damaged file.
 */
@OptIn(UnstableApi::class)
internal fun probeResultOf(
    failure: Throwable,
    isUnrecognisedFormat: (Throwable) -> Boolean = { it is UnrecognizedInputFormatException },
): ProbeResult {
    val unrecognised = generateSequence(failure) { it.cause }.any(isUnrecognisedFormat)
    return if (unrecognised) ProbeResult.Unsupported else ProbeResult.Damaged
}
