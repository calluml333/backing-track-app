package com.jetoh.trackdeck.ui.theme

import androidx.compose.ui.graphics.Color
import com.jetoh.trackdeck.core.domain.Edition
import io.kotest.matchers.doubles.shouldBeGreaterThanOrEqual
import io.kotest.matchers.doubles.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import kotlin.math.abs
import kotlin.math.pow

/** The edition tile shades (spec 002, AC-12a; NFR-7). Plain WCAG 2 arithmetic, so no Android is needed. */
class ThemeTest {
    private fun Color.relativeLuminance(): Double {
        fun channel(value: Float): Double {
            val c = value.toDouble()
            return if (c <= 0.039_28) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(red) + 0.7152 * channel(green) + 0.0722 * channel(blue)
    }

    private fun contrast(
        a: Color,
        b: Color,
    ): Double {
        val (light, dark) = listOf(a.relativeLuminance(), b.relativeLuminance()).sortedDescending()
        return (light + 0.05) / (dark + 0.05)
    }

    /** Hue in degrees, 0 to 360. */
    private fun Color.hue(): Double {
        val max = maxOf(red, green, blue)
        val delta = (max - minOf(red, green, blue)).toDouble()
        val sector =
            when (max) {
                red -> ((green - blue) / delta).mod(6.0)
                green -> (blue - red) / delta + 2
                else -> (red - green) / delta + 4
            }
        return sector * 60
    }

    @ParameterizedTest
    @EnumSource(Edition::class)
    fun `white tile titles meet WCAG AA contrast`(edition: Edition) {
        contrast(TileText, edition.tileShade()) shouldBeGreaterThanOrEqual 4.5
    }

    @ParameterizedTest
    @EnumSource(Edition::class)
    fun `the tile shade is neither green nor red, which mean playing and stopped`(edition: Edition) {
        val hue = edition.tileShade().hue()
        (hue in 90.0..150.0) shouldNotBe true
        (hue < 15.0 || hue > 345.0) shouldNotBe true
    }

    @ParameterizedTest
    @EnumSource(Edition::class)
    fun `the tile shade is a deeper version of the edition's accent`(edition: Edition) {
        // Same family of hue as the accent, within 30 degrees, and darker.
        val difference = abs(edition.tileShade().hue() - edition.accent().hue())
        minOf(difference, 360 - difference) shouldBeLessThanOrEqual 30.0
        edition.accent().relativeLuminance() shouldBeGreaterThanOrEqual edition.tileShade().relativeLuminance()
    }
}
