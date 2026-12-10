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
private val StageText = Color(0xFFF2F2F5)
private val StageTextMuted = Color(0xFFB4B4C0)

private fun stageColorScheme(accent: Color) =
    darkColorScheme(
        primary = accent,
        onPrimary = Color.Black,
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

/**
 * App theme. Always dark and never dynamic colour: on stage, contrast must be predictable
 * regardless of the device wallpaper or system setting. The accent follows the [edition].
 */
@Composable
fun TrackDeckTheme(
    edition: Edition,
    content: @Composable () -> Unit,
) {
    MaterialTheme(colorScheme = stageColorScheme(edition.accent()), content = content)
}
