package com.jetoh.trackdeck.core.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink

/**
 * Passes audio straight through, and notes when the decoder has sent its last sound (spec 004, AC-23).
 *
 * A file whose header promises more audio than it holds (cut short, half-copied, a broken export) doesn't raise
 * an error in Media3: the sound simply ends, and the clock runs on in silence to the length in the header. The
 * engine compares this note with the position to catch it (found on the tablet in T5).
 */
@OptIn(UnstableApi::class) // ForwardingAudioSink is Media3 @UnstableApi (CLAUDE.md).
internal class EndWatchingAudioSink(
    sink: AudioSink,
) : ForwardingAudioSink(sink) {
    /** True once the last sound has been handed over, until the next seek or file. Read on the main thread. */
    @Volatile
    var inputEnded = false
        private set

    override fun playToEndOfStream() {
        inputEnded = true
        super.playToEndOfStream()
    }

    override fun flush() {
        inputEnded = false
        super.flush()
    }

    override fun reset() {
        inputEnded = false
        super.reset()
    }
}

/** Media3's usual renderers, with the audio going through an [EndWatchingAudioSink]. */
@OptIn(UnstableApi::class) // DefaultRenderersFactory.buildAudioSink is Media3 @UnstableApi (CLAUDE.md).
internal class EndWatchingRenderersFactory(
    context: Context,
) : DefaultRenderersFactory(context) {
    lateinit var sink: EndWatchingAudioSink
        private set

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioOutputPlaybackParameters: Boolean,
    ): AudioSink =
        EndWatchingAudioSink(
            checkNotNull(super.buildAudioSink(context, enableFloatOutput, enableAudioOutputPlaybackParameters)),
        ).also { sink = it }
}
