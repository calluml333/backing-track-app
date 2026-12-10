package com.jetoh.trackdeck

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.jetoh.trackdeck.ui.PlaceholderScreen
import com.jetoh.trackdeck.ui.theme.BackingTracksTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            BackingTracksTheme {
                PlaceholderScreen(versionName = BuildConfig.VERSION_NAME)
            }
        }
    }
}
