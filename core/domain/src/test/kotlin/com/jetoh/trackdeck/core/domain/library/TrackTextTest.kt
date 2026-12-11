package com.jetoh.trackdeck.core.domain.library

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class TrackTextTest {
    @ParameterizedTest
    @ValueSource(strings = ["", " ", "   ", "\n", " \r\n\t "])
    fun `a blank title is not a title`(raw: String) {
        cleanTitle(raw).shouldBeNull()
    }

    @Test
    fun `surrounding spaces are trimmed from a title`() {
        cleanTitle("  Mr Brightside  ") shouldBe "Mr Brightside"
    }

    @Test
    fun `line breaks in a title become spaces`() {
        cleanTitle("Mr\nBrightside\r\n(backing)") shouldBe "Mr Brightside (backing)"
    }

    @Test
    fun `emoji, accents and other scripts are kept exactly`() {
        cleanTitle("Café – Señor 🎸 東京") shouldBe "Café – Señor 🎸 東京"
    }

    @Test
    fun `a title over 100 characters is cut to 100`() {
        cleanTitle("a".repeat(150)) shouldBe "a".repeat(MAX_TITLE_LENGTH)
    }

    @Test
    fun `cutting a title never splits an emoji`() {
        val title = cleanTitle("a".repeat(MAX_TITLE_LENGTH - 1) + "🎸🎸")
        title shouldBe "a".repeat(MAX_TITLE_LENGTH - 1)
    }

    @Test
    fun `a title cut just before a space loses the trailing space`() {
        cleanTitle("a".repeat(MAX_TITLE_LENGTH - 1) + " b") shouldBe "a".repeat(MAX_TITLE_LENGTH - 1)
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "  ", "\n\n"])
    fun `a blank note is no note`(raw: String) {
        cleanNote(raw).shouldBeNull()
    }

    @Test
    fun `no note stays no note`() {
        cleanNote(null).shouldBeNull()
    }

    @Test
    fun `a note is one line, trimmed`() {
        cleanNote("  capo 2\ndrummer counts in ") shouldBe "capo 2 drummer counts in"
    }

    @Test
    fun `a note over 200 characters is cut to 200`() {
        cleanNote("n".repeat(250)) shouldBe "n".repeat(MAX_NOTE_LENGTH)
    }

    @Test
    fun `the default colour comes first in the palette`() {
        TileColour.entries.first() shouldBe TileColour.DEFAULT
        TileColour.entries.size shouldBe 11 // 8 deep colours, then 3 bright ones (Amendment A, AC-23)
    }
}
