package com.jetoh.trackdeck.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.TrackHealth

/** Stage-friendly touch targets: rows are at least this tall (NFR-7). */
private val ROW_MIN_HEIGHT = 56.dp

@Composable
internal fun TrackList(tracks: List<TrackRow>) {
    LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
        items(tracks, key = { it.id.value }) { row ->
            TrackListItem(row)
            HorizontalDivider(color = MaterialTheme.colorScheme.surface)
        }
    }
}

@Composable
private fun TrackListItem(row: TrackRow) {
    val flag = row.health.flagText()
    val description =
        if (flag == null) {
            stringResource(R.string.library_row_description, row.title, row.duration)
        } else {
            stringResource(R.string.library_row_description_flagged, row.title, row.duration, flag)
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = ROW_MIN_HEIGHT)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                // TalkBack reads one line per track, flag included (AC-13).
                .clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .background(tileColour(row.colour), RoundedCornerShape(8.dp)),
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                row.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (flag != null) FileFlag(flag)
        }
        Spacer(Modifier.width(16.dp))
        Text(row.duration, style = MaterialTheme.typography.titleMedium)
    }
}

/** "File missing" or "File damaged": an icon and words, never colour alone (NFR-7). */
@Composable
private fun FileFlag(text: String) {
    Row(
        modifier =
            Modifier
                .padding(top = 4.dp)
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_file_problem),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun TrackHealth.flagText(): String? =
    when (this) {
        TrackHealth.MISSING -> stringResource(R.string.library_flag_missing)
        TrackHealth.DAMAGED -> stringResource(R.string.library_flag_damaged)
        TrackHealth.OK, TrackHealth.CHECKING -> null
    }

/**
 * A tile colour as drawn. [TileColour.DEFAULT] is the edition's deep shade, which the theme provides as
 * `primaryContainer` (deep amber in Lite, deep violet in Pro; AC-12a).
 */
@Composable
private fun tileColour(colour: TileColour): Color =
    when (colour) {
        TileColour.DEFAULT -> MaterialTheme.colorScheme.primaryContainer
    }
