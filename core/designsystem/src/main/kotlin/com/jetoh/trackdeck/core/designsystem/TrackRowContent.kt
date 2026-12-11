package com.jetoh.trackdeck.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jetoh.trackdeck.core.domain.library.TileColour

/**
 * What a track's row shows, in the library and in a set: an optional position number, the tile colour, the
 * title with its note and flag under it, and the length (spec 002, spec 003, spec 005). The caller's row
 * supplies the touch handling and TalkBack text.
 */
@Composable
fun RowScope.TrackRowContent(
    title: String,
    duration: String,
    colour: TileColour,
    note: String?,
    flag: String?,
    number: Int? = null,
) {
    if (number != null) {
        Text(
            number.toString(),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 32.dp),
        )
        Spacer(Modifier.width(12.dp))
    }
    Box(
        Modifier
            .size(40.dp)
            .background(tileColour(colour), RoundedCornerShape(8.dp)),
    )
    Spacer(Modifier.width(16.dp))
    Column(Modifier.weight(1f)) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (note != null) {
            Text(
                note,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (flag != null) FileFlag(flag)
    }
    Spacer(Modifier.width(16.dp))
    Text(duration, style = MaterialTheme.typography.titleMedium)
}
