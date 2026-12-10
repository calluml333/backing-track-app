package com.jetoh.trackdeck.core.domain.library

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class FileNamesTest {
    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(
        "'Mr Brightside (backing).mp3', 'Mr Brightside (backing)'",
        "'song.final.wav', 'song.final'",
        "'noext', 'noext'",
        "'.wav', '.wav'",
        "'ends with dot.', 'ends with dot.'",
        "'Café – Señor 🎸.flac', 'Café – Señor 🎸'",
        "'  spaced  .ogg', '  spaced  '",
    )
    fun `title is the file name without its last extension`(
        name: String,
        title: String,
    ) {
        titleFromFileName(name) shouldBe title
    }

    @Test
    fun `a very long name is kept whole`() {
        val stem = "a".repeat(300)
        titleFromFileName("$stem.wav") shouldBe stem
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(
        "'Song.MP3', 'mp3'",
        "'Song.flac', 'flac'",
        "'noext', 'audio'",
        "'.wav', 'audio'",
        "'Song.', 'audio'",
        "'Song.wäv', 'audio'",
        "'Song.verylongextension', 'audio'",
        "'Song.m p3', 'audio'",
    )
    fun `private copies keep a plain lower-case extension or fall back`(
        name: String,
        extension: String,
    ) {
        privateExtensionFor(name) shouldBe extension
    }

    @Test
    fun `two files with the same name get different private names`() {
        privateFileName(TrackId("a"), "Intro.wav") shouldBe "a.wav"
        privateFileName(TrackId("b"), "Intro.wav") shouldBe "b.wav"
    }
}
