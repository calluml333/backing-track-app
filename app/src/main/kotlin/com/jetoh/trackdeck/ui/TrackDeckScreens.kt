package com.jetoh.trackdeck.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.jetoh.trackdeck.feature.library.LibraryRoute
import com.jetoh.trackdeck.feature.player.PlayerBarRoute
import com.jetoh.trackdeck.feature.sets.AddTracksRoute
import com.jetoh.trackdeck.feature.sets.SetNavigation
import com.jetoh.trackdeck.feature.sets.SetRoute
import com.jetoh.trackdeck.feature.sets.SetsRoute

/** The app's screens. The set is the main screen; the others go back to it (spec 005, plan: App). */
private enum class Screen { SET, SETS, NEW_SET, LIBRARY, ADD_TRACKS }

/**
 * Which screen shows: a small saved state, kept across rotation and Android stopping the app, rather than a
 * navigation library (ADR-0009). Back from any other screen returns to the set. The player bar, from
 * :feature:player, is at the bottom of every screen (spec 004).
 */
@Composable
fun TrackDeckScreens(
    appName: String,
    versionName: String,
) {
    var screen by rememberSaveable { mutableStateOf(Screen.SET) }
    val toSet = { screen = Screen.SET }
    val bar = @Composable { PlayerBarRoute() }
    BackHandler(enabled = screen != Screen.SET, onBack = toSet)
    when (screen) {
        Screen.SET -> {
            SetRoute(
                navigation =
                    SetNavigation(
                        openSets = { screen = Screen.SETS },
                        openLibrary = { screen = Screen.LIBRARY },
                        addTracks = { screen = Screen.ADD_TRACKS },
                        newSet = { screen = Screen.NEW_SET },
                    ),
                bottomBar = bar,
            )
        }

        Screen.SETS, Screen.NEW_SET -> {
            SetsRoute(
                onBack = toSet,
                onShowSet = toSet,
                startWithNewSet = screen == Screen.NEW_SET,
                bottomBar = bar,
            )
        }

        Screen.LIBRARY -> {
            LibraryRoute(appName = appName, versionName = versionName, onBack = toSet, bottomBar = bar)
        }

        Screen.ADD_TRACKS -> {
            AddTracksRoute(onBack = toSet, onShowSet = toSet, bottomBar = bar)
        }
    }
}
