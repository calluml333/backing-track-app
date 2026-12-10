package com.jetoh.trackdeck.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.jetoh.trackdeck.core.domain.Edition
import com.jetoh.trackdeck.core.domain.library.ImportState
import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.feature.library.LibraryScreen
import com.jetoh.trackdeck.feature.library.LibraryUiState
import com.jetoh.trackdeck.feature.library.TrackRow
import com.jetoh.trackdeck.ui.theme.TrackDeckTheme

// The library screen in each edition's theme (spec 002, AC-12a). The theme lives in :app, so these do too.

private val sampleState =
    LibraryUiState(
        tracks =
            listOf(
                TrackRow(TrackId("1"), "Encore (backing)", "1:02:03", TileColour.DEFAULT, TrackHealth.OK),
                TrackRow(TrackId("2"), "Intro", "0:45", TileColour.DEFAULT, TrackHealth.MISSING),
                TrackRow(TrackId("3"), "Mr Brightside (backing)", "3:45", TileColour.DEFAULT, TrackHealth.DAMAGED),
            ),
        loading = false,
        import = ImportState.Running(current = 3, total = 8, imported = 2),
    )

@Composable
private fun LibraryPreview(
    edition: Edition,
    name: String,
) {
    TrackDeckTheme(edition = edition) {
        LibraryScreen(
            state = sampleState,
            appName = name,
            versionName = "0.0.1",
            onImport = {},
            onCancelImport = {},
            onResolveDuplicates = {},
            onDismissSummary = {},
        )
    }
}

@Preview(widthDp = 800, heightDp = 480)
@Composable
private fun LibraryLitePreview() = LibraryPreview(Edition.LITE, "TrackDeck Lite")

@Preview(widthDp = 800, heightDp = 480)
@Composable
private fun LibraryProPreview() = LibraryPreview(Edition.PRO, "TrackDeck Pro")
