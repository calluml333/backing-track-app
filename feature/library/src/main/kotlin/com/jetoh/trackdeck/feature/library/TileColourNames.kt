package com.jetoh.trackdeck.feature.library

import androidx.annotation.StringRes
import com.jetoh.trackdeck.core.domain.library.TileColour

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
