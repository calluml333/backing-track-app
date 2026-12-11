package com.jetoh.trackdeck.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.jetoh.trackdeck.core.domain.Edition
import com.jetoh.trackdeck.core.domain.library.ImportState
import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.TileText
import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.feature.library.EditTrackActions
import com.jetoh.trackdeck.feature.library.EditTrackScreen
import com.jetoh.trackdeck.feature.library.EditTrackUiState
import com.jetoh.trackdeck.feature.library.LibraryScreen
import com.jetoh.trackdeck.feature.library.LibraryUiState
import com.jetoh.trackdeck.feature.library.TrackDraft
import com.jetoh.trackdeck.feature.library.TrackFacts
import com.jetoh.trackdeck.feature.library.TrackRow
import com.jetoh.trackdeck.ui.theme.TrackDeckTheme
import kotlin.time.Instant

// The library screen in each edition's theme (spec 002, AC-12a). The theme lives in :app, so these do too.

private val sampleState =
    LibraryUiState(
        tracks =
            listOf(
                TrackRow(TrackId("1"), "Encore (backing)", "1:02:03", TileColour.DEFAULT, TrackHealth.OK),
                TrackRow(TrackId("2"), "Intro", "0:45", TileColour.SLATE, TrackHealth.MISSING, note = "Click intro"),
                TrackRow(TrackId("3"), "Mr Brightside (backing)", "3:45", TileColour.BLUE, TrackHealth.DAMAGED),
                TrackRow(
                    TrackId("4"),
                    "Walk-on",
                    "1:30",
                    TileColour.PURPLE,
                    TrackHealth.OK,
                    note = "Loops until the band is on",
                ),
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

// The edit screen (spec 003): a plain track, a flagged one with unsaved changes, the delete confirmation, a bright
// colour with black text, and a hard-to-read text choice with its warning.

private val editState =
    EditTrackUiState(
        loading = false,
        draft = TrackDraft("Mr Brightside", TileColour.BLUE, "capo 2"),
        saved = TrackDraft("Mr Brightside", TileColour.BLUE, "capo 2"),
        facts =
            TrackFacts(
                duration = "3:45",
                originalName = "Mr_Brightside_FINAL_v3 (backing).mp3",
                size = "4.3 MB",
                importedAt = Instant.parse("2026-12-11T12:00:00Z"),
                health = TrackHealth.OK,
            ),
    )

@Composable
private fun EditPreview(
    edition: Edition,
    state: EditTrackUiState,
) {
    TrackDeckTheme(edition = edition) { EditTrackScreen(state = state, actions = EditTrackActions()) }
}

@Preview(widthDp = 800, heightDp = 1280)
@Composable
private fun EditLitePreview() =
    EditPreview(Edition.LITE, editState.copy(draft = editState.draft.copy(colour = TileColour.DEFAULT)))

@Preview(widthDp = 800, heightDp = 1280)
@Composable
private fun EditProFlaggedPreview() =
    EditPreview(
        Edition.PRO,
        editState.copy(
            draft = editState.draft.copy(title = "", note = ""),
            facts = editState.facts?.copy(health = TrackHealth.MISSING),
        ),
    )

@Preview(widthDp = 800, heightDp = 1280)
@Composable
private fun EditDeletePreview() =
    EditPreview(Edition.LITE, editState.copy(deleteConfirmation = listOf("Friday gig", "Wedding")))

@Preview(widthDp = 800, heightDp = 1280)
@Composable
private fun EditBrightPreview() =
    EditPreview(Edition.LITE, editState.copy(draft = editState.draft.copy(colour = TileColour.YELLOW)))

@Preview(widthDp = 800, heightDp = 1280)
@Composable
private fun EditHardToReadPreview() =
    EditPreview(
        Edition.PRO,
        editState.copy(draft = editState.draft.copy(colour = TileColour.SKY, text = TileText.WHITE)),
    )
