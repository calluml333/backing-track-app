package com.jetoh.trackdeck.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.jetoh.trackdeck.core.designsystem.flagText
import com.jetoh.trackdeck.core.designsystem.isHardToRead
import com.jetoh.trackdeck.core.designsystem.tileColour
import com.jetoh.trackdeck.core.designsystem.toColor
import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.TileText
import com.jetoh.trackdeck.core.domain.library.defaultText
import com.jetoh.trackdeck.core.designsystem.R as DesignR

/**
 * The tile's text colour: Automatic (the colour's own), White or Black, with a warning when the result is hard
 * to read (spec 003, Amendment A: AC-21, AC-22, AC-26).
 */
@Composable
internal fun TextColourPicker(
    colour: TileColour,
    selected: TileText?,
    onText: (TileText?) -> Unit,
) {
    val automatic =
        when (colour.defaultText) {
            TileText.WHITE -> R.string.edit_text_automatic_white
            TileText.BLACK -> R.string.edit_text_automatic_black
        }
    val background = tileColour(colour)
    Column {
        Text(
            stringResource(R.string.edit_field_text),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 4.dp).semantics { heading() },
        )
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            TextOption(stringResource(automatic), selected == null) { onText(null) }
            TextOption(stringResource(R.string.edit_text_white), selected == TileText.WHITE) { onText(TileText.WHITE) }
            TextOption(stringResource(R.string.edit_text_black), selected == TileText.BLACK) { onText(TileText.BLACK) }
        }
        // Only a chosen colour can be hard to read: every colour's own text meets AA (AC-20).
        if (selected != null && isHardToRead(background, selected)) HardToReadWarning()
    }
}

@Composable
private fun TextOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .heightIn(min = 48.dp)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .padding(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The row is the tap target and carries the state, so TalkBack reads "Black, selected" once.
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Advice only: Save stays enabled, because the choice is yours (AC-22). Read out by TalkBack as it appears. */
@Composable
private fun HardToReadWarning() {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(DesignR.drawable.ic_file_problem),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.edit_text_hard_to_read), style = MaterialTheme.typography.bodyMedium)
    }
}
