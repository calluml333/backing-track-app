package com.jetoh.trackdeck.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.jetoh.trackdeck.core.domain.Edition
import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.library.TrackId
import com.jetoh.trackdeck.core.domain.sets.SetId
import com.jetoh.trackdeck.feature.sets.ActiveSet
import com.jetoh.trackdeck.feature.sets.AddTracksScreen
import com.jetoh.trackdeck.feature.sets.AddTracksUiState
import com.jetoh.trackdeck.feature.sets.NameDialog
import com.jetoh.trackdeck.feature.sets.NameError
import com.jetoh.trackdeck.feature.sets.PickRow
import com.jetoh.trackdeck.feature.sets.SetListRow
import com.jetoh.trackdeck.feature.sets.SetNavigation
import com.jetoh.trackdeck.feature.sets.SetScreen
import com.jetoh.trackdeck.feature.sets.SetTrackRow
import com.jetoh.trackdeck.feature.sets.SetUiState
import com.jetoh.trackdeck.feature.sets.SetsActions
import com.jetoh.trackdeck.feature.sets.SetsScreen
import com.jetoh.trackdeck.feature.sets.SetsUiState
import com.jetoh.trackdeck.ui.theme.TrackDeckTheme

// The set screens (spec 005) in each edition's theme: a set with a flagged track, no set, the list of sets with
// the name dialog's error, and Add tracks.

private val rows =
    listOf(
        SetTrackRow(TrackId("1"), "Walk-on", "1:30", TileColour.PURPLE, TrackHealth.OK, note = "Loops until we're on"),
        SetTrackRow(TrackId("2"), "Mr Brightside (backing)", "3:45", TileColour.BLUE, TrackHealth.OK, note = "capo 2"),
        SetTrackRow(TrackId("3"), "Intro", "0:45", TileColour.SLATE, TrackHealth.MISSING),
        SetTrackRow(TrackId("4"), "Encore (backing)", "1:02:03", TileColour.DEFAULT, TrackHealth.OK),
    )

private val sets =
    listOf(
        SetListRow(SetId("a"), "Friday gig", 4, "1:08:03", active = true),
        SetListRow(SetId("b"), "Rehearsal", 0, "0:00", active = false),
        SetListRow(SetId("c"), "Wedding, long set with a name that goes on", 23, "1:31:40", active = false),
    )

@Composable
private fun Themed(
    edition: Edition,
    content: @Composable () -> Unit,
) = TrackDeckTheme(edition = edition, content = content)

@Preview(widthDp = 800, heightDp = 480)
@Composable
private fun SetLitePreview() =
    Themed(Edition.LITE) {
        SetScreen(SetUiState(false, ActiveSet(SetId("a"), "Friday gig", "1:08:03", rows)), SetNavigation(), {}, {})
    }

@Preview(widthDp = 800, heightDp = 480)
@Composable
private fun SetProPreview() =
    Themed(Edition.PRO) {
        SetScreen(SetUiState(false, ActiveSet(SetId("a"), "Friday gig", "1:08:03", rows)), SetNavigation(), {}, {})
    }

@Preview(widthDp = 800, heightDp = 480)
@Composable
private fun NoSetPreview() = Themed(Edition.LITE) { SetScreen(SetUiState(loading = false), SetNavigation(), {}, {}) }

@Preview(widthDp = 800, heightDp = 480)
@Composable
private fun SetsPreview() = Themed(Edition.PRO) { SetsScreen(SetsUiState(loading = false, sets = sets), SetsActions()) }

@Preview(widthDp = 800, heightDp = 480)
@Composable
private fun SetNameTakenPreview() =
    Themed(Edition.LITE) {
        SetsScreen(
            SetsUiState(
                loading = false,
                sets = sets,
                nameDialog = NameDialog(initialName = "friday gig", error = NameError.Taken("friday gig")),
            ),
            SetsActions(),
        )
    }

@Preview(widthDp = 800, heightDp = 480)
@Composable
private fun AddTracksPreview() =
    Themed(Edition.LITE) {
        AddTracksScreen(
            AddTracksUiState(
                loading = false,
                setName = "Friday gig",
                tracks = rows.mapIndexed { i, row -> PickRow(row, inSet = i == 0, ticked = i < 2) },
            ),
            onBack = {},
            onToggle = {},
            onAdd = {},
        )
    }
