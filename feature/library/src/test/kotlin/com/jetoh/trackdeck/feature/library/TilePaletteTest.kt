package com.jetoh.trackdeck.feature.library

import androidx.compose.ui.graphics.Color
import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.TileText
import com.jetoh.trackdeck.core.domain.library.defaultText
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.doubles.shouldBeGreaterThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** The tile palette (spec 003, AC-5 to AC-7; NFR-7). Plain WCAG 2 and HSL arithmetic, so no Android is needed. */
class TilePaletteTest {
    private val named = TileColour.entries - TileColour.DEFAULT

    private fun Color.relativeLuminance(): Double {
        fun channel(value: Float): Double {
            val c = value.toDouble()
            return if (c <= 0.039_28) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(red) + 0.7152 * channel(green) + 0.0722 * channel(blue)
    }

    private fun contrastWith(
        text: TileText,
        colour: Color,
    ): Double =
        when (text) {
            TileText.WHITE -> 1.05 / (colour.relativeLuminance() + 0.05)
            TileText.BLACK -> (colour.relativeLuminance() + 0.05) / 0.05
        }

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
        contrastWith(colour.defaultText, NamedTileColours.getValue(colour)) shouldBeGreaterThanOrEqual 4.5
    }

    @ParameterizedTest
    @EnumSource(TileColour::class, names = ["DEFAULT"], mode = EnumSource.Mode.EXCLUDE)
    fun `no colour is green or red, which mean playing and stopped`(colour: TileColour) {
        val (hue, saturation) = NamedTileColours.getValue(colour).hueAndSaturation()
        val green = hue in 90.0..165.0
        val red = (hue <= 20.0 || hue >= 340.0) && saturation > 0.4
        (green || red) shouldBe false
    }

    @Test
    fun `every colour has its own name for the swatches and TalkBack`() {
        TileColour.entries.map { it.nameRes() }.toSet() shouldHaveSize TileColour.entries.size
    }
}
