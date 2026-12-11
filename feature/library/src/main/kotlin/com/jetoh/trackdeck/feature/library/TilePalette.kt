package com.jetoh.trackdeck.feature.library

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.TileText
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * The named tile colours (spec 003, AC-5, AC-6). Deep shades that take white text at WCAG AA or better, and
 * are never green or red, which mean playing and stopped. They look the same in both editions.
 * [TileColour.DEFAULT] isn't here: it follows the app's theme (see [tileColour]).
 */
internal val NamedTileColours: Map<TileColour, Color> =
    mapOf(
        // A deep blue: a lighter blue (#1E5AA8) was too close to it on the tablet, so it was dropped (T8).
        TileColour.BLUE to Color(0xFF3949AB),
        TileColour.CYAN to Color(0xFF00687A),
        TileColour.PURPLE to Color(0xFF7B2FA0),
        TileColour.PINK to Color(0xFFA0287E),
        // Deep enough for white text, and kept clear of red (stopped) and Lite's deep amber Default.
        TileColour.ORANGE to Color(0xFFB34700),
        TileColour.BROWN to Color(0xFF5D4037),
        TileColour.SLATE to Color(0xFF455A64),
        // Bright colours, with black text (spec 003, AC-23).
        TileColour.YELLOW to Color(0xFFFFD60A),
        TileColour.SKY to Color(0xFF7CC4FA),
        TileColour.SILVER to Color(0xFFC9CED6),
    )

/** The colour's name, for the swatches and TalkBack (spec 003, AC-7). */
@StringRes
internal fun TileColour.nameRes(): Int =
    when (this) {
        TileColour.DEFAULT -> R.string.tile_colour_default
        TileColour.BLUE -> R.string.tile_colour_blue
        TileColour.CYAN -> R.string.tile_colour_cyan
        TileColour.PURPLE -> R.string.tile_colour_purple
        TileColour.PINK -> R.string.tile_colour_pink
        TileColour.ORANGE -> R.string.tile_colour_orange
        TileColour.BROWN -> R.string.tile_colour_brown
        TileColour.SLATE -> R.string.tile_colour_slate
        TileColour.YELLOW -> R.string.tile_colour_yellow
        TileColour.SKY -> R.string.tile_colour_sky
        TileColour.SILVER -> R.string.tile_colour_silver
    }

/**
 * A tile colour as drawn. [TileColour.DEFAULT] is the theme's `primaryContainer`, the edition's deep shade
 * (deep amber in Lite, deep violet in Pro; spec 002, AC-12a), so it will follow the app colour setting
 * (SETT-2, spec 007) with no change here.
 */
@Composable
@ReadOnlyComposable
internal fun tileColour(colour: TileColour): Color =
    NamedTileColours[colour] ?: MaterialTheme.colorScheme.primaryContainer

/** WCAG AA's minimum contrast for text (spec 003, AC-6, AC-20, AC-22). */
internal const val MIN_CONTRAST = 4.5

/** The colour a tile's title is drawn in. */
internal fun TileText.toColor(): Color =
    when (this) {
        TileText.WHITE -> Color.White
        TileText.BLACK -> Color.Black
    }

/** The WCAG 2 contrast ratio between two colours, from 1:1 to 21:1. */
internal fun contrast(
    background: Color,
    text: Color,
): Double {
    val lighter = max(background.relativeLuminance(), text.relativeLuminance())
    val darker = min(background.relativeLuminance(), text.relativeLuminance())
    return (lighter + LUMINANCE_OFFSET) / (darker + LUMINANCE_OFFSET)
}

/** Whether [text] on [background] is below AA, so the edit screen warns (spec 003, AC-22). */
internal fun isHardToRead(
    background: Color,
    text: TileText,
): Boolean = contrast(background, text.toColor()) < MIN_CONTRAST

// WCAG 2's relative luminance, from sRGB.
private fun Color.relativeLuminance(): Double {
    fun channel(value: Float): Double {
        val c = value.toDouble()
        return if (c <= SRGB_LINEAR_LIMIT) c / SRGB_LINEAR_SCALE else ((c + SRGB_OFFSET) / SRGB_SCALE).pow(SRGB_GAMMA)
    }
    return RED_WEIGHT * channel(red) + GREEN_WEIGHT * channel(green) + BLUE_WEIGHT * channel(blue)
}

private const val LUMINANCE_OFFSET = 0.05
private const val SRGB_LINEAR_LIMIT = 0.039_28
private const val SRGB_LINEAR_SCALE = 12.92
private const val SRGB_OFFSET = 0.055
private const val SRGB_SCALE = 1.055
private const val SRGB_GAMMA = 2.4
private const val RED_WEIGHT = 0.2126
private const val GREEN_WEIGHT = 0.7152
private const val BLUE_WEIGHT = 0.0722
