package com.jetoh.trackdeck.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.jetoh.trackdeck.core.domain.Edition

// Stage palette: near-black surfaces and a high-contrast accent per edition, readable in low light.
// Green and red are reserved for playback status (playing, stopped), so they are never an accent.
private val StageBlack = Color(0xFF0B0B0F)
private val StageSurface = Color(0xFF16161D)
private val LiteAmber = Color(0xFFFFB300)
private val ProViolet = Color(0xFFA78BFA)

// Each edition's tile colour: a deep shade of its accent, so white titles stay readable on a tile and the
// full accent remains free to highlight the active and cued tiles (spec 002, AC-12a). Checked by ThemeTest.
internal val LiteDeepAmber = Color(0xFF7A4A00)
internal val ProDeepViolet = Color(0xFF4B2A9A)
internal val TileText = Color.White
private val StageText = Color(0xFFF2F2F5)
private val StageTextMuted = Color(0xFFB4B4C0)

private fun stageColorScheme(
    accent: Color,
    tile: Color,
) = darkColorScheme(
    primary = accent,
    onPrimary = Color.Black,
    // TileColour.DEFAULT is drawn as primaryContainer (spec 002, AC-12a).
    primaryContainer = tile,
    onPrimaryContainer = TileText,
    background = StageBlack,
    onBackground = StageText,
    surface = StageSurface,
    onSurface = StageText,
    onSurfaceVariant = StageTextMuted,
)

/** The accent for each edition: amber for Lite, violet for Pro (spec 001; ADR-0004). */
fun Edition.accent(): Color =
    when (this) {
        Edition.LITE -> LiteAmber
        Edition.PRO -> ProViolet
    }

/** The default tile colour for each edition: deep amber for Lite, deep violet for Pro (spec 002, AC-12a). */
fun Edition.tileShade(): Color =
    when (this) {
        Edition.LITE -> LiteDeepAmber
        Edition.PRO -> ProDeepViolet
    }

/**
 * App theme. Always dark and never dynamic colour: on stage, contrast must be predictable
 * regardless of the device wallpaper or system setting. The accent follows the [edition].
 */
@Composable
fun TrackDeckTheme(
    edition: Edition,
    content: @Composable () -> Unit,
) {
    MaterialTheme(colorScheme = stageColorScheme(edition.accent(), edition.tileShade()), content = content)
}
