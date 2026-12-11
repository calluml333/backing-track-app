package com.jetoh.trackdeck.feature.library

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.jetoh.trackdeck.core.domain.library.TileColour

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
