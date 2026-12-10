package com.jetoh.trackdeck.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.jetoh.trackdeck.R
import com.jetoh.trackdeck.core.domain.Edition
import com.jetoh.trackdeck.ui.theme.TrackDeckTheme

/**
 * Temporary first screen (spec 000, AC-13; spec 001, AC-1): the edition name in its accent colour,
 * and the maker and version. Replaced by the grid in a later spec.
 */
@Composable
fun PlaceholderScreen(
    editionName: String,
    versionName: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .safeDrawingPadding(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = editionName,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = stringResource(R.string.placeholder_subtitle, versionName),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview
@Composable
private fun PlaceholderScreenLitePreview() {
    TrackDeckTheme(edition = Edition.LITE) {
        PlaceholderScreen(editionName = "TrackDeck Lite", versionName = "0.0.1")
    }
}

@Preview
@Composable
private fun PlaceholderScreenProPreview() {
    TrackDeckTheme(edition = Edition.PRO) {
        PlaceholderScreen(editionName = "TrackDeck Pro", versionName = "0.0.1")
    }
}
