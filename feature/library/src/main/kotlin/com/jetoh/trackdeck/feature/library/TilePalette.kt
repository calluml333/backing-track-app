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
        TileColour.BLUE to Color(0xFF1E5AA8),
        TileColour.CYAN to Color(0xFF00687A),
        TileColour.INDIGO to Color(0xFF3949AB),
        TileColour.PURPLE to Color(0xFF7B2FA0),
        TileColour.PINK to Color(0xFFA0287E),
        TileColour.BROWN to Color(0xFF5D4037),
        TileColour.SLATE to Color(0xFF455A64),
    )

/** The colour's name, for the swatches and TalkBack (spec 003, AC-7). */
@StringRes
internal fun TileColour.nameRes(): Int =
    when (this) {
        TileColour.DEFAULT -> R.string.tile_colour_default
        TileColour.BLUE -> R.string.tile_colour_blue
        TileColour.CYAN -> R.string.tile_colour_cyan
        TileColour.INDIGO -> R.string.tile_colour_indigo
        TileColour.PURPLE -> R.string.tile_colour_purple
        TileColour.PINK -> R.string.tile_colour_pink
        TileColour.BROWN -> R.string.tile_colour_brown
        TileColour.SLATE -> R.string.tile_colour_slate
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
