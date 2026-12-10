package com.jetoh.trackdeck.core.playback

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jetoh.trackdeck.core.domain.library.ProbeResult
import io.kotest.matchers.longs.shouldBeInRange
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Probes every fixture from `scripts/make-audio-fixtures.sh` on a real device (spec 002, AC-8 and AC-9).
 * CI has no emulator: run with `connectedDebugAndroidTest` from the dev container (README).
 */
@RunWith(AndroidJUnit4::class)
class Media3AudioProbeDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val probe = Media3AudioProbe(instrumentation.targetContext)

    /** Copies a fixture out of the test APK's assets, since the probe reads files the way imports store them. */
    private fun probe(fixture: String): ProbeResult {
        val file = File(instrumentation.targetContext.cacheDir, "probe-$fixture")
        instrumentation.context.assets.open("fixtures/$fixture").use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        return try {
            runBlocking { probe.probe(file.path) }
        } finally {
            file.delete()
        }
    }

    private fun assertOneSecondOfAudio(fixture: String) {
        val audio = probe(fixture).shouldBeInstanceOf<ProbeResult.Audio>()
        audio.durationMs shouldBeInRange 900L..1_100L
    }

    @Test
    fun wavIsAudio() = assertOneSecondOfAudio("tone.wav")

    @Test
    fun mp3IsAudio() = assertOneSecondOfAudio("tone.mp3")

    @Test
    fun m4aAacIsAudio() = assertOneSecondOfAudio("tone.m4a")

    @Test
    fun flacIsAudio() = assertOneSecondOfAudio("tone.flac")

    @Test
    fun oggVorbisIsAudio() = assertOneSecondOfAudio("tone-vorbis.ogg")

    @Test
    fun oggOpusIsAudio() = assertOneSecondOfAudio("tone-opus.ogg")

    @Test
    fun audioWithTheWrongExtensionIsStillAudio() = assertOneSecondOfAudio("misnamed.wav")

    @Test
    fun textNamedMp3IsUnsupported() {
        probe("text-as.mp3") shouldBe ProbeResult.Unsupported
    }

    @Test
    fun midiIsUnsupported() {
        probe("tune.mid") shouldBe ProbeResult.Unsupported
    }

    @Test
    fun truncatedWavIsDamaged() {
        probe("truncated.wav") shouldBe ProbeResult.Damaged
    }

    @Test
    fun emptyFileIsDamaged() {
        probe("empty.mp3") shouldBe ProbeResult.Damaged
    }
}
