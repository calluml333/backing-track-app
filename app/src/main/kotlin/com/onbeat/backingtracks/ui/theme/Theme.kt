package com.onbeat.backingtracks.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Stage palette: near-black surfaces and a high-contrast amber accent, readable in low light.
private val StageBlack = Color(0xFF0B0B0F)
private val StageSurface = Color(0xFF16161D)
private val StageAmber = Color(0xFFFFB300)
private val StageText = Color(0xFFF2F2F5)
private val StageTextMuted = Color(0xFFB4B4C0)

private val StageColorScheme =
    darkColorScheme(
        primary = StageAmber,
        onPrimary = Color.Black,
        background = StageBlack,
        onBackground = StageText,
        surface = StageSurface,
        onSurface = StageText,
        onSurfaceVariant = StageTextMuted,
    )

/**
 * App theme. Always dark and never dynamic colour: on stage, contrast must be predictable
 * regardless of the device wallpaper or system setting.
 */
@Composable
fun BackingTracksTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = StageColorScheme, content = content)
}
