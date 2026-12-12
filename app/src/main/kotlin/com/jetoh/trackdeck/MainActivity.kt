package com.jetoh.trackdeck

import android.media.AudioManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.jetoh.trackdeck.ui.TrackDeckScreens
import com.jetoh.trackdeck.ui.theme.TrackDeckTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * The single activity. It shows the active set (spec 005), with the sets, the library and Add tracks a tap away,
 * and the player bar (spec 004) under every screen. The grid comes in spec 006.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // The screen stays on while TrackDeck is in front, playing or not (spec 004, AC-15; a setting in 007).
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // The volume buttons change TrackDeck's volume, not the ringer (AC-19).
        volumeControlStream = AudioManager.STREAM_MUSIC
        setContent {
            TrackDeckTheme(edition = BuildConfig.EDITION) {
                TrackDeckScreens(appName = getString(R.string.edition_name), versionName = BuildConfig.VERSION_NAME)
            }
        }
    }
}
