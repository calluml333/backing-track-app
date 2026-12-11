package com.jetoh.trackdeck.feature.library

import androidx.compose.ui.graphics.Color
import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.TileText
import com.jetoh.trackdeck.core.domain.library.defaultText
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** The tile palette (spec 003, AC-5 to AC-7; NFR-7). Plain WCAG 2 and HSL arithmetic, so no Android is needed. */
class TilePaletteTest {
    private val named = TileColour.entries - TileColour.DEFAULT

    /** Hue in degrees and HSL saturation, 0 to 1. */
    private fun Color.hueAndSaturation(): Pair<Double, Double> {
        val high = max(red, max(green, blue)).toDouble()
        val low = min(red, min(green, blue)).toDouble()
        val delta = high - low
        if (delta == 0.0) return 0.0 to 0.0
        val hue =
            when (high) {
                red.toDouble() -> 60 * (((green - blue) / delta).mod(6.0))
                green.toDouble() -> 60 * ((blue - red) / delta + 2)
                else -> 60 * ((red - green) / delta + 4)
            }
        val lightness = (high + low) / 2
        return hue to delta / (1 - abs(2 * lightness - 1))
    }

    @Test
    fun `every colour but the default has its own shade`() {
        NamedTileColours.keys shouldContainExactlyInAnyOrder named
        NamedTileColours.values.toSet() shouldHaveSize named.size
    }

    @ParameterizedTest
    @EnumSource(TileColour::class, names = ["DEFAULT"], mode = EnumSource.Mode.EXCLUDE)
    fun `each colour's default text meets WCAG AA contrast`(colour: TileColour) {
        contrast(NamedTileColours.getValue(colour), colour.defaultText.toColor()) shouldBeGreaterThanOrEqual
            MIN_CONTRAST
    }

    @ParameterizedTest
    @EnumSource(TileColour::class, names = ["DEFAULT"], mode = EnumSource.Mode.EXCLUDE)
    fun `no colour is green or red, which mean playing and stopped`(colour: TileColour) {
        val (hue, saturation) = NamedTileColours.getValue(colour).hueAndSaturation()
        val green = hue in 90.0..165.0
        val red = (hue <= 20.0 || hue >= 340.0) && saturation > 0.4
        (green || red) shouldBe false
    }

    @ParameterizedTest
    @EnumSource(TileColour::class, names = ["DEFAULT"], mode = EnumSource.Mode.EXCLUDE)
    fun `no colour's own text gets the hard-to-read warning`(colour: TileColour) {
        isHardToRead(NamedTileColours.getValue(colour), colour.defaultText) shouldBe false
    }

    @Test
    fun `contrast matches the WCAG extremes, either way round`() {
        contrast(Color.Black, Color.White) shouldBe (21.0 plusOrMinus 0.01)
        contrast(Color.White, Color.Black) shouldBe (21.0 plusOrMinus 0.01)
        contrast(Color.White, Color.White) shouldBe (1.0 plusOrMinus 0.001)
    }

    @Test
    fun `a chosen text that is hard to read is warned about`() {
        isHardToRead(NamedTileColours.getValue(TileColour.BLUE), TileText.BLACK) shouldBe true
        isHardToRead(NamedTileColours.getValue(TileColour.YELLOW), TileText.WHITE) shouldBe true
        isHardToRead(NamedTileColours.getValue(TileColour.YELLOW), TileText.BLACK) shouldBe false
    }

    @Test
    fun `the palette has 11 colours, the last three bright with black text`() {
        TileColour.entries shouldHaveSize 11
        TileColour.entries
            .takeLast(3)
            .map { it.defaultText }
            .toSet() shouldBe setOf(TileText.BLACK)
    }

    @Test
    fun `every colour has its own name for the swatches and TalkBack`() {
        TileColour.entries.map { it.nameRes() }.toSet() shouldHaveSize TileColour.entries.size
    }
}
