package com.jetoh.trackdeck.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jetoh.trackdeck.core.designsystem.TrackRowContent
import com.jetoh.trackdeck.core.designsystem.flagText
import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.library.TrackId

/** Stage-friendly touch targets: rows are at least this tall (NFR-7). */
private val ROW_MIN_HEIGHT = 56.dp

@Composable
internal fun TrackList(
    tracks: List<TrackRow>,
    onLoadTrack: (TrackId) -> Unit,
    onEditTrack: (TrackId) -> Unit,
) {
    LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
        items(tracks, key = { it.id.value }) { row ->
            TrackListItem(row, onLoad = { onLoadTrack(row.id) }, onEdit = { onEditTrack(row.id) })
            HorizontalDivider(color = MaterialTheme.colorScheme.surface)
        }
    }
}

/** A tap on the row loads the track (spec 004, AC-1); its Edit button opens the edit screen (AC-4). */
@Composable
private fun TrackListItem(
    row: TrackRow,
    onLoad: () -> Unit,
    onEdit: () -> Unit,
) {
    val flag = row.health.flagText()
    // TalkBack reads one line per track: title, duration, note, flag (spec 002, AC-13; spec 003, AC-10).
    val description = listOfNotNull(row.title, row.duration, row.note, flag).joinToString(", ")
    val loadLabel = stringResource(R.string.library_row_load)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .heightIn(min = ROW_MIN_HEIGHT)
                    .clickable(onClickLabel = loadLabel, onClick = onLoad)
                    .padding(start = 16.dp, top = 8.dp, bottom = 8.dp)
                    .clearAndSetSemantics {
                        contentDescription = description
                        onClick(label = loadLabel) {
                            onLoad()
                            true
                        }
                    },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TrackRowContent(
                title = row.title,
                duration = row.duration,
                colour = row.colour,
                note = row.note,
                flag = flag,
            )
        }
        IconButton(onClick = onEdit, modifier = Modifier.padding(horizontal = 4.dp).size(EDIT_BUTTON_SIZE)) {
            Icon(
                painterResource(R.drawable.ic_edit),
                contentDescription = stringResource(R.string.library_row_edit_named, row.title),
            )
        }
    }
}

/** The Edit button is at least this big to tap (spec 004, AC-4; NFR-7). */
private val EDIT_BUTTON_SIZE = 56.dp
