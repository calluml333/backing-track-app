package com.jetoh.trackdeck

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.jetoh.trackdeck.feature.library.LibraryRoute
import com.jetoh.trackdeck.ui.theme.TrackDeckTheme
import dagger.hilt.android.AndroidEntryPoint

/** The single activity. For now it shows the library (spec 002); sets and the grid come in later specs. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            TrackDeckTheme(edition = BuildConfig.EDITION) {
                LibraryRoute(
                    appName = getString(R.string.edition_name),
                    versionName = BuildConfig.VERSION_NAME,
                )
            }
        }
    }
}
