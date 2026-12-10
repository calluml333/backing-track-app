package com.jetoh.trackdeck.core.playback

import androidx.media3.common.C
import androidx.media3.common.ParserException
import com.jetoh.trackdeck.core.domain.library.ProbeResult
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.io.EOFException
import java.io.IOException

class ProbeResultTest {
    @Test
    fun `a file with an audio track and a duration is audio`() {
        probeResultOf(listOf("audio/mpeg"), 1_023_000) shouldBe ProbeResult.Audio(1_023)
    }

    @Test
    fun `any audio track among others counts`() {
        probeResultOf(listOf("video/avc", null, "audio/mp4a-latm"), 5_000_000) shouldBe ProbeResult.Audio(5_000)
    }

    @Test
    fun `a file with no audio track is unsupported`() {
        probeResultOf(listOf("video/avc"), 5_000_000) shouldBe ProbeResult.Unsupported
        probeResultOf(emptyList(), 5_000_000) shouldBe ProbeResult.Unsupported
    }

    @Test
    fun `audio without a usable duration is damaged`() {
        probeResultOf(listOf("audio/flac"), C.TIME_UNSET) shouldBe ProbeResult.Damaged
        probeResultOf(listOf("audio/flac"), 0) shouldBe ProbeResult.Damaged
    }

    @Test
    fun `a file no extractor recognises is unsupported, even when wrapped`() {
        probeResultOf(Unrecognised(), isUnrecognised) shouldBe ProbeResult.Unsupported
        probeResultOf(IOException("load failed", Unrecognised()), isUnrecognised) shouldBe ProbeResult.Unsupported
    }

    // Media3's UnrecognizedInputFormatException needs an android.net.Uri, which is only a stub on the JVM, so a
    // stand-in exception is used here. The device test proves the real one maps to Unsupported (text-as.mp3).
    private class Unrecognised : Exception()

    private val isUnrecognised = { failure: Throwable -> failure is Unrecognised }

    @Test
    fun `a recognised file that fails part way is damaged`() {
        probeResultOf(ParserException.createForUnsupportedContainerFeature("odd box")) shouldBe ProbeResult.Damaged
        probeResultOf(EOFException()) shouldBe ProbeResult.Damaged
        probeResultOf(ParserException.createForMalformedContainer("bad header", null)) shouldBe ProbeResult.Damaged
    }
}
