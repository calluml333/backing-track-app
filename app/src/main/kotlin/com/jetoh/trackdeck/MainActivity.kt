package com.jetoh.trackdeck

import android.media.AudioManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.jetoh.trackdeck.feature.library.LibraryRoute
import com.jetoh.trackdeck.feature.player.PlayerBarRoute
import com.jetoh.trackdeck.ui.theme.TrackDeckTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * The single activity. For now it shows the library (spec 002) with the player bar under it (spec 004); sets
 * and the grid come in later specs.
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
                LibraryRoute(
                    appName = getString(R.string.edition_name),
                    versionName = BuildConfig.VERSION_NAME,
                    bottomBar = { PlayerBarRoute() },
                )
            }
        }
    }
}
