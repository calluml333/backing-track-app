package com.jetoh.trackdeck.core.domain.library

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

/** Tile text colour (spec 003, Amendment A: AC-20, AC-21, AC-23). */
class TileTextTest {
    @Test
    fun `the bright colours come last, after the deep ones`() {
        TileColour.entries.takeLast(3) shouldContainExactly listOf(TileColour.YELLOW, TileColour.SKY, TileColour.SILVER)
    }

    @ParameterizedTest
    @EnumSource(TileColour::class, names = ["YELLOW", "SKY", "SILVER"])
    fun `bright colours take black text`(colour: TileColour) {
        colour.defaultText shouldBe TileText.BLACK
    }

    @ParameterizedTest
    @EnumSource(TileColour::class, names = ["YELLOW", "SKY", "SILVER"], mode = EnumSource.Mode.EXCLUDE)
    fun `Default and the deep colours take white text`(colour: TileColour) {
        colour.defaultText shouldBe TileText.WHITE
    }

    @Test
    fun `with Automatic, a tile uses its colour's text`() {
        track().copy(colour = TileColour.SKY).tileText() shouldBe TileText.BLACK
        track().copy(colour = TileColour.BLUE).tileText() shouldBe TileText.WHITE
    }

    @Test
    fun `with Automatic, changing the colour changes the text`() {
        val yellow = track().copy(colour = TileColour.YELLOW, textColour = null)

        yellow.copy(colour = TileColour.PURPLE).tileText() shouldBe TileText.WHITE
    }

    @Test
    fun `a chosen text colour is kept, whatever the colour`() {
        val chosen = track().copy(colour = TileColour.YELLOW, textColour = TileText.WHITE)

        chosen.tileText() shouldBe TileText.WHITE
        chosen.copy(colour = TileColour.BLUE).tileText() shouldBe TileText.WHITE
    }

    @Test
    fun `a new track is Automatic`() {
        track().textColour shouldBe null
    }
}
