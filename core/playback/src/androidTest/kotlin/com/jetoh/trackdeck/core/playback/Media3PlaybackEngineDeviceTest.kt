package com.jetoh.trackdeck.core.playback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jetoh.trackdeck.core.domain.playback.EngineEvent
import com.jetoh.trackdeck.core.domain.playback.EnginePhase
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.longs.shouldBeLessThan
import io.kotest.matchers.longs.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * The Media3 engine on a real device (spec 004; ADR-0008). Every call runs on the main thread, as in the app.
 * CI has no emulator: run with `connectedDebugAndroidTest` from the dev container (README).
 */
@RunWith(AndroidJUnit4::class)
class Media3PlaybackEngineDeviceTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    // The engine alone: the service needs the real app's Hilt setup, and is checked on the tablet by hand.
    private val engine = Media3PlaybackEngine(context).apply { startService = {} }
    private val events = mutableListOf<EngineEvent>()
    private val made = mutableListOf<File>()

    /** Runs a test body on the main thread, as the app does. Returns nothing, as JUnit 4 requires. */
    private fun onMain(block: suspend () -> Unit) = runBlocking<Unit> { withContext(Dispatchers.Main) { block() } }

    @After
    fun tearDown() {
        onMain { engine.unload() }
        made.forEach { it.delete() }
    }

    private fun wav(seconds: Double): File =
        writeTone(File(context.cacheDir, "engine-$seconds.wav"), seconds).also {
            made +=
                it
        }

    private suspend fun awaitReady() {
        withTimeout(TIMEOUT_MS) { while (engine.player.playbackState != Player.STATE_READY) delay(10) }
    }

    private suspend fun awaitEvent(event: EngineEvent) {
        withTimeout(TIMEOUT_MS) { while (event !in events) delay(10) }
    }

    @Test
    fun loadingGetsReadyWithoutSound() =
        onMain {
            engine.load(wav(3.0).path, "Test")
            awaitReady()

            engine.state.value.phase shouldBe EnginePhase.READY
            engine.player.isPlaying.shouldBeFalse()
            engine.state.value.durationMs shouldBe 3_000
        }

    @Test
    fun playsToTheEndAndSaysSo() =
        onMain {
            engine.setEventListener { events += it }
            engine.load(wav(1.0).path, "Test")
            awaitReady()

            engine.play()
            engine.player.isPlaying.shouldBeTrue()
            awaitEvent(EngineEvent.ENDED)

            engine.state.value.phase shouldBe EnginePhase.READY
            // A normal end is never mistaken for a file that ends early (AC-23).
            events shouldNotContain EngineEvent.FAILED
        }

    @Test
    fun stopReturnsToTheStartAndStaysLoaded() =
        onMain {
            engine.load(wav(3.0).path, "Test")
            awaitReady()
            engine.play()
            delay(500)

            engine.stop()

            engine.player.isPlaying.shouldBeFalse()
            engine.state.value.phase shouldBe EnginePhase.READY
            engine.state.value.positionMs shouldBe 0
            engine.player.mediaItemCount shouldBe 1
        }

    @Test
    fun seekingLandsWhereAsked() =
        onMain {
            engine.load(wav(3.0).path, "Test")
            awaitReady()

            engine.seekTo(2_000)
            awaitReady()

            abs(engine.player.currentPosition - 2_000) shouldBeLessThanOrEqual SEEK_TOLERANCE_MS
        }

    /** NFR-1: under 150 ms from Play to sound, measured to Media3's playout start. */
    @OptIn(UnstableApi::class) // AnalyticsListener is Media3 @UnstableApi (CLAUDE.md).
    @Test
    fun playStartsSoundInUnder150Milliseconds() =
        onMain {
            engine.load(wav(3.0).path, "Test")
            awaitReady()
            val latencies = mutableListOf<Long>()
            repeat(LATENCY_RUNS) {
                engine.stop()
                awaitReady()
                delay(200)
                val started = CompletableDeferred<Long>()
                val listener =
                    object : AnalyticsListener {
                        override fun onAudioPositionAdvancing(
                            eventTime: AnalyticsListener.EventTime,
                            playoutStartSystemTimeMs: Long,
                        ) {
                            started.complete(playoutStartSystemTimeMs)
                        }
                    }
                engine.player.addAnalyticsListener(listener)
                val pressed = System.currentTimeMillis()
                engine.play()
                latencies += withTimeout(TIMEOUT_MS) { started.await() } - pressed
                engine.player.removeAnalyticsListener(listener)
            }
            val sorted = latencies.sorted()
            Log.i(
                LOG_TAG,
                "Play to sound over $LATENCY_RUNS runs: median ${sorted[sorted.size / 2]} ms, worst ${sorted.last()} ms, all $latencies",
            )
            // AC-8 (amended in T5): the median is the target; the worst is reported, not failed on.
            sorted[sorted.size / 2] shouldBeLessThan MAX_LATENCY_MS
        }

    /** LIVE-3: another app taking audio focus doesn't pause or lower TrackDeck. */
    @Test
    fun anotherAppTakingAudioFocusDoesNotPause() =
        onMain {
            engine.load(wav(3.0).path, "Test")
            awaitReady()
            engine.play()
            val audio = context.getSystemService(AudioManager::class.java)
            val request =
                AudioFocusRequest
                    .Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
                    .build()
            try {
                audio.requestAudioFocus(request)
                delay(500)

                engine.player.isPlaying.shouldBeTrue()
                engine.player.volume shouldBe 1f
            } finally {
                audio.abandonAudioFocusRequest(request)
            }
        }

    /** AC-23: a file that can't be read reports a failure, with no crash. */
    @Test
    fun aMissingFileReportsAFailure() =
        onMain {
            engine.setEventListener { events += it }

            engine.load(File(context.cacheDir, "not-there.wav").path, "Test")
            awaitEvent(EngineEvent.FAILED)

            engine.player.isPlaying.shouldBeFalse()
        }

    /**
     * AC-23: a file that gets shorter while loaded (damaged under the player) fails when its sound runs out,
     * rather than playing silence to the old length. Seeking past the cut makes the player read the file again.
     */
    @Test
    fun aFileCutShortWhileLoadedReportsAFailure() =
        onMain {
            engine.setEventListener { events += it }
            val file = writeTone(File(context.cacheDir, "engine-cut.wav"), seconds = 60.0)
            made += file
            engine.load(file.path, "Test")
            awaitReady()

            RandomAccessFile(file, "rw").use { it.setLength(WAV_HEADER_BYTES + CUT_TO_SECONDS * BYTES_PER_SECOND) }
            engine.seekTo(SEEK_PAST_CUT_MS)
            engine.play()
            awaitEvent(EngineEvent.FAILED)

            engine.player.isPlaying.shouldBeFalse()
            events shouldNotContain EngineEvent.ENDED
        }

    private companion object {
        const val WAV_HEADER_BYTES = 44L
        const val BYTES_PER_SECOND = 44_100L * 2
        const val CUT_TO_SECONDS = 10L
        const val SEEK_PAST_CUT_MS = 40_000L
        const val TIMEOUT_MS = 5_000L
        const val SEEK_TOLERANCE_MS = 50L
        const val LATENCY_RUNS = 20
        const val MAX_LATENCY_MS = 150L
        const val LOG_TAG = "TrackDeckLatency"
    }
}

/** A 440 Hz tone as 16-bit mono 44.1 kHz PCM WAV, written by hand so the test needs no fixture. */
private fun writeTone(
    file: File,
    seconds: Double,
): File {
    val rate = 44_100
    val samples = (rate * seconds).toInt()
    val data = ByteArray(samples * 2)
    for (i in 0 until samples) {
        val value = (sin(2 * PI * 440 * i / rate) * Short.MAX_VALUE * 0.3).toInt()
        data[2 * i] = (value and 0xFF).toByte()
        data[2 * i + 1] = (value shr 8 and 0xFF).toByte()
    }
    RandomAccessFile(file, "rw").use { out ->
        out.setLength(0)

        fun int(v: Int) =
            out.write(byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte()))

        fun short(v: Int) = out.write(byteArrayOf(v.toByte(), (v shr 8).toByte()))
        out.writeBytes("RIFF")
        int(36 + data.size)
        out.writeBytes("WAVEfmt ")
        int(16)
        short(1)
        short(1)
        int(rate)
        int(rate * 2)
        short(2)
        short(16)
        out.writeBytes("data")
        int(data.size)
        out.write(data)
    }
    return file
}
