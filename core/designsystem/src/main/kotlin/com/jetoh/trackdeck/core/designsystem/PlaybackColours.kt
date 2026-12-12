package com.jetoh.trackdeck.core.designsystem

import androidx.compose.ui.graphics.Color

/**
 * The only green and red in the app: playing and stopped (CLAUDE.md). Never an accent or tile colour. Both
 * meet WCAG AA on the bar (5.2:1 and 5.3:1), and always come with an icon and a word.
 */
object PlaybackColours {
    val Playing = Color(0xFF4CAF50)
    val Stopped = Color(0xFFFF6E6E)
}
